// Page « Ajouter une monture » : photo de face + mesures imprimées sur la
// branche -> détourage (OpenCV.js) -> échelle -> modèle Three.js -> .glb.
// Chaque étape est affichée pour validation par la boutique.
//
// Dev : ?photo=/test/monture.jpg charge directement une photo de test.
import {
  AmbientLight,
  DirectionalLight,
  PerspectiveCamera,
  PMREMGenerator,
  Scene,
  WebGLRenderer,
  type Group,
} from "three";
import { OrbitControls } from "three/examples/jsm/controls/OrbitControls.js";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";
import { emitAutoFailed, emitError, emitFrameCreated } from "../bridge";
import { saveCustomFrame } from "../custom-frames";
import {
  analyzePhoto,
  cropAndResize,
  cutoutFrame,
  type Box,
  type CV,
  type CutoutResult,
  type FrameType,
  type PhotoAnalysis,
} from "./cutout";
import { downloadBlob, exportGlb, renderThumbnail } from "./export";
import { buildFrameModel, type FrameModel } from "./frame-model";
import { computeScale, measureLenses, parseFrameMarking, RIM_EDGE_MM, type FrameMeasures } from "./measure";
import { loadOpenCv } from "./opencv";
import { UPLOAD_AVAILABLE, uploadFrame } from "./upload";
import { checkFrontalView, MAX_ASYMMETRY_PCT, type ViewCheck } from "./view-check";

/** Taille max (px) de la photo pour la 1re passe (localisation de la monture). */
const MAX_PHOTO_SIZE = 1600;
/** Taille max (px) de la photo d'origine gardée en mémoire pour la 2e passe. */
const MAX_SOURCE_SIZE = 4096;
/** 2e passe : la monture est recadrée dans la photo d'origine et ramenée à
 * cette largeur (assez pour des bords nets, texture finale < 2048 px). */
const TARGET_FRAME_PX = 1100;
/** En dessous de cette largeur de monture dans la photo d'origine : photo
 * basse résolution (catalogue), on avertit avant d'agrandir. */
const LOW_RES_FRAME_PX = 800;
/** Agrandissement bicubique maximal : au-delà on n'invente que du flou. */
const MAX_UPSCALE = 3;
/** Écart verre mesuré / imprimé au-delà duquel on alerte. */
const LENS_DEVIATION_WARN_PCT = 8;

const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;

const photoInput = $<HTMLInputElement>("photo-input");
const photoName = $<HTMLParagraphElement>("photo-name");
const markingInput = $<HTMLInputElement>("marking");
const lensInput = $<HTMLInputElement>("lens-width");
const bridgeInput = $<HTMLInputElement>("bridge-width");
const templeInput = $<HTMLInputElement>("temple-length");
const labelInput = $<HTMLInputElement>("frame-label");
const processBtn = $<HTMLButtonElement>("process-btn");
const statusEl = $<HTMLParagraphElement>("status");

const stepCutout = $<HTMLElement>("step-cutout");
const cutoutCanvas = $<HTMLCanvasElement>("cutout-canvas");
const thresholdInput = $<HTMLInputElement>("threshold");
const thresholdVal = $<HTMLOutputElement>("threshold-val");
const thresholdAutoBtn = $<HTMLButtonElement>("threshold-auto");
const shadowsInput = $<HTMLInputElement>("shadows");
const trimTemplesInput = $<HTMLInputElement>("trim-temples");
const cutoutInfo = $<HTMLParagraphElement>("cutout-info");
const resWarn = $<HTMLParagraphElement>("res-warn");
const viewWarn = $<HTMLDivElement>("view-warn");
const viewWarnText = $<HTMLParagraphElement>("view-warn-text");
const viewOverrideBtn = $<HTMLButtonElement>("view-override-btn");
const photoUrlInput = $<HTMLInputElement>("photo-url");
const photoUrlBtn = $<HTMLButtonElement>("photo-url-btn");
const validateBtn = $<HTMLButtonElement>("validate-btn");

const stepScale = $<HTMLElement>("step-scale");
const scaleCanvas = $<HTMLCanvasElement>("scale-canvas");
const scaleFacts = $<HTMLDListElement>("scale-facts");
const scaleWarn = $<HTMLParagraphElement>("scale-warn");

const stepModel = $<HTMLElement>("step-model");
const viewerCanvas = $<HTMLCanvasElement>("viewer-canvas");
const colorSwatch = $<HTMLSpanElement>("color-swatch");
const colorHex = $<HTMLElement>("color-hex");

const stepExport = $<HTMLElement>("step-export");
const thumbImg = $<HTMLImageElement>("thumb");
const tryBtn = $<HTMLButtonElement>("try-btn");
const dlGlbBtn = $<HTMLButtonElement>("dl-glb-btn");
const dlThumbBtn = $<HTMLButtonElement>("dl-thumb-btn");
const uploadBtn = $<HTMLButtonElement>("upload-btn");
const exportInfo = $<HTMLParagraphElement>("export-info");

interface State {
  /** Photo d'origine (bornée à MAX_SOURCE_SIZE), pour la 2e passe. */
  source: ImageData | null;
  /** Version réduite (≤ MAX_PHOTO_SIZE) : 1re passe, localisation. */
  photo: ImageData | null;
  analysis: PhotoAnalysis | null;
  cutout: CutoutResult | null;
  model: FrameModel | null;
  glb: Blob | null;
  thumbnail: Blob | null;
  viewCheck: ViewCheck | null;
  /** « Continuer quand même » cliqué malgré une vue non frontale. */
  viewOverride: boolean;
}
const state: State = { source: null, viewCheck: null, viewOverride: false, photo: null, analysis: null, cutout: null, model: null, glb: null, thumbnail: null };

function setStatus(message: string, error = false): void {
  statusEl.textContent = message;
  statusEl.classList.toggle("error", error);
}

function frameType(): FrameType {
  return (document.querySelector<HTMLInputElement>('input[name="frame-type"]:checked')?.value ?? "acetate") as FrameType;
}

function measures(): FrameMeasures {
  return {
    lensWidthMm: parseFloat(lensInput.value),
    bridgeWidthMm: parseFloat(bridgeInput.value),
    templeLengthMm: parseFloat(templeInput.value),
  };
}

function frameLabel(): string {
  const m = measures();
  return labelInput.value.trim() || `Monture ${m.lensWidthMm}□${m.bridgeWidthMm} ${m.templeLengthMm}`;
}

function showSteps(upTo: number): void {
  [stepCutout, stepScale, stepModel, stepExport].forEach((el, i) => el.classList.toggle("hidden", i + 2 > upTo));
}

// ---------------------------------------------------------------------------
// 1. Photo & mesures
// ---------------------------------------------------------------------------

async function loadPhoto(source: Blob, name: string): Promise<void> {
  // JPG / PNG / WebP : décodés nativement par le navigateur.
  // imageOrientation "from-image" : respecte l'EXIF des photos de téléphone.
  let bitmap: ImageBitmap;
  try {
    bitmap = await createImageBitmap(source, { imageOrientation: "from-image" });
  } catch {
    throw new Error("format d'image non pris en charge (JPG, PNG ou WebP attendu).");
  }
  state.source = rasterize(bitmap, MAX_SOURCE_SIZE);
  state.photo = rasterize(bitmap, MAX_PHOTO_SIZE);
  flattenOnWhite(state.source);
  state.analysis = null;
  state.viewOverride = false;
  const transparentPct = flattenOnWhite(state.photo);
  photoName.textContent =
    `${name} — ${bitmap.width}×${bitmap.height} px` +
    (transparentPct > 1 ? ` · image déjà détourée (fond transparent à ${Math.round(transparentPct)} %), posée sur fond blanc` : "");
  processBtn.disabled = false;
  showSteps(1);
}

function rasterize(bitmap: ImageBitmap, maxSize: number): ImageData {
  const scale = Math.min(1, maxSize / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(bitmap.width * scale);
  canvas.height = Math.round(bitmap.height * scale);
  const ctx = canvas.getContext("2d", { willReadFrequently: true })!;
  ctx.imageSmoothingQuality = "high";
  ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  return ctx.getImageData(0, 0, canvas.width, canvas.height);
}

/**
 * Aplatit l'image sur blanc pur et renvoie la part de pixels transparents. Les photos
 * catalogue PNG/WebP sont souvent déjà détourées : fond (et verres) à alpha 0
 * avec RGB = noir, que le détourage prendrait pour la monture.
 */
function flattenOnWhite(image: ImageData): number {
  const d = image.data;
  let transparent = 0;
  for (let i = 0; i < d.length; i += 4) {
    const a = d[i + 3] / 255;
    if (a < 0.98) transparent++;
    for (let c = 0; c < 3; c++) d[i + c] = d[i + c] * a + 255 * (1 - a);
    d[i + 3] = 255;
  }
  return (100 * transparent) / (d.length / 4);
}

photoInput.addEventListener("change", () => {
  const file = photoInput.files?.[0];
  if (file) void loadPhoto(file, file.name).catch((err) => setStatus(`Photo illisible : ${errMsg(err)}`, true));
});

/** Import depuis l'URL d'une image fournisseur. Le site doit autoriser le
 * chargement depuis une autre origine (CORS) : sinon le navigateur refuse
 * de nous donner les pixels, et il faut passer par un téléchargement. */
async function importFromUrl(url: string): Promise<void> {
  setStatus("Téléchargement de l'image…");
  let res: Response;
  try {
    res = await fetch(url, { mode: "cors" });
  } catch {
    throw new Error(
      "image inaccessible depuis cette page (le site du fournisseur bloque le chargement externe — CORS). " +
        "Enregistrez l'image puis choisissez-la avec le bouton « Prendre / choisir une photo »."
    );
  }
  if (!res.ok) throw new Error(`le serveur a répondu ${res.status}.`);
  const blob = await res.blob();
  if (blob.type && !blob.type.startsWith("image/")) throw new Error(`ce lien ne pointe pas vers une image (${blob.type}).`);
  await loadPhoto(blob, decodeURIComponent(new URL(url, location.href).pathname.split("/").pop() || url));
  setStatus("");
}

photoUrlBtn.addEventListener("click", () => {
  const url = photoUrlInput.value.trim();
  if (url) void importFromUrl(url).catch((err) => setStatus(`Import impossible : ${errMsg(err)}`, true));
});

function errMsg(err: unknown): string {
  return err instanceof Error ? err.message : String(err);
}

markingInput.addEventListener("input", () => {
  const m = parseFrameMarking(markingInput.value);
  if (!m) return;
  lensInput.value = String(m.lensWidthMm);
  bridgeInput.value = String(m.bridgeWidthMm);
  templeInput.value = String(m.templeLengthMm);
});

processBtn.addEventListener("click", () => void runCutout(true));

// ---------------------------------------------------------------------------
// 2. Détourage
// ---------------------------------------------------------------------------

/** Vrai si le détourage a abouti (state.cutout rempli). */
async function runCutout(resetThreshold: boolean): Promise<boolean> {
  if (!state.photo) return false;
  processBtn.disabled = true;
  try {
    setStatus("Chargement d'OpenCV…");
    const { cv } = await loadOpenCv();
    if (!state.analysis) {
      setStatus("Localisation de la monture…");
      await nextFrame();
      state.analysis = prepareAnalysis(cv);
    }
    if (resetThreshold) thresholdInput.value = String(state.analysis.autoThreshold);
    setStatus("Détourage…");
    await nextFrame();
    renderCutout(cv);
    setStatus("");
    showSteps(2);
    stepCutout.scrollIntoView({ behavior: "smooth", block: "start" });
    return true;
  } catch (err) {
    setStatus(String(err instanceof Error ? err.message : err), true);
    emitError(`Ajout monture : ${err}`);
    return false;
  } finally {
    processBtn.disabled = false;
  }
}

/**
 * 1re passe sur la photo réduite pour localiser la monture, puis 2e passe sur
 * un recadrage de la photo d'origine ramené à TARGET_FRAME_PX de large :
 * réduction si la photo est grande, agrandissement bicubique si la monture
 * est trop petite (photos catalogue basse résolution).
 */
function prepareAnalysis(cv: CV): PhotoAnalysis {
  const photo = state.photo!;
  const source = state.source!;
  const first = cutoutFrame(cv, analyzePhoto(cv, photo), {
    frameType: frameType(),
    suppressShadows: shadowsInput.checked,
    trimTemples: trimTemplesInput.checked,
  });
  const k = source.width / photo.width;
  const fb = first.frameBox;
  const frameWidthSrc = fb.w * k;
  const margin = 0.15 * frameWidthSrc;
  const x0 = Math.max(0, Math.floor((first.crop.x + fb.x) * k - margin));
  const y0 = Math.max(0, Math.floor((first.crop.y + fb.y) * k - margin));
  const region: Box = {
    x: x0,
    y: y0,
    w: Math.min(source.width, Math.ceil((first.crop.x + fb.x + fb.w) * k + margin)) - x0,
    h: Math.min(source.height, Math.ceil((first.crop.y + fb.y + fb.h) * k + margin)) - y0,
  };
  const factor = Math.min(MAX_UPSCALE, TARGET_FRAME_PX / frameWidthSrc);

  const lowRes = frameWidthSrc < LOW_RES_FRAME_PX;
  resWarn.classList.toggle("hidden", !lowRes);
  resWarn.textContent = lowRes
    ? `Photo basse résolution : la monture ne fait que ${Math.round(frameWidthSrc)} px de large (< ${LOW_RES_FRAME_PX} px). ` +
      `Agrandie ×${factor.toFixed(2)} (bicubique) avant détourage ; les détails fins restent limités, ` +
      `préférez l'image la plus grande disponible chez le fournisseur.`
    : "";
  return analyzePhoto(cv, cropAndResize(cv, source, region, factor));
}

function renderCutout(cv: CV): void {
  const a = state.analysis!;
  const threshold = parseFloat(thresholdInput.value);
  thresholdVal.textContent = threshold.toFixed(3);
  const cutout = cutoutFrame(cv, a, {
    frameType: frameType(),
    threshold,
    suppressShadows: shadowsInput.checked,
    trimTemples: trimTemplesInput.checked,
  });
  state.cutout = cutout;
  drawImage(cutoutCanvas, cutout);

  const tinted = cutout.lenses.filter((l) => l.tinted);
  const lensText = cutout.lenses.length
    ? `${cutout.lenses.length} verre(s) détecté(s)` +
      (tinted.length ? `, teinté(s) (opacité ${tinted.map((l) => l.alpha.toFixed(2)).join(" / ")})` : ", clairs (transparents)") +
      (cutout.lenses.some((l) => !l.colorBounded) ? " — contour estimé (verre de même couleur que la monture)" : "")
    : "aucun verre détecté (monture sans cercle ou seuil trop haut ?)";
  cutoutInfo.textContent = `Monture : ${cutout.frameBox.w}×${cutout.frameBox.h} px · ${lensText} · seuil auto ${a.autoThreshold.toFixed(3)}`;
  renderViewCheck(checkFrontalView(cutout));
}

function renderViewCheck(check: ViewCheck): void {
  state.viewCheck = check;
  viewWarn.classList.toggle("hidden", check.frontal);
  viewOverrideBtn.classList.toggle("hidden", state.viewOverride);
  validateBtn.disabled = !check.frontal && !state.viewOverride;
  // Silhouette symétrique mais verres manquants : ce n'est pas l'angle, c'est
  // le détourage (cercle ouvert, seuil) — ne pas accuser la photo à tort.
  const lensesMissing = check.lensCount < 2 && check.areaDiffPct <= MAX_ASYMMETRY_PCT;
  const details = [
    check.lensDiffPct === null
      ? `${check.lensCount} verre(s) détecté(s) au lieu de 2`
      : `écart de largeur des verres ${check.lensDiffPct} %`,
    `écart de surface gauche/droite ${check.areaDiffPct} %`,
  ];
  viewWarnText.textContent =
    (lensesMissing
      ? `Verres non détectés (${check.lensCount}/2) : les branches vues à travers resteraient opaques. ` +
        `Vérifiez que les cercles sont complets sur le damier (baisser le seuil, ou décocher « Retirer les branches »). `
      : `Photo de trois quarts détectée : utilisez la vue de face du produit. `) +
    `(${details.join(", ")} ; tolérance ${MAX_ASYMMETRY_PCT} %)` +
    (state.viewOverride ? " — génération autorisée manuellement, le résultat sera dégradé." : "");
}

viewOverrideBtn.addEventListener("click", () => {
  state.viewOverride = true;
  if (state.viewCheck) renderViewCheck(state.viewCheck);
});

let cutoutTimer = 0;
function scheduleCutout(): void {
  thresholdVal.textContent = parseFloat(thresholdInput.value).toFixed(3);
  // Le réglage invalide la suite : la boutique doit revalider.
  showSteps(2);
  clearTimeout(cutoutTimer);
  cutoutTimer = window.setTimeout(async () => {
    try {
      const { cv } = await loadOpenCv();
      renderCutout(cv);
    } catch (err) {
      cutoutInfo.textContent = String(err instanceof Error ? err.message : err);
    }
  }, 120);
}

thresholdInput.addEventListener("input", scheduleCutout);
shadowsInput.addEventListener("change", scheduleCutout);
trimTemplesInput.addEventListener("change", scheduleCutout);
document.querySelectorAll('input[name="frame-type"]').forEach((el) => el.addEventListener("change", () => state.analysis && scheduleCutout()));
thresholdAutoBtn.addEventListener("click", () => {
  if (!state.analysis) return;
  thresholdInput.value = String(state.analysis.autoThreshold);
  scheduleCutout();
});

validateBtn.addEventListener("click", () => void validateCutout());

// ---------------------------------------------------------------------------
// 3. Échelle -> 4. Modèle -> 5. Export
// ---------------------------------------------------------------------------

/** Vrai si le modèle et sa miniature ont été générés. */
async function validateCutout(): Promise<boolean> {
  const cutout = state.cutout;
  if (!cutout || (state.viewCheck && !state.viewCheck.frontal && !state.viewOverride)) return false;
  const m = measures();
  if (![m.lensWidthMm, m.bridgeWidthMm, m.templeLengthMm].every((v) => v > 0)) {
    setStatus("Mesures invalides.", true);
    return false;
  }
  validateBtn.disabled = true;
  try {
    const scale = computeScale(cutout.frameBox.w, m);
    renderScale(cutout, m, scale.mmPerPx, scale.realWidthMm);
    showSteps(3);

    const texture = document.createElement("canvas");
    drawImage(texture, cutout);
    disposeModel();
    state.model = buildFrameModel({ texture, cutout, mmPerPx: scale.mmPerPx, measures: m, frameType: frameType() });
    showModel(state.model.root);
    colorSwatch.style.background = state.model.meta.color;
    colorHex.textContent = state.model.meta.color;
    showSteps(4);

    exportInfo.textContent = "Export…";
    showSteps(5);
    state.glb = await exportGlb(state.model.root);
    state.thumbnail = await renderThumbnail(state.model.root);
    thumbImg.src = URL.createObjectURL(state.thumbnail);
    exportInfo.textContent = `Modèle : ${(state.glb.size / 1024).toFixed(0)} Ko (.glb, texture PNG incluse).`;
    stepScale.scrollIntoView({ behavior: "smooth", block: "start" });
    return true;
  } catch (err) {
    exportInfo.textContent = String(err instanceof Error ? err.message : err);
    emitError(`Ajout monture : ${err}`);
    return false;
  } finally {
    validateBtn.disabled = false;
  }
}

function renderScale(cutout: CutoutResult, m: FrameMeasures, mmPerPx: number, realWidthMm: number): void {
  const ctx = drawImage(scaleCanvas, cutout);
  const { frameBox: fb } = cutout;
  const lw = Math.max(2, cutout.image.width / 400);
  ctx.lineWidth = lw;
  ctx.font = `${Math.round(cutout.image.width / 38)}px system-ui, sans-serif`;
  ctx.textAlign = "center";

  // Largeur totale.
  const yArrow = fb.y + fb.h + lw * 2;
  ctx.strokeStyle = ctx.fillStyle = "#2563eb";
  arrow(ctx, fb.x, yArrow, fb.x + fb.w, yArrow, lw * 5);
  label(ctx, `${realWidthMm} mm = ${fb.w} px`, fb.x + fb.w / 2, yArrow - lw * 3);

  // Verres : boîte + largeur mesurée.
  const checks = measureLenses(cutout.lenses, mmPerPx, m.lensWidthMm);
  cutout.lenses.forEach((l, i) => {
    const bad = Math.abs(checks[i].deviationPct) > LENS_DEVIATION_WARN_PCT;
    ctx.strokeStyle = ctx.fillStyle = bad ? "#d97706" : "#059669";
    ctx.setLineDash([lw * 4, lw * 3]);
    ctx.strokeRect(l.box.x, l.box.y, l.box.w, l.box.h);
    ctx.setLineDash([]);
    label(ctx, `${checks[i].measuredMm} mm`, l.box.x + l.box.w / 2, l.box.y + l.box.h / 2);
  });

  // Pivot (centre du pont) et hauteur des charnières.
  const cx = fb.x + fb.w / 2;
  ctx.strokeStyle = "#dc2626";
  ctx.beginPath();
  ctx.moveTo(cx - lw * 8, cutout.bridgeY);
  ctx.lineTo(cx + lw * 8, cutout.bridgeY);
  ctx.moveTo(cx, cutout.bridgeY - lw * 8);
  ctx.lineTo(cx, cutout.bridgeY + lw * 8);
  ctx.stroke();
  ctx.fillStyle = "#dc2626";
  for (const x of [fb.x, fb.x + fb.w]) {
    ctx.beginPath();
    ctx.arc(x, cutout.hingeY, lw * 4, 0, Math.PI * 2);
    ctx.fill();
  }

  const facts: [string, string][] = [
    ["Largeur réelle estimée", `2 × ${m.lensWidthMm} + ${m.bridgeWidthMm} + 2 × ${RIM_EDGE_MM} = ${realWidthMm} mm`],
    ["Largeur photo", `${fb.w} px`],
    ["Échelle", `${mmPerPx.toFixed(4)} mm/px (${(1 / mmPerPx).toFixed(2)} px/mm)`],
    ["Hauteur monture", `${(fb.h * mmPerPx).toFixed(1)} mm`],
    ...checks.map((c, i): [string, string] => [`Verre ${i + 1}`, `${c.measuredMm} mm visible / ${c.expectedMm} mm attendu (${m.lensWidthMm} − 2 mm de sertissage) (${c.deviationPct > 0 ? "+" : ""}${c.deviationPct} %)`]),
  ];
  scaleFacts.replaceChildren(
    ...facts.flatMap(([k, v]) => {
      const dt = document.createElement("dt");
      dt.textContent = k;
      const dd = document.createElement("dd");
      dd.textContent = v;
      return [dt, dd];
    })
  );
  const off = checks.filter((c) => Math.abs(c.deviationPct) > LENS_DEVIATION_WARN_PCT);
  scaleWarn.classList.toggle("hidden", !off.length && checks.length > 0);
  scaleWarn.textContent = !checks.length
    ? "Verres non détectés : échelle basée uniquement sur la largeur totale (non vérifiable)."
    : `Écart verre mesuré / imprimé > ${LENS_DEVIATION_WARN_PCT} % : vérifier les mesures saisies, le détourage (bords ou ombre gardés) ou la perspective de la photo.`;
}

function arrow(ctx: CanvasRenderingContext2D, x0: number, y: number, x1: number, _y1: number, head: number): void {
  ctx.beginPath();
  ctx.moveTo(x0, y);
  ctx.lineTo(x1, y);
  ctx.moveTo(x0 + head, y - head / 2);
  ctx.lineTo(x0, y);
  ctx.lineTo(x0 + head, y + head / 2);
  ctx.moveTo(x1 - head, y - head / 2);
  ctx.lineTo(x1, y);
  ctx.lineTo(x1 - head, y + head / 2);
  ctx.stroke();
}

function label(ctx: CanvasRenderingContext2D, text: string, x: number, y: number): void {
  const color = ctx.fillStyle;
  const metrics = ctx.measureText(text);
  const h = parseInt(ctx.font, 10);
  ctx.fillStyle = "rgba(255,255,255,0.85)";
  ctx.fillRect(x - metrics.width / 2 - h * 0.3, y - h * 0.95, metrics.width + h * 0.6, h * 1.3);
  ctx.fillStyle = color;
  ctx.fillText(text, x, y);
}

/** Dessine l'image détourée (RGBA) dans un canvas à sa taille native ;
 * le CSS l'ajuste à la largeur de la carte. */
function drawImage(canvas: HTMLCanvasElement, cutout: CutoutResult): CanvasRenderingContext2D {
  const { width, height, data } = cutout.image;
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d")!;
  ctx.putImageData(new ImageData(new Uint8ClampedArray(data), width, height), 0, 0);
  return ctx;
}

// ---------------------------------------------------------------------------
// Visionneuse 3D
// ---------------------------------------------------------------------------

const viewer = (() => {
  const renderer = new WebGLRenderer({ canvas: viewerCanvas, antialias: true, alpha: true });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
  const scene = new Scene();
  scene.environment = new PMREMGenerator(renderer).fromScene(new RoomEnvironment(), 0.04).texture;
  scene.add(new AmbientLight(0xffffff, 0.5));
  const light = new DirectionalLight(0xffffff, 1.1);
  light.position.set(0.3, 0.5, 1);
  scene.add(light);
  const camera = new PerspectiveCamera(32, 16 / 10, 0.01, 10);
  camera.position.set(0.07, 0.03, 0.15);
  const controls = new OrbitControls(camera, viewerCanvas);
  controls.enableDamping = true;
  controls.autoRotate = true;
  controls.autoRotateSpeed = 1.5;
  controls.target.set(0, -0.005, -0.03);
  controls.addEventListener("start", () => (controls.autoRotate = false));

  function resize(): void {
    const w = viewerCanvas.clientWidth;
    const h = viewerCanvas.clientHeight;
    if (!w || !h) return;
    if (viewerCanvas.width !== Math.round(w * renderer.getPixelRatio())) {
      renderer.setSize(w, h, false);
      camera.aspect = w / h;
      camera.updateProjectionMatrix();
    }
  }
  renderer.setAnimationLoop(() => {
    if (stepModel.classList.contains("hidden")) return;
    resize();
    controls.update();
    renderer.render(scene, camera);
  });
  return { scene, controls };
})();

let shownModel: Group | null = null;

function showModel(root: Group): void {
  if (shownModel) viewer.scene.remove(shownModel);
  shownModel = root;
  viewer.scene.add(root);
  viewer.controls.autoRotate = true;
}

function disposeModel(): void {
  if (!shownModel) return;
  viewer.scene.remove(shownModel);
  shownModel.traverse((obj) => {
    const mesh = obj as { geometry?: { dispose(): void } };
    mesh.geometry?.dispose();
  });
  shownModel = null;
}

// ---------------------------------------------------------------------------
// Export / essai
// ---------------------------------------------------------------------------

function fileBase(): string {
  return frameLabel()
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/[^a-z0-9]+/gi, "-")
    .replace(/^-|-$/g, "")
    .toLowerCase();
}

dlGlbBtn.addEventListener("click", () => state.glb && downloadBlob(state.glb, `${fileBase()}.glb`));
dlThumbBtn.addEventListener("click", () => state.thumbnail && downloadBlob(state.thumbnail, `${fileBase()}.png`));

tryBtn.addEventListener("click", async () => {
  if (!state.glb || !state.thumbnail || !state.model) return;
  const id = `photo-${Date.now().toString(36)}`;
  const label = frameLabel();
  try {
    await saveCustomFrame({ id, label, createdAt: Date.now(), glb: state.glb, thumbnail: state.thumbnail, meta: state.model.meta });
    emitFrameCreated({ id, label, meta: state.model.meta });
    location.href = `./index.html?frame=${encodeURIComponent(id)}`;
  } catch (err) {
    exportInfo.textContent = `Enregistrement local impossible : ${err}`;
  }
});

uploadBtn.disabled = !UPLOAD_AVAILABLE;
if (UPLOAD_AVAILABLE) {
  // Dans l'application : l'envoi lie directement le modèle à l'article.
  uploadBtn.textContent = "Enregistrer dans l'article";
  uploadBtn.title = "Envoie le modèle 3D et sa miniature dans votre boutique";
  uploadBtn.classList.replace("ghost", "primary");
}
/** Envoie le modèle à l'application (liaison à l'article) ; vrai si accepté. */
async function uploadToArticle(): Promise<boolean> {
  if (!state.glb || !state.thumbnail || !state.model) return false;
  uploadBtn.disabled = true;
  exportInfo.textContent = "Envoi en cours…";
  try {
    await uploadFrame({ id: fileBase(), label: frameLabel(), glb: state.glb, thumbnail: state.thumbnail, meta: state.model.meta });
    exportInfo.textContent = "Modèle enregistré dans l'article.";
    return true;
  } catch (err) {
    exportInfo.textContent = String(err instanceof Error ? err.message : err);
    uploadBtn.disabled = false;
    return false;
  }
}

uploadBtn.addEventListener("click", () => void uploadToArticle());

function nextFrame(): Promise<void> {
  return new Promise((resolve) => requestAnimationFrame(() => setTimeout(resolve, 0)));
}

// Pré-remplissage par l'URL : ?marking=52-18-140&type=metal&label=Marque%20Modèle
// (l'application Android les fournit depuis l'article en cours de modification).
// ?photo=URL charge une photo (dev : photo de test ; application : photo
// détourée du scanner de lunettes). Avec &auto=1, tout s'enchaîne sans clic :
// détourage -> contrôle de la vue de face -> modèle -> envoi dans l'article.
// En cas d'échec, la page reste en mode manuel et l'hôte est prévenu.
const params = new URLSearchParams(location.search);
const labelParam = params.get("label");
if (labelParam) labelInput.value = labelParam;
const marking = params.get("marking");
if (marking) {
  markingInput.value = marking;
  markingInput.dispatchEvent(new Event("input"));
}
if (params.get("type") === "metal") document.querySelector<HTMLInputElement>('input[value="metal"]')!.checked = true;
const photoUrl = params.get("photo");
if (photoUrl) {
  fetch(photoUrl)
    .then((res) => {
      if (!res.ok) throw new Error(`${res.status}`);
      return res.blob();
    })
    .then((blob) => loadPhoto(blob, photoUrl.split("/").pop() ?? photoUrl))
    .then(() => (params.get("auto") === "1" ? runAuto() : runCutout(true).then(() => undefined)))
    .catch((err) => {
      setStatus(`Photo introuvable (${photoUrl}) : ${errMsg(err)}`, true);
      if (params.get("auto") === "1") emitAutoFailed(`photo introuvable : ${errMsg(err)}`);
    });
}

/** Génération automatique du modèle 3D à partir de la photo fournie. */
async function runAuto(): Promise<void> {
  const fail = (reason: string) => {
    setStatus(`Génération automatique interrompue : ${reason} Ajustez puis validez manuellement.`, true);
    emitAutoFailed(reason);
  };
  if (!(await runCutout(true)) || !state.cutout) return fail("détourage impossible.");
  if (state.viewCheck && !state.viewCheck.frontal) {
    return fail("la monture ne semble pas photographiée de face, ou ses verres ne sont pas détectés.");
  }
  if (!(await validateCutout())) return fail("mesures manquantes ou modèle impossible à générer.");
  if (!(await uploadToArticle())) return fail("envoi du modèle impossible.");
}
