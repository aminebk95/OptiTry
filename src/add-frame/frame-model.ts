// Génère un modèle 3D essayable à partir de la face avant détourée :
//  - face avant = plan subdivisé, légèrement cintré (rayon ~ visage), texturé
//    par le PNG détouré (non éclairé : la photo porte déjà sa lumière) ;
//  - épaisseur simulée : 2 copies du plan décalées de 1 mm vers l'arrière,
//    qui ne gardent que les pixels opaques de la monture (pas les verres) ;
//  - branches génériques procédurales de la longueur imprimée, fixées aux
//    extrémités hautes de la face avant, couleur dominante de la monture.
//
// Convention (identique aux autres modèles, cf. scene/glasses-loader.ts) :
// mètres, X = largeur, Y = haut, face avant vers +Z, branches vers -Z,
// pivot (0,0,0) = centre du pont sur le plan le plus avant. Les métadonnées
// `userData.optitry` (exportées en `extras` glTF) donnent au loader la
// largeur de face et la hauteur des verres sans heuristique.
import {
  BoxGeometry,
  BufferAttribute,
  BufferGeometry,
  CanvasTexture,
  CatmullRomCurve3,
  Color,
  DoubleSide,
  Group,
  Mesh,
  MeshBasicMaterial,
  MeshStandardMaterial,
  PlaneGeometry,
  SRGBColorSpace,
  Vector3,
} from "three";
import type { CutoutResult, FrameType } from "./cutout";
import type { FrameMeasures } from "./measure";

/** Rayon de cintrage de la face avant (≈ courbure d'un front/visage). */
export const FRONT_CURVE_RADIUS_MM = 110;
/** Décalage entre les couches d'épaisseur simulée. */
const DEPTH_LAYER_STEP_MM = 1;
const DEPTH_LAYERS = 2;
/** Écartement vers l'extérieur du bout des branches (tête plus large que la
 * face avant au niveau des oreilles). */
const TEMPLE_SPLAY_MM = 6;

export interface OptiTryFrameMeta {
  version: 1;
  source: "photo";
  /** Largeur de la face avant, en mètres (unité du fichier). */
  frontWidth: number;
  /** Hauteur du centre des verres par rapport au pivot (centre du pont), en mètres. */
  lensCenterY: number;
  measures: FrameMeasures;
  frameType: FrameType;
  color: string;
  mmPerPx: number;
}

export interface FrameModelInput {
  /** Image détourée (même contenu que cutout.image), servant de texture. */
  texture: HTMLCanvasElement;
  cutout: CutoutResult;
  mmPerPx: number;
  measures: FrameMeasures;
  frameType: FrameType;
}

export interface FrameModel {
  root: Group;
  meta: OptiTryFrameMeta;
}

export function buildFrameModel({ texture, cutout, mmPerPx, measures, frameType }: FrameModelInput): FrameModel {
  const s = mmPerPx / 1000; // mètres par pixel
  const { width: W, height: H } = cutout.image;
  const { frameBox, bridgeY, hingeY } = cutout;
  const cx = frameBox.x + frameBox.w / 2;
  const R = FRONT_CURVE_RADIUS_MM / 1000;
  const curveZ = (x: number) => -(R - Math.sqrt(Math.max(R * R - x * x, 0)));
  // Pixel image (u, v) -> modèle : origine au centre du pont, Y vers le haut.
  const toX = (u: number) => (u - cx) * s;
  const toY = (v: number) => -(v - bridgeY) * s;

  const root = new Group();
  root.name = "OptiTryPhotoFrame";

  // --- Face avant -------------------------------------------------------------
  const map = new CanvasTexture(texture);
  map.colorSpace = SRGBColorSpace;
  map.anisotropy = 4;

  const frontGeometry = new PlaneGeometry(W * s, H * s, 96, 24);
  frontGeometry.translate((W / 2 - cx) * s, (bridgeY - H / 2) * s, 0);
  // Cintrage : chaque sommet garde son X (la photo est une vue de face, donc
  // une projection : préserver X préserve l'aspect de face) et recule en Z.
  const pos = frontGeometry.getAttribute("position");
  for (let i = 0; i < pos.count; i++) pos.setZ(i, curveZ(pos.getX(i)));
  frontGeometry.computeVertexNormals();

  const frontMaterial = new MeshBasicMaterial({
    name: "photo_front",
    map,
    transparent: true, // verres teintés semi-transparents
    alphaTest: 0.02,
    side: DoubleSide,
  });
  const front = new Mesh(frontGeometry, frontMaterial);
  front.name = "front";
  root.add(front);

  // Couches d'épaisseur : alphaTest élevé -> uniquement la monture opaque
  // (les verres, alpha ≤ 0.75, n'y sont pas : pas de teinte cumulée).
  const depthMaterial = new MeshBasicMaterial({
    name: "photo_depth",
    map,
    alphaTest: 0.9,
    side: DoubleSide,
    color: 0x9a9a9a, // flancs un peu plus sombres que la face
  });
  for (let k = 1; k <= DEPTH_LAYERS; k++) {
    const layer = new Mesh(frontGeometry.clone().translate(0, 0, (-k * DEPTH_LAYER_STEP_MM) / 1000), depthMaterial);
    layer.name = `frontDepth${k}`;
    root.add(layer);
  }

  // --- Branches -----------------------------------------------------------------
  const [r, g, b] = cutout.dominantColor;
  const color = new Color().setRGB(r / 255, g / 255, b / 255, SRGBColorSpace);
  const templeMaterial = new MeshStandardMaterial({
    name: "temple",
    color,
    metalness: frameType === "metal" ? 0.9 : 0,
    roughness: frameType === "metal" ? 0.3 : 0.35,
  });
  const tipMaterial = new MeshStandardMaterial({ name: "temple_tip", color: 0x1c1a1a, roughness: 0.45 });

  const halfW = (frameBox.w / 2) * s;
  const hingeX = halfW - 0.0015;
  const hingeYm = toY(hingeY);
  const backZ = -(DEPTH_LAYERS * DEPTH_LAYER_STEP_MM) / 1000;
  for (const side of [-1, 1] as const) {
    const hinge = new Group();
    hinge.name = side < 0 ? "templeLeft" : "templeRight";
    hinge.position.set(side * hingeX, hingeYm, curveZ(hingeX) + backZ - 0.0015);
    for (const mesh of createTemple(side, measures.templeLengthMm / 1000, frameType, templeMaterial, tipMaterial)) {
      hinge.add(mesh);
    }
    // Tenon : relie l'arrière de la face avant au départ de la branche.
    const lug = new Mesh(new BoxGeometry(0.003, frameType === "metal" ? 0.003 : 0.005, 0.004), templeMaterial);
    lug.position.set(-side * 0.0008, 0, 0.0012);
    hinge.add(lug);
    root.add(hinge);
  }

  const lensCenterYpx = cutout.lenses.length
    ? cutout.lenses.reduce((acc, l) => acc + l.centerY, 0) / cutout.lenses.length
    : frameBox.y + frameBox.h / 2;
  const meta: OptiTryFrameMeta = {
    version: 1,
    source: "photo",
    frontWidth: frameBox.w * s,
    lensCenterY: toY(lensCenterYpx),
    measures,
    frameType,
    color: `#${color.getHexString(SRGBColorSpace)}`,
    mmPerPx,
  };
  root.userData.optitry = meta;
  return { root, meta };
}

/** Branche le long d'une courbe (repère local : charnière à l'origine, vers
 * -Z), section arrondie qui s'affine ; pour le métal, fil fin + embout. */
function createTemple(
  side: -1 | 1,
  length: number,
  frameType: FrameType,
  material: MeshStandardMaterial,
  tipMaterial: MeshStandardMaterial
): Mesh[] {
  const splay = side * (TEMPLE_SPLAY_MM / 1000);
  const raw = [
    new Vector3(0, 0, 0),
    new Vector3(0.3 * splay, 0, -0.35),
    new Vector3(splay, -0.004 / length, -0.7),
    new Vector3(splay, -0.014 / length, -0.85),
    new Vector3(0.85 * splay, -0.035 / length, -0.97),
  ].map((p) => new Vector3(p.x, p.y * length, p.z * length));
  // Ajuste l'échelle pour que la longueur développée = longueur imprimée.
  const k = length / new CatmullRomCurve3(raw).getLength();
  const curve = new CatmullRomCurve3(raw.map((p) => new Vector3(p.x, p.y * k, p.z * k)));

  if (frameType === "metal") {
    const wire = () => ({ h: 0.0016, w: 0.0016 });
    const tip = (t: number) => ({ h: 0.0034 - 0.001 * t, w: 0.0028 });
    return [
      new Mesh(sweep(curve, 0, 0.64, wire, 2), material),
      new Mesh(sweep(curve, 0.6, 1, (t) => tip((t - 0.6) / 0.4), 3), tipMaterial),
    ];
  }
  const acetate = (t: number) => ({ h: 0.0055 - 0.002 * t, w: 0.0028 - 0.0004 * t });
  return [new Mesh(sweep(curve, 0, 1, acetate, 3), material)];
}

/**
 * Extrusion d'une section (superellipse h × w, exposant `p` : 2 = rond, 3 =
 * rectangle arrondi) le long de `curve` entre t0 et t1. Repère de section :
 * « hauteur » ≈ +Y, « épaisseur » ≈ X (la courbe reste proche du plan YZ).
 */
function sweep(
  curve: CatmullRomCurve3,
  t0: number,
  t1: number,
  size: (t: number) => { h: number; w: number },
  p: number
): BufferGeometry {
  const rings = 48;
  const seg = 16;
  const X = new Vector3(1, 0, 0);
  const positions: number[] = [];
  const indices: number[] = [];
  for (let r = 0; r <= rings; r++) {
    const t = t0 + ((t1 - t0) * r) / rings;
    const c = curve.getPointAt(t);
    const T = curve.getTangentAt(t);
    const up = new Vector3().crossVectors(X, T).normalize();
    const across = new Vector3().crossVectors(T, up).normalize();
    const { h, w } = size(t);
    for (let j = 0; j < seg; j++) {
      const a = (j / seg) * Math.PI * 2;
      const ca = Math.cos(a);
      const sa = Math.sin(a);
      const ex = Math.sign(ca) * Math.abs(ca) ** (2 / p);
      const ey = Math.sign(sa) * Math.abs(sa) ** (2 / p);
      const v = c.clone().addScaledVector(across, (w / 2) * ex).addScaledVector(up, (h / 2) * ey);
      positions.push(v.x, v.y, v.z);
    }
  }
  for (let r = 0; r < rings; r++) {
    for (let j = 0; j < seg; j++) {
      const a = r * seg + j;
      const b = r * seg + ((j + 1) % seg);
      const c = a + seg;
      const d = b + seg;
      indices.push(a, c, b, b, c, d);
    }
  }
  // Bouchons (éventail depuis le centre de la première / dernière section).
  for (const [r, flip] of [[0, true], [rings, false]] as const) {
    const center = curve.getPointAt(t0 + ((t1 - t0) * r) / rings);
    const ci = positions.length / 3;
    positions.push(center.x, center.y, center.z);
    for (let j = 0; j < seg; j++) {
      const a = r * seg + j;
      const b = r * seg + ((j + 1) % seg);
      if (flip) indices.push(ci, b, a);
      else indices.push(ci, a, b);
    }
  }
  const geometry = new BufferGeometry();
  geometry.setAttribute("position", new BufferAttribute(new Float32Array(positions), 3));
  geometry.setIndex(indices);
  geometry.computeVertexNormals();
  return geometry;
}

