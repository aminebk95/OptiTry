// Détourage d'une photo de monture posée sur fond blanc, avec OpenCV.js
// (aucune API payante). Deux temps :
//  1. analyzePhoto : modèle d'éclairage du fond (surface quadratique ajustée
//     par moindres carrés robustes, pour absorber le dégradé de lumière) puis
//     carte « d'écart au fond » diff ∈ [0,1] par pixel. Calculé une seule fois.
//  2. cutoutFrame : seuil (auto ou slider) -> masque -> suppression des ombres
//     -> morphologie -> détection des verres -> alpha final + recadrage.
//     Relancé à chaque mouvement du slider (rapide).
//
// Aucune dépendance runtime (ni DOM, ni three) : testable sous Node avec le
// même build OpenCV.js.

/** Module OpenCV.js (typage volontairement lâche : l'API est vaste). */
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export type CV = any;

export type FrameType = "acetate" | "metal";

export interface RgbaImage {
  data: Uint8ClampedArray;
  width: number;
  height: number;
}

export interface PhotoAnalysis {
  width: number;
  height: number;
  /** Image traitée (éventuellement réduite), RGBA. */
  rgba: Uint8ClampedArray;
  /** Version légèrement floutée (RGB), pour les décisions par couleur. */
  smooth: Uint8Array;
  /** Couleur du fond estimée en chaque pixel (RGB float). */
  background: Float32Array;
  /** Écart au fond : max sur les canaux de (1 - pixel/fond), 0 = fond. */
  diff: Float32Array;
  /** 1 si le pixel a la même chromie que le fond (assombri sans changer de
   * teinte) : candidat ombre. */
  neutral: Uint8Array;
  autoThreshold: number;
  /** Facteur de réduction appliqué à la photo d'origine (traitée / origine). */
  scale: number;
}

export interface CutoutOptions {
  frameType: FrameType;
  /** Seuil sur diff (0..1). Absent = seuil automatique. */
  threshold?: number;
  suppressShadows?: boolean;
  /** Retire les bouts de branches qui dépassent au-dessus de la face avant
   * (photo prise légèrement d'en haut). Défaut : true. */
  trimTemples?: boolean;
}

export interface Box {
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface LensRegion {
  /** Boîte englobante, en pixels de l'image recadrée. */
  box: Box;
  centerY: number;
  tinted: boolean;
  /** Opacité appliquée au verre (0 = verre clair). */
  alpha: number;
  /** true si le verre a été délimité par la couleur ; false = estimation
   * géométrique (verre de même couleur que la monture). */
  colorBounded: boolean;
}

export interface CutoutResult {
  /** Image détourée recadrée (RGBA, alpha = transparence finale). */
  image: RgbaImage;
  threshold: number;
  autoThreshold: number;
  /** Position du recadrage dans l'image traitée. */
  crop: Box;
  /** Boîte englobante de la monture dans l'image recadrée. */
  frameBox: Box;
  lenses: LensRegion[];
  /** Hauteur (Y image recadrée) du centre du pont. */
  bridgeY: number;
  /** Hauteur des charnières (extrémités hautes de la face avant). */
  hingeY: number;
  /** Couleur dominante de la monture (k-means sur les pixels opaques). */
  dominantColor: [number, number, number];
}

const MAX_PROCESS_SIZE = 1600;

/**
 * Recadre `box` dans `image` puis le redimensionne d'un facteur `factor` :
 * bicubique à l'agrandissement (bords nets sur les photos catalogue basse
 * résolution), INTER_AREA à la réduction.
 */
export function cropAndResize(cv: CV, image: RgbaImage, box: Box, factor: number): RgbaImage {
  const src = cv.matFromImageData(image);
  const roi = src.roi(new cv.Rect(box.x, box.y, box.w, box.h));
  const dst = new cv.Mat();
  const size = new cv.Size(Math.round(box.w * factor), Math.round(box.h * factor));
  cv.resize(roi, dst, size, 0, 0, factor > 1 ? cv.INTER_CUBIC : cv.INTER_AREA);
  const out = { data: new Uint8ClampedArray(dst.data), width: dst.cols, height: dst.rows };
  src.delete();
  roi.delete();
  dst.delete();
  return out;
}

// ---------------------------------------------------------------------------
// 1. Analyse (une fois par photo)
// ---------------------------------------------------------------------------

export function analyzePhoto(cv: CV, image: RgbaImage): PhotoAnalysis {
  const src = cv.matFromImageData(image);
  const scale = Math.min(1, MAX_PROCESS_SIZE / Math.max(image.width, image.height));
  if (scale < 1) {
    cv.resize(src, src, new cv.Size(Math.round(image.width * scale), Math.round(image.height * scale)), 0, 0, cv.INTER_AREA);
  }
  const width = src.cols;
  const height = src.rows;
  const rgba = new Uint8ClampedArray(src.data);

  const rgb = new cv.Mat();
  cv.cvtColor(src, rgb, cv.COLOR_RGBA2RGB);
  cv.GaussianBlur(rgb, rgb, new cv.Size(5, 5), 0);
  const smooth = new Uint8Array(rgb.data);
  src.delete();
  rgb.delete();

  const n = width * height;
  const background = fitBackground(smooth, width, height);
  const diff = new Float32Array(n);
  const neutral = new Uint8Array(n);
  for (let i = 0; i < n; i++) {
    let minR = Infinity;
    let maxR = -Infinity;
    for (let c = 0; c < 3; c++) {
      const r = smooth[i * 3 + c] / Math.max(background[i * 3 + c], 1);
      if (r < minR) minR = r;
      if (r > maxR) maxR = r;
    }
    diff[i] = Math.min(1, Math.max(0, 1 - minR));
    neutral[i] = maxR - minR < 0.06 ? 1 : 0;
  }

  return { width, height, rgba, smooth, background, diff, neutral, autoThreshold: autoThreshold(diff), scale };
}

/**
 * Fond = surface quadratique par canal (absorbe un éclairage non uniforme),
 * ajustée sur une grille d'échantillons. Itérations « robustes » : on exclut
 * à chaque passe les échantillons nettement plus sombres que la surface
 * (la monture, les ombres) avant de réajuster.
 */
function fitBackground(rgb: Uint8Array, width: number, height: number): Float32Array {
  const step = Math.max(4, Math.round(Math.max(width, height) / 200));
  const us: number[] = [];
  const vs: number[] = [];
  const cols: number[][] = [[], [], []];
  const lum: number[] = [];
  for (let y = 0; y < height; y += step) {
    for (let x = 0; x < width; x += step) {
      const i = (y * width + x) * 3;
      us.push((2 * x) / width - 1);
      vs.push((2 * y) / height - 1);
      for (let c = 0; c < 3; c++) cols[c].push(rgb[i + c]);
      lum.push((rgb[i] + rgb[i + 1] + rgb[i + 2]) / 3);
    }
  }
  const m = us.length;
  const sortedLum = [...lum].sort((a, b) => a - b);
  let inlier = lum.map((l) => l >= sortedLum[Math.floor(m * 0.5)] * 0.9);

  let coeffs: number[][] = [];
  for (let iter = 0; iter < 4; iter++) {
    coeffs = [0, 1, 2].map((c) => fitQuadratic(us, vs, cols[c], inlier));
    // Résidu en luminance : positif = pixel plus sombre que le fond modélisé.
    const residuals = lum.map((l, k) => evalQuadLum(coeffs, us[k], vs[k]) - l);
    const inRes = residuals.filter((_, k) => inlier[k]).map(Math.abs).sort((a, b) => a - b);
    const sigma = Math.max(1.5, 1.4826 * (inRes[Math.floor(inRes.length / 2)] ?? 2));
    inlier = residuals.map((r) => r < Math.max(6, 3 * sigma));
  }

  const out = new Float32Array(width * height * 3);
  for (let y = 0; y < height; y++) {
    const v = (2 * y) / height - 1;
    for (let x = 0; x < width; x++) {
      const u = (2 * x) / width - 1;
      const i = (y * width + x) * 3;
      for (let c = 0; c < 3; c++) out[i + c] = Math.min(255, Math.max(1, evalQuad(coeffs[c], u, v)));
    }
  }
  return out;
}

function quadTerms(u: number, v: number): number[] {
  return [1, u, v, u * u, u * v, v * v];
}

function evalQuad(k: number[], u: number, v: number): number {
  const t = quadTerms(u, v);
  return t.reduce((s, ti, j) => s + ti * k[j], 0);
}

function evalQuadLum(k: number[][], u: number, v: number): number {
  return (evalQuad(k[0], u, v) + evalQuad(k[1], u, v) + evalQuad(k[2], u, v)) / 3;
}

/** Moindres carrés (équations normales 6×6, pivot de Gauss). */
function fitQuadratic(us: number[], vs: number[], values: number[], use: boolean[]): number[] {
  const A = Array.from({ length: 6 }, () => new Array(7).fill(0));
  for (let k = 0; k < us.length; k++) {
    if (!use[k]) continue;
    const t = quadTerms(us[k], vs[k]);
    for (let r = 0; r < 6; r++) {
      for (let c = 0; c < 6; c++) A[r][c] += t[r] * t[c];
      A[r][6] += t[r] * values[k];
    }
  }
  for (let r = 0; r < 6; r++) A[r][r] += 1e-6; // régularisation (cas dégénérés)
  for (let col = 0; col < 6; col++) {
    let piv = col;
    for (let r = col + 1; r < 6; r++) if (Math.abs(A[r][col]) > Math.abs(A[piv][col])) piv = r;
    [A[col], A[piv]] = [A[piv], A[col]];
    for (let r = 0; r < 6; r++) {
      if (r === col) continue;
      const f = A[r][col] / A[col][col];
      for (let c = col; c < 7; c++) A[r][c] -= f * A[col][c];
    }
  }
  return A.map((row, r) => row[6] / row[r]);
}

/** Seuil automatique : au-dessus du bruit du fond, et à mi-chemin vers le
 * seuil d'Otsu (qui, seul, couperait les bords anti-aliasés et les montures
 * claires). Borné pour rester raisonnable sur des photos atypiques. */
function autoThreshold(diff: Float32Array): number {
  const hist = new Float64Array(256);
  for (let i = 0; i < diff.length; i++) hist[Math.round(diff[i] * 255)]++;
  const total = diff.length;

  // Bruit : médiane + 6 MAD de la population « fond » (diff < 0.1).
  let bgCount = 0;
  for (let b = 0; b < 26; b++) bgCount += hist[b];
  const median = histQuantile(hist, 0, 26, bgCount * 0.5);
  const mad = histQuantile(hist, 0, 26, bgCount * 0.84) - median;
  const noise = (median + 6 * Math.max(mad, 1)) / 255;

  // Otsu.
  let sum = 0;
  for (let b = 0; b < 256; b++) sum += b * hist[b];
  let sumB = 0;
  let wB = 0;
  let best = 0;
  let otsu = 0;
  for (let b = 0; b < 256; b++) {
    wB += hist[b];
    if (wB === 0) continue;
    const wF = total - wB;
    if (wF === 0) break;
    sumB += b * hist[b];
    const between = wB * wF * (sumB / wB - (sum - sumB) / wF) ** 2;
    if (between > best) {
      best = between;
      otsu = b;
    }
  }
  return Math.min(0.35, Math.max(0.06, noise, (0.5 * otsu) / 255));
}

function histQuantile(hist: Float64Array, from: number, to: number, target: number): number {
  let acc = 0;
  for (let b = from; b < to; b++) {
    acc += hist[b];
    if (acc >= target) return b;
  }
  return to;
}

// ---------------------------------------------------------------------------
// 2. Détourage (à chaque réglage)
// ---------------------------------------------------------------------------

export function cutoutFrame(cv: CV, a: PhotoAnalysis, opts: CutoutOptions): CutoutResult {
  const { width: w, height: h, diff } = a;
  const n = w * h;
  const t = opts.threshold ?? a.autoThreshold;
  const metal = opts.frameType === "metal";

  let mask: Uint8Array = new Uint8Array(n);
  for (let i = 0; i < n; i++) mask[i] = diff[i] >= t ? 255 : 0;
  const rough = boundingBox(mask, w, h);
  if (!rough) throw new Error("Aucune monture détectée : vérifier le fond blanc ou baisser le seuil.");

  // Fermeture d'abord (comble les micro-coupures des cercles métal fins),
  // pour que la suppression des ombres qui suit ait le dernier mot.
  const closeSize = Math.max(3, Math.round(0.004 * rough.w)) | 1;
  mask = morph(cv, mask, w, h, cv.MORPH_CLOSE, closeSize);

  // Ombres : grisées SANS changement de teinte, pas trop foncées, et au-delà
  // de la bordure anti-aliasée (~1-2 px) des pixels francs de la monture.
  if (opts.suppressShadows !== false) {
    const strongT = Math.max(2 * t, metal ? 0.35 : 0.45);
    const notStrong = new Uint8Array(n);
    for (let i = 0; i < n; i++) notStrong[i] = diff[i] >= strongT ? 0 : 255;
    const distToStrong = distanceTransform(cv, notStrong, w, h);
    for (let i = 0; i < n; i++) {
      if (mask[i] && a.neutral[i] && diff[i] < strongT && distToStrong[i] > 1.5) mask[i] = 0;
    }
  }

  // Ouverture : petits bruits, poussières, résidus d'ombre filiformes.
  mask = morph(cv, mask, w, h, cv.MORPH_OPEN, 3);
  mask = keepMainComponents(cv, mask, w, h);
  if (opts.trimTemples !== false) {
    trimTemplesAboveFront(mask, w, h);
    mask = keepMainComponents(cv, mask, w, h);
  }

  const silhouette = fillHoles(cv, mask, w, h);
  const frameBoxFull = boundingBox(silhouette, w, h);
  if (!frameBoxFull) throw new Error("Aucune monture détectée après nettoyage : baisser le seuil.");
  const frameW = frameBoxFull.w;

  // --- Verres -------------------------------------------------------------
  const distInside = distanceTransform(cv, silhouette, w, h);
  const lensRegions = detectLenses(cv, a, mask, silhouette, distInside, frameBoxFull, t, metal);
  const lensMask = new Uint8Array(n);
  for (const lens of lensRegions) for (const i of lens.pixels) lensMask[i] = lens.id;

  // Trous qui ne sont pas des verres : vrai fond (ex. espace entre double
  // pont) s'ils sont « épais », sinon reflet sur la monture -> rebouchés.
  const holes = new Uint8Array(n);
  for (let i = 0; i < n; i++) holes[i] = silhouette[i] && !mask[i] && !lensMask[i] ? 255 : 0;
  const bgHoles = keepComponentsTouching(cv, holes, morph(cv, holes, w, h, cv.MORPH_OPEN, Math.max(3, Math.round(0.011 * frameW)) | 1), w, h);
  const frame = new Uint8Array(n);
  for (let i = 0; i < n; i++) frame[i] = silhouette[i] && !lensMask[i] && !bgHoles[i] ? 255 : 0;

  // --- Alpha ----------------------------------------------------------------
  const inner = morph(cv, frame, w, h, cv.MORPH_ERODE, 3);
  const outer = morph(cv, frame, w, h, cv.MORPH_DILATE, 3);
  const alpha = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    if (inner[i]) alpha[i] = 1;
    else if (outer[i]) alpha[i] = Math.min(1, Math.max(0, (diff[i] - 0.5 * t) / t));
    const id = lensMask[i];
    if (id && !inner[i]) {
      const lens = lensRegions[id - 1];
      // Métal : plaquettes (nettement plus foncées que le verre) = monture.
      // Acétate : pas de plaquettes dans le verre, ce qui s'y voit de sombre
      // est une branche vue par transparence -> traité comme le verre.
      const a2 = metal && diff[i] > lens.meanDiff + 0.25 ? 1 : lens.alpha;
      alpha[i] = Math.max(alpha[i], a2);
    }
  }

  // --- Couleurs ----------------------------------------------------------------
  // Bordure de la monture et zones transparentes : couleur des pixels
  // INTÉRIEURS voisins (la bordure mêle monture et fond clair : garder sa
  // couleur photo donnerait un liseré clair). Verres : couleur photo.
  const rgba = new Uint8ClampedArray(n * 4);
  const source = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    rgba.set(a.rgba.subarray(i * 4, i * 4 + 3), i * 4);
    rgba[i * 4 + 3] = Math.round(alpha[i] * 255);
    source[i] = inner[i] ? 1 : 0;
  }
  bleedColors(cv, rgba, w, h, source, (i) => !inner[i] && !(lensMask[i] && alpha[i] > 0));

  // --- Recadrage ---------------------------------------------------------------
  const margin = Math.round(0.02 * frameW);
  const crop: Box = {
    x: Math.max(0, frameBoxFull.x - margin),
    y: Math.max(0, frameBoxFull.y - margin),
    w: 0,
    h: 0,
  };
  crop.w = Math.min(w, frameBoxFull.x + frameBoxFull.w + margin) - crop.x;
  crop.h = Math.min(h, frameBoxFull.y + frameBoxFull.h + margin) - crop.y;
  const out = new Uint8ClampedArray(crop.w * crop.h * 4);
  for (let y = 0; y < crop.h; y++) {
    const start = ((crop.y + y) * w + crop.x) * 4;
    out.set(rgba.subarray(start, start + crop.w * 4), y * crop.w * 4);
  }

  const frameBox: Box = { ...frameBoxFull, x: frameBoxFull.x - crop.x, y: frameBoxFull.y - crop.y };
  const { bridgeY, hingeY } = locateBridgeAndHinges(frame, w, frameBoxFull);

  return {
    image: { data: out, width: crop.w, height: crop.h },
    threshold: t,
    autoThreshold: a.autoThreshold,
    crop,
    frameBox,
    lenses: lensRegions.map((l) => ({
      box: { x: l.box.x - crop.x, y: l.box.y - crop.y, w: l.box.w, h: l.box.h },
      centerY: l.box.y + l.box.h / 2 - crop.y,
      tinted: l.alpha > 0,
      alpha: l.alpha,
      colorBounded: l.colorBounded,
    })),
    bridgeY: bridgeY - crop.y,
    hingeY: hingeY - crop.y,
    dominantColor: dominantColor(a.rgba, inner),
  };
}

interface InternalLens {
  id: number;
  pixels: number[];
  box: Box;
  meanDiff: number;
  alpha: number;
  colorBounded: boolean;
}

/**
 * Verres = grandes zones « profondes » de la silhouette (loin de son contour,
 * au-delà de l'épaisseur d'un cercle), étendues par croissance de région :
 * on avale tout ce qui est sous le seuil de détourage (fond vu à travers un
 * verre clair, quelle que soit sa teinte : mur gris en haut, table blanche en
 * bas) ou de couleur proche du cœur du verre (verre teinté). Si la croissance fuit jusqu'au contour extérieur (verre teinté
 * de la même couleur que la monture), on retombe sur une estimation
 * géométrique : la zone profonde dilatée.
 */
function detectLenses(
  cv: CV,
  a: PhotoAnalysis,
  mask: Uint8Array,
  silhouette: Uint8Array,
  distInside: Float32Array,
  frameBox: Box,
  t: number,
  metal: boolean
): InternalLens[] {
  const { width: w, height: h } = a;
  const n = w * h;
  const depth = 0.035 * frameBox.w; // ≈ 5 mm sur une monture de 140 mm
  const deep = new Uint8Array(n);
  for (let i = 0; i < n; i++) deep[i] = distInside[i] > depth ? 255 : 0;

  const comps = components(cv, deep, w, h)
    .filter((c) => c.area > 0)
    .sort((p, q) => q.area - p.area);
  if (!comps.length) return [];
  const centerX = frameBox.x + frameBox.w / 2;
  let chosen = comps.filter((c) => c.area >= 0.15 * comps[0].area).slice(0, 2);
  if (chosen.length === 2) {
    const side = (c: Comp) => Math.sign(c.box.x + c.box.w / 2 - centerX);
    if (side(chosen[0]) === side(chosen[1])) chosen = [chosen[0]];
  }

  const lenses: InternalLens[] = [];
  for (const comp of chosen) {
    const id = lenses.length + 1;
    // Graines : cœur de la zone profonde (une monture épaisse peut y laisser
    // dépasser le bord intérieur de son cercle). Référence : couleur médiane.
    let maxDist = 0;
    for (const i of comp.pixels) maxDist = Math.max(maxDist, distInside[i]);
    const core = comp.pixels.filter((i) => distInside[i] >= depth + 0.6 * (maxDist - depth));
    const ref = [0, 1, 2].map((c) => median(core.map((i) => a.smooth[i * 3 + c])));

    const lensSide = Math.sign(comp.box.x + comp.box.w / 2 - centerX);
    const grown = new Uint8Array(n);
    const queue = new Int32Array(n);
    let tail = 0;
    /** Croissance avec une tolérance de couleur donnée ; false si elle fuit. */
    const grow = (tol: number): boolean => {
      const similar = (k: number) =>
        !mask[k / 3] ||
        (Math.abs(a.smooth[k] - ref[0]) < tol &&
          Math.abs(a.smooth[k + 1] - ref[1]) < tol &&
          Math.abs(a.smooth[k + 2] - ref[2]) < tol);
      grown.fill(0);
      let head = 0;
      tail = 0;
      for (const i of core) {
        if (!similar(i * 3)) continue;
        grown[i] = 1;
        queue[tail++] = i;
      }
      // Fuite = la croissance a envahi la monture (verre teinté de couleur
      // proche) : elle approche le contour extérieur (marge de 4 px pour le
      // liseré anti-aliasé, d'une autre couleur, qu'elle n'atteint jamais) ou
      // franchit l'axe du pont (un verre ne passe jamais de l'autre côté).
      let touchesContour = 0;
      while (head < tail) {
        const i = queue[head++];
        if (distInside[i] < 4) touchesContour++;
        const x = i % w;
        if (Math.sign(x - centerX) === -lensSide) return false;
        const nbs = [x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, i - w, i + w];
        for (const j of nbs) {
          if (j < 0 || j >= n || grown[j] || !silhouette[j] || !similar(j * 3)) continue;
          grown[j] = 1;
          queue[tail++] = j;
        }
      }
      return tail > 0 && touchesContour <= 0.005 * tail;
    };

    // Tolérance large d'abord (dégradés, reflets) ; si ça fuit, on resserre :
    // un verre teinté proche de la monture s'en distingue souvent de peu.
    let region: Uint8Array;
    const colorBounded = [28, 14, 8].some(grow);
    if (colorBounded) {
      region = new Uint8Array(n);
      for (let i = 0; i < n; i++) region[i] = grown[i] ? 255 : 0;
      // Acétate : fermeture large (~6,5 mm) pour avaler les branches vues à
      // travers le verre (intrusions fines depuis le cercle). Métal : petite
      // fermeture, pour garder les plaquettes.
      const closeSize = metal ? 5 : Math.round(0.05 * frameBox.w) | 1;
      const roi = boxOf(Array.from(queue.subarray(0, tail)), w);
      region = fillHoles(cv, morph(cv, region, w, h, cv.MORPH_CLOSE, closeSize, roi), w, h);
      // Acétate : branches LARGES vues à travers (lunettes connectées, grosses
      // branches) qui coupent un coin entier du verre -> contour du cercle
      // par lancer de rayons (cf. lensOutlineByRays).
      if (!metal) {
        const outline = lensOutlineByRays(cv, mask, silhouette, core, w, h, centerX, lensSide);
        for (let i = 0; i < n; i++) if (outline[i] && silhouette[i]) region[i] = 255;
      }
    } else {
      region = new Uint8Array(n);
      for (const i of comp.pixels) region[i] = 255;
      // Zone profonde = verre rétréci de (5 mm − épaisseur du cercle) : on
      // la regonfle beaucoup pour un fin cercle métal, à peine pour l'acétate.
      region = morph(cv, region, w, h, cv.MORPH_DILATE, Math.round(depth * (metal ? 0.7 : 0.1)) * 2 + 1);
    }

    const pixels: number[] = [];
    let diffSum = 0;
    for (let i = 0; i < n; i++) {
      if (region[i] && silhouette[i]) {
        pixels.push(i);
        diffSum += a.diff[i];
      }
    }
    if (!pixels.length) continue;
    const meanDiff = diffSum / pixels.length;
    // Verre clair (même blanc que le fond) : transparent. Teinté : opacité
    // 0.6 -> 0.75 selon la densité de la teinte.
    const tinted = meanDiff >= t;
    const lensAlpha = tinted ? 0.6 + 0.15 * Math.min(1, (meanDiff - t) / Math.max(0.8 - t, 0.05)) : 0;
    lenses.push({ id, pixels, box: boxOf(pixels, w), meanDiff, alpha: lensAlpha, colorBounded });
  }
  return lenses;
}

/**
 * Contour intérieur du cercle d'un verre, par 360 rayons partant du centre
 * du verre. Sur chaque rayon, le cercle est la DERNIÈRE zone de monture
 * avant de sortir de la silhouette (ou d'atteindre l'axe du pont) : ce qui
 * est sombre avant — une branche vue à travers le verre — est dans le verre.
 * Là où la branche touche le cercle (pas de fond entre les deux), le rayon
 * s'arrête trop tôt : ces creux, étroits en angle, sont comblés par la
 * médiane glissante des rayons voisins (±22°).
 */
function lensOutlineByRays(
  cv: CV,
  mask: Uint8Array,
  silhouette: Uint8Array,
  core: number[],
  w: number,
  h: number,
  centerX: number,
  lensSide: number
): Uint8Array {
  let cx = 0;
  let cy = 0;
  for (const i of core) {
    cx += i % w;
    cy += Math.floor(i / w);
  }
  cx /= core.length;
  cy /= core.length;

  const RAYS = 360;
  const radii = new Array<number>(RAYS);
  for (let k = 0; k < RAYS; k++) {
    const angle = (k / RAYS) * 2 * Math.PI;
    const dx = Math.cos(angle);
    const dy = Math.sin(angle);
    let lastDarkStart = -1;
    let inDark = false;
    let r = 0;
    for (; ; r++) {
      const x = Math.round(cx + dx * r);
      const y = Math.round(cy + dy * r);
      if (x < 0 || y < 0 || x >= w || y >= h) break;
      if (Math.sign(x - centerX) === -lensSide) break;
      const i = y * w + x;
      if (!silhouette[i]) break;
      if (mask[i] && !inDark) lastDarkStart = r;
      inDark = Boolean(mask[i]);
    }
    radii[k] = lastDarkStart >= 0 ? lastDarkStart : r;
  }

  const WINDOW = 22;
  const points: number[] = [];
  for (let k = 0; k < RAYS; k++) {
    const around: number[] = [];
    for (let d = -WINDOW; d <= WINDOW; d++) around.push(radii[(k + d + RAYS) % RAYS]);
    // Seuls les vrais creux (attache d'une branche : des dizaines de px)
    // sont comblés ; sur un verre carré, les côtés sont naturellement plus
    // proches du centre que les coins voisins et ne doivent pas bouger.
    const m = median(around);
    const r = m - radii[k] > 0.04 * m ? m : radii[k];
    const angle = (k / RAYS) * 2 * Math.PI;
    points.push(Math.round(cx + Math.cos(angle) * r), Math.round(cy + Math.sin(angle) * r));
  }

  const out = new cv.Mat(h, w, cv.CV_8UC1, new cv.Scalar(0));
  const poly = cv.matFromArray(RAYS, 1, cv.CV_32SC2, points);
  const polys = new cv.MatVector();
  polys.push_back(poly);
  cv.fillPoly(out, polys, new cv.Scalar(255));
  const result = new Uint8Array(out.data);
  out.delete();
  poly.delete();
  polys.delete();
  return result;
}

/** Pont : centre vertical de la monture dans une bande centrale étroite.
 * Charnières : partie haute de la monture sur les bandes extrêmes. */
function locateBridgeAndHinges(frame: Uint8Array, w: number, box: Box): { bridgeY: number; hingeY: number } {
  const rowsIn = (x0: number, x1: number): number[] => {
    const rows: number[] = [];
    for (let y = box.y; y < box.y + box.h; y++) {
      for (let x = Math.max(0, Math.round(x0)); x < Math.min(w, Math.round(x1)); x++) {
        if (frame[y * w + x]) {
          rows.push(y);
          break;
        }
      }
    }
    return rows;
  };
  const cx = box.x + box.w / 2;
  const bridgeRows = rowsIn(cx - 0.015 * box.w, cx + 0.015 * box.w);
  const bridgeY = bridgeRows.length
    ? bridgeRows.reduce((s, y) => s + y, 0) / bridgeRows.length
    : box.y + box.h * 0.35;

  const strip = 0.05 * box.w;
  const hingeRows = [...rowsIn(box.x, box.x + strip), ...rowsIn(box.x + box.w - strip, box.x + box.w)];
  const top = hingeRows.length ? Math.min(...hingeRows) : box.y;
  const bottom = hingeRows.length ? Math.max(...hingeRows) : box.y + box.h;
  return { bridgeY, hingeY: top + 0.35 * (bottom - top) };
}

/** k-means (k=3) sur un échantillon des pixels opaques ; la couleur
 * dominante est le centre du plus gros cluster (les reflets forment des
 * clusters minoritaires). Init déterministe : résultat stable. */
function dominantColor(rgba: Uint8ClampedArray, opaque: Uint8Array): [number, number, number] {
  const idx: number[] = [];
  for (let i = 0; i < opaque.length; i++) if (opaque[i]) idx.push(i);
  if (!idx.length) return [30, 30, 30];
  const stride = Math.max(1, Math.floor(idx.length / 4000));
  const pts: number[][] = [];
  for (let k = 0; k < idx.length; k += stride) {
    const i = idx[k] * 4;
    pts.push([rgba[i], rgba[i + 1], rgba[i + 2]]);
  }
  const k = Math.min(3, pts.length);
  // Init : points aux quantiles de luminance (sombre / moyen / clair).
  const byLum = [...pts].sort((p, q) => p[0] + p[1] + p[2] - (q[0] + q[1] + q[2]));
  let centers = Array.from({ length: k }, (_, j) => [...byLum[Math.floor(((j + 0.5) / k) * (byLum.length - 1))]]);
  let counts = new Array(k).fill(0);
  for (let iter = 0; iter < 12; iter++) {
    const sums = Array.from({ length: k }, () => [0, 0, 0]);
    counts = new Array(k).fill(0);
    for (const p of pts) {
      let best = 0;
      let bestD = Infinity;
      centers.forEach((c, j) => {
        const d = (p[0] - c[0]) ** 2 + (p[1] - c[1]) ** 2 + (p[2] - c[2]) ** 2;
        if (d < bestD) {
          bestD = d;
          best = j;
        }
      });
      counts[best]++;
      for (let c = 0; c < 3; c++) sums[best][c] += p[c];
    }
    centers = centers.map((c, j) => (counts[j] ? sums[j].map((s) => s / counts[j]) : c));
  }
  const top = counts.indexOf(Math.max(...counts));
  return centers[top].map(Math.round) as [number, number, number];
}

// ---------------------------------------------------------------------------
// Helpers OpenCV / masques
// ---------------------------------------------------------------------------

function toMat(cv: CV, arr: Uint8Array, w: number, h: number) {
  const m = new cv.Mat(h, w, cv.CV_8UC1);
  m.data.set(arr);
  return m;
}

/** Opération morphologique ; avec `roi`, limitée à cette boîte (élargie de
 * la taille du noyau) : les gros noyaux coûtent cher sur l'image entière. */
function morph(cv: CV, arr: Uint8Array, w: number, h: number, op: number, size: number, roi?: Box): Uint8Array {
  if (roi) {
    const x0 = Math.max(0, roi.x - size);
    const y0 = Math.max(0, roi.y - size);
    const rw = Math.min(w, roi.x + roi.w + size) - x0;
    const rh = Math.min(h, roi.y + roi.h + size) - y0;
    const sub = new Uint8Array(rw * rh);
    for (let y = 0; y < rh; y++) sub.set(arr.subarray((y0 + y) * w + x0, (y0 + y) * w + x0 + rw), y * rw);
    const done = morph(cv, sub, rw, rh, op, size);
    const out = new Uint8Array(arr);
    for (let y = 0; y < rh; y++) out.set(done.subarray(y * rw, (y + 1) * rw), (y0 + y) * w + x0);
    return out;
  }
  const src = toMat(cv, arr, w, h);
  const kernel = cv.getStructuringElement(cv.MORPH_ELLIPSE, new cv.Size(size, size));
  cv.morphologyEx(src, src, op, kernel);
  const out = new Uint8Array(src.data);
  src.delete();
  kernel.delete();
  return out;
}

function distanceTransform(cv: CV, arr: Uint8Array, w: number, h: number): Float32Array {
  const src = toMat(cv, arr, w, h);
  const dst = new cv.Mat();
  cv.distanceTransform(src, dst, cv.DIST_L2, 5);
  const out = new Float32Array(dst.data32F);
  src.delete();
  dst.delete();
  return out;
}

interface Comp {
  label: number;
  area: number;
  box: Box;
  pixels: number[];
  touchesBorder: boolean;
}

function components(cv: CV, arr: Uint8Array, w: number, h: number): Comp[] {
  const src = toMat(cv, arr, w, h);
  const labels = new cv.Mat();
  const stats = new cv.Mat();
  const centroids = new cv.Mat();
  const count = cv.connectedComponentsWithStats(src, labels, stats, centroids, 8, cv.CV_32S);
  const comps: Comp[] = [];
  for (let l = 1; l < count; l++) {
    const s = stats.data32S.subarray(l * 5, l * 5 + 5);
    const box = { x: s[0], y: s[1], w: s[2], h: s[3] };
    comps.push({
      label: l,
      area: s[4],
      box,
      pixels: [],
      touchesBorder: box.x === 0 || box.y === 0 || box.x + box.w === w || box.y + box.h === h,
    });
  }
  const lab = labels.data32S;
  for (let i = 0; i < lab.length; i++) if (lab[i] > 0) comps[lab[i] - 1].pixels.push(i);
  src.delete();
  labels.delete();
  stats.delete();
  centroids.delete();
  return comps;
}

/** Garde les composantes significatives (≥ 1 % de la plus grande) : supprime
 * poussières et taches isolées sans perdre une monture en plusieurs morceaux
 * (verres percés, ponts fins). Écarte aussi ce qui touche le bord de l'image
 * (objet qui dépasse du fond) ou reste à l'écart : les morceaux sont
 * agrégés de proche en proche à partir du plus gros (un verre peut être
 * détaché du reste si le pont est fin). */
function keepMainComponents(cv: CV, arr: Uint8Array, w: number, h: number): Uint8Array {
  const comps = components(cv, arr, w, h).sort((p, q) => q.area - p.area);
  if (!comps.length) return arr;
  const main = comps[0];
  const near = 0.25 * main.box.w;
  const group = { ...main.box };
  const kept = [main];
  let candidates = comps
    .slice(1)
    .filter((c) => c.area >= Math.max(0.01 * main.area, 0.00005 * w * h) && !c.touchesBorder);
  let grew = true;
  while (grew) {
    grew = false;
    candidates = candidates.filter((c) => {
      const apart =
        c.box.x > group.x + group.w + near ||
        c.box.x + c.box.w < group.x - near ||
        c.box.y > group.y + group.h + near ||
        c.box.y + c.box.h < group.y - near;
      if (apart) return true;
      const x1 = Math.max(group.x + group.w, c.box.x + c.box.w);
      const y1 = Math.max(group.y + group.h, c.box.y + c.box.h);
      group.x = Math.min(group.x, c.box.x);
      group.y = Math.min(group.y, c.box.y);
      group.w = x1 - group.x;
      group.h = y1 - group.y;
      kept.push(c);
      grew = true;
      return false;
    });
  }
  const out = new Uint8Array(arr.length);
  for (const c of kept) for (const i of c.pixels) out[i] = 255;
  return out;
}

/**
 * Branches visibles AU-DESSUS de la face avant (photo prise un peu d'en
 * haut) : elles forment des « cornes » sur le profil supérieur, près des
 * extrémités. Pour chaque moitié, on ajuste une parabole sur le haut de la
 * monture (moindres carrés robustes), puis on efface, sur les 30 % extérieurs
 * de la largeur seulement, ce qui dépasse nettement (> 2 × tolérance) au-dessus.
 */
function trimTemplesAboveFront(mask: Uint8Array, w: number, h: number): void {
  const box = boundingBox(mask, w, h);
  if (!box) return;
  const top = new Array<number>(box.w).fill(-1);
  for (let x = 0; x < box.w; x++) {
    for (let y = box.y; y < box.y + box.h; y++) {
      if (mask[y * w + box.x + x]) {
        top[x] = y;
        break;
      }
    }
  }
  const tol = 0.008 * box.w;
  const half = box.w / 2;
  for (const side of [0, 1]) {
    // x local normalisé : 0 = extrémité extérieure, 1 = centre de la monture.
    const toCol = (u: number) => Math.round(side === 0 ? u * half : box.w - 1 - u * half);
    const us: number[] = [];
    const ys: number[] = [];
    for (let u = 0.04; u <= 0.75; u += 1 / half) {
      const y = top[toCol(u)];
      if (y >= 0) {
        us.push(u);
        ys.push(y);
      }
    }
    if (us.length < 10) continue;
    // Rejet SYMÉTRIQUE et robuste (médiane des écarts) : le haut du cercle,
    // majoritaire, porte l'ajustement ; les cornes (au-dessus) comme les
    // charnières plus basses (montures carrées) en sont exclues. Un rejet
    // des seuls points hauts ferait glisser la parabole vers le bas, et on
    // raserait le haut des cercles.
    let keep = us.map(() => true);
    let k = [0, 0, 0];
    const fitAt = (u: number) => k[0] + k[1] * u + k[2] * u * u;
    for (let iter = 0; iter < 6; iter++) {
      k = polyfit2(us, ys, keep);
      const res = us.map((u, j) => ys[j] - fitAt(u));
      const mad = median(res.filter((_, j) => keep[j]).map(Math.abs));
      const limit = Math.max(tol, 3 * 1.4826 * mad);
      keep = res.map((r) => Math.abs(r) < limit);
    }
    for (let u = 0; u <= 0.6; u += 0.5 / half) {
      const col = box.x + toCol(u);
      const limit = Math.floor(fitAt(u) - 2 * tol);
      for (let y = box.y; y < limit; y++) mask[y * w + col] = 0;
    }
  }
}

function polyfit2(us: number[], ys: number[], use: boolean[]): number[] {
  const A = Array.from({ length: 3 }, () => new Array(4).fill(0));
  us.forEach((u, j) => {
    if (!use[j]) return;
    const t = [1, u, u * u];
    for (let r = 0; r < 3; r++) {
      for (let c = 0; c < 3; c++) A[r][c] += t[r] * t[c];
      A[r][3] += t[r] * ys[j];
    }
  });
  for (let col = 0; col < 3; col++) {
    A[col][col] += 1e-9;
    for (let r = 0; r < 3; r++) {
      if (r === col) continue;
      const f = A[r][col] / A[col][col];
      for (let c = col; c < 4; c++) A[r][c] -= f * A[col][c];
    }
  }
  return A.map((row, r) => row[3] / row[r]);
}

function fillHoles(cv: CV, arr: Uint8Array, w: number, h: number): Uint8Array {
  const inv = new Uint8Array(arr.length);
  for (let i = 0; i < arr.length; i++) inv[i] = arr[i] ? 0 : 255;
  const out = new Uint8Array(arr);
  for (const c of components(cv, inv, w, h)) {
    if (c.touchesBorder) continue;
    for (const i of c.pixels) out[i] = 255;
  }
  return out;
}

/** Composantes de `arr` contenant au moins un pixel de `seeds`. */
function keepComponentsTouching(cv: CV, arr: Uint8Array, seeds: Uint8Array, w: number, h: number): Uint8Array {
  const out = new Uint8Array(arr.length);
  for (const c of components(cv, arr, w, h)) {
    if (!c.pixels.some((i) => seeds[i])) continue;
    for (const i of c.pixels) out[i] = 255;
  }
  return out;
}

function boundingBox(arr: Uint8Array, w: number, h: number): Box | null {
  let x0 = w, y0 = h, x1 = -1, y1 = -1;
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      if (!arr[y * w + x]) continue;
      if (x < x0) x0 = x;
      if (x > x1) x1 = x;
      if (y < y0) y0 = y;
      if (y > y1) y1 = y;
    }
  }
  return x1 < 0 ? null : { x: x0, y: y0, w: x1 - x0 + 1, h: y1 - y0 + 1 };
}

function median(values: number[]): number {
  if (!values.length) return 0;
  const s = [...values].sort((p, q) => p - q);
  return s[Math.floor(s.length / 2)];
}

function boxOf(pixels: number[], w: number): Box {
  let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
  for (const i of pixels) {
    const x = i % w;
    const y = (i - x) / w;
    if (x < x0) x0 = x;
    if (x > x1) x1 = x;
    if (y < y0) y0 = y;
    if (y > y1) y1 = y;
  }
  return { x: x0, y: y0, w: x1 - x0 + 1, h: y1 - y0 + 1 };
}

/**
 * Pixels `target` : couleur = moyenne des pixels `source` voisins (flou
 * pondéré). Sert aussi aux pixels transparents : sans ça, le filtrage
 * bilinéaire de la texture mélange le blanc du fond (invisible, alpha 0)
 * dans les bords -> liseré blanc autour de la monture.
 */
function bleedColors(
  cv: CV,
  rgba: Uint8ClampedArray,
  w: number,
  h: number,
  source: Float32Array,
  target: (i: number) => boolean
): void {
  const n = w * h;
  const premul = new cv.Mat(h, w, cv.CV_32FC3);
  const weight = new cv.Mat(h, w, cv.CV_32FC1);
  const p = premul.data32F;
  const wt = weight.data32F;
  for (let i = 0; i < n; i++) {
    wt[i] = source[i];
    for (let c = 0; c < 3; c++) p[i * 3 + c] = rgba[i * 4 + c] * source[i];
  }
  const k = new cv.Size(15, 15);
  cv.GaussianBlur(premul, premul, k, 0);
  cv.GaussianBlur(weight, weight, k, 0);
  const pb = premul.data32F;
  const wb = weight.data32F;
  for (let i = 0; i < n; i++) {
    if (!target(i) || wb[i] < 1e-4) continue;
    for (let c = 0; c < 3; c++) rgba[i * 4 + c] = pb[i * 3 + c] / wb[i];
  }
  premul.delete();
  weight.delete();
}
