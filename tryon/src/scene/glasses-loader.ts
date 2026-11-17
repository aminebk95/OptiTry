// Charge une monture 3D : essaie d'abord un fichier .glb (via GLTFLoader) avec
// son JSON de calage (offset/échelle), et si absent/échec, retombe sur une
// monture procédurale (wayfarer / ronde / aviateur) générée en Three.js.
//
// Le GROUP retourné a son origine (0,0,0) au point d'ancrage de la monture
// (nasion du canonical face model, cf. canonical-landmarks.ts). Un .glb
// externe y est calé AUTOMATIQUEMENT (cf. normalizeGlb) avec les mêmes règles
// que les montures procédurales : `offset` et `rotationDeg` ne servent qu'à
// de petits ajustements fins par modèle (cf. panneau de calage, touche D).
import { Box3, Group, Mesh, MeshStandardMaterial, Object3D, Vector3, type Material } from "three";
import { GLTFLoader } from "three/examples/jsm/loaders/GLTFLoader.js";
import { EYE_OFFSET_Y_METERS, FACE_WIDTH_METERS } from "./canonical-landmarks";
import {
  addLensGradient,
  applyFrameColor,
  createLensMaterial,
  createMetalFrameMaterial,
} from "./materials";
import { GLASSES_RENDER_ORDER, LENS_RENDER_ORDER } from "./occlusion-head";
import { createAviatorGlasses } from "./procedural/aviator";
import { createRoundGlasses } from "./procedural/round";
import { createWayfarerGlasses } from "./procedural/wayfarer";
import type { ProceduralGlasses } from "./procedural/common";

export type ProceduralShape = "wayfarer" | "round" | "aviator";
export type GlassesSize = "standard" | "large";

/** Largeur de la face avant = largeur tempe-à-tempe MESURÉE (landmarks
 * 127/356, cf. main.ts) × ce facteur (spec produit). */
const SIZE_FACTORS: Record<GlassesSize, number> = {
  standard: 0.95,
  large: 1.03,
};

/** Matériaux .glb reconnus comme verres / comme monture (noms libres selon
 * l'outil d'export : "lense", "glass", "Lens_mat"...). */
const LENS_MATERIAL_PATTERN = /lens|glass|verre/i;
const FRAME_MATERIAL_PATTERN = /^frame$/i;

/** Épaisseur (fraction de la profondeur totale) de la tranche avant dans
 * laquelle on mesure la largeur de la face avant d'un .glb : exclut les
 * branches, souvent écartées en pose d'exposition produit. */
const FRONT_SLAB_RATIO = 0.15;

/** Config de calage par modèle, fournie par la boutique / la bibliothèque
 * de modèles de base (voir section "Gestion des modèles 3D côté boutique"). */
export interface GlassesConfig {
  id: string;
  label: string;
  shape: ProceduralShape; // fallback procédural si pas de .glb
  modelUrl?: string; // chemin vers le .glb, optionnel en Phase 1
  /** Ajustement fin (mètres), par défaut {0,0,0} : la monture est déjà
   * ancrée au nasion, ceci ne sert qu'à corriger un modèle spécifique. */
  offset: { x: number; y: number; z: number };
  rotationDeg: { x: number; y: number; z: number };
  /** Multiplicateur de taille supplémentaire pour un .glb (défaut 1), en
   * dernier recours si la mesure automatique de la face avant se trompe. */
  glbSizeAdjust?: number;
  /** Noms des matériaux du .glb qui forment la monture (recolorés par
   * setColor). Par défaut : un matériau nommé "frame". Utile pour un fichier
   * dont les matériaux ont des noms d'export arbitraires ("SVGMat"...). */
  frameMaterials?: string[];
  colors: string[]; // couleurs disponibles (hex)
}

export interface LoadedGlasses {
  group: Group;
  config: GlassesConfig;
  /** Largeur charnière-à-charnière telle que construite (avant mise à l'échelle). */
  frontWidthMeters: number;
  /** X local (dans `group`, avant son échelle) des charnières : ±cette valeur.
   * Sert au mode debug pour vérifier l'alignement avec les landmarks 127/356. */
  hingeHalfWidthLocal: number;
  setColor: (hexColor: string) => void;
  setLensTint: (tint: "clear" | "dark") => void;
  /** Applique l'échelle Standard/Large. Le parent de la monture est normalisé
   * pour que FACE_WIDTH_METERS y corresponde à la largeur tempe-à-tempe
   * mesurée à l'écran (cf. main.ts) : la face avant fait donc
   * largeur mesurée × SIZE_FACTORS[size]. */
  applySize: (size: GlassesSize) => void;
}

const loader = new GLTFLoader();

function buildProcedural(shape: ProceduralShape): ProceduralGlasses {
  switch (shape) {
    case "round":
      return createRoundGlasses();
    case "aviator":
      return createAviatorGlasses();
    case "wayfarer":
    default:
      return createWayfarerGlasses();
  }
}

function applyRenderOrder(root: Object3D): void {
  root.traverse((obj) => {
    obj.renderOrder = GLASSES_RENDER_ORDER;
  });
}

function isFrameMaterial(name: string, config: GlassesConfig): boolean {
  return config.frameMaterials ? config.frameMaterials.includes(name) : FRAME_MATERIAL_PATTERN.test(name);
}

function isLensMesh(obj: Object3D): obj is Mesh {
  return obj instanceof Mesh && LENS_MATERIAL_PATTERN.test((obj.material as Material).name);
}

async function tryLoadGlb(url: string): Promise<Group | null> {
  try {
    const gltf = await loader.loadAsync(url);
    return gltf.scene;
  } catch (err) {
    console.warn(`[glasses-loader] échec chargement .glb (${url}), fallback procédural.`, err);
    return null;
  }
}

/**
 * Normalise un .glb d'unité, d'échelle et d'origine arbitraires (Poly,
 * Sketchfab...) sans calage manuel. Suppose la convention glTF usuelle des
 * montures : X = largeur, Y = haut, face avant vers +Z (branches vers -Z).
 *  - Largeur de la face avant : étendue X des sommets dans la tranche avant
 *    (FRONT_SLAB_RATIO), pas de la bbox entière (branches écartées).
 *  - Pivot X : centre de cette face avant ; Z : son plan le plus avant.
 *  - Pivot Y : centre des verres placé au niveau des yeux
 *    (EYE_OFFSET_Y_METERS), comme les montures procédurales.
 * Le résultat est mis à l'échelle pour une face avant de FACE_WIDTH_METERS.
 */
function normalizeGlb(rawScene: Group, sizeAdjust: number): { wrapper: Group; frontWidthMeters: number } {
  rawScene.updateMatrixWorld(true);
  const fromMeta = normalizeFromMeta(rawScene, sizeAdjust);
  if (fromMeta) return fromMeta;
  const box = new Box3().setFromObject(rawScene, true);
  const slabMinZ = box.max.z - FRONT_SLAB_RATIO * (box.max.z - box.min.z);

  const front = new Box3();
  const lenses = new Box3();
  const v = new Vector3();
  rawScene.traverse((obj) => {
    if (!(obj instanceof Mesh)) return;
    const lens = isLensMesh(obj);
    const position = obj.geometry.getAttribute("position");
    for (let i = 0; i < position.count; i++) {
      v.fromBufferAttribute(position, i).applyMatrix4(obj.matrixWorld);
      if (v.z >= slabMinZ) front.expandByPoint(v);
      if (lens) lenses.expandByPoint(v);
    }
  });

  const frontCenter = front.getCenter(new Vector3());
  const rawFrontWidth = Math.max(front.max.x - front.min.x, 1e-6);
  const scale = (FACE_WIDTH_METERS / rawFrontWidth) * sizeAdjust;
  // Sans verres identifiables, on retombe sur le centre vertical de la face avant.
  const lensCenterY = lenses.isEmpty() ? frontCenter.y : lenses.getCenter(new Vector3()).y;

  console.info(
    `[glasses-loader] normalisation .glb : bbox brute=${box.getSize(v).toArray().map((n) => n.toFixed(2)).join("x")}, ` +
      `face avant=${rawFrontWidth.toFixed(2)} (unité du fichier), échelle=×${scale.toExponential(3)}, ` +
      `verres ${lenses.isEmpty() ? "NON trouvés (centre face avant utilisé)" : "trouvés"}.`
  );

  // T * R * S : la translation n'est pas affectée par le scale du même objet,
  // elle doit donc être exprimée APRÈS mise à l'échelle.
  rawScene.position.set(
    -frontCenter.x * scale,
    -lensCenterY * scale + EYE_OFFSET_Y_METERS,
    -front.max.z * scale
  );
  rawScene.scale.setScalar(scale);

  const wrapper = new Group();
  wrapper.add(rawScene);
  return { wrapper, frontWidthMeters: FACE_WIDTH_METERS };
}

/** Métadonnées écrites par la page « Ajouter une monture » (glTF `extras`,
 * relues dans `userData`, cf. add-frame/frame-model.ts). */
interface OptiTryMeta {
  frontWidth: number;
  lensCenterY: number;
}

/**
 * Montures générées depuis une photo : le pivot du nœud est déjà le centre
 * du pont sur le plan le plus avant, et la largeur de face / hauteur des
 * verres sont connues exactement -> pas d'heuristique (la face cintrée et
 * les branches longues fausseraient la mesure par « tranche avant »).
 */
function normalizeFromMeta(rawScene: Group, sizeAdjust: number): { wrapper: Group; frontWidthMeters: number } | null {
  let node: Object3D | null = null;
  rawScene.traverse((obj) => {
    if (!node && obj.userData?.optitry) node = obj;
  });
  if (!node) return null;
  const metaNode: Object3D = node;
  const meta = metaNode.userData.optitry as OptiTryMeta;
  const pivot = metaNode.localToWorld(new Vector3(0, 0, 0));
  const nodeScale = metaNode.getWorldScale(new Vector3()).x;
  const scale = (FACE_WIDTH_METERS / (meta.frontWidth * nodeScale)) * sizeAdjust;
  const lensCenterY = pivot.y + meta.lensCenterY * nodeScale;

  console.info(
    `[glasses-loader] monture photo : face avant=${(meta.frontWidth * 1000).toFixed(1)} mm, ` +
      `verres à ${(meta.lensCenterY * 1000).toFixed(1)} mm du pont, échelle=×${scale.toFixed(3)}.`
  );

  rawScene.position.set(-pivot.x * scale, -lensCenterY * scale + EYE_OFFSET_Y_METERS, -pivot.z * scale);
  rawScene.scale.setScalar(scale);
  const wrapper = new Group();
  wrapper.add(rawScene);
  return { wrapper, frontWidthMeters: FACE_WIDTH_METERS };
}

export async function loadGlasses(config: GlassesConfig): Promise<LoadedGlasses> {
  let group: Group | null = null;
  let procedural: ProceduralGlasses | null = null;
  let frontWidthMeters = FACE_WIDTH_METERS;

  if (config.modelUrl) {
    const rawScene = await tryLoadGlb(config.modelUrl);
    if (rawScene) {
      // `sizeAdjust` est appliqué à l'intérieur du wrapper (donc PAS reflété
      // dans frontWidthMeters) : il n'est pas annulé par applySize().
      ({ wrapper: group, frontWidthMeters } = normalizeGlb(rawScene, config.glbSizeAdjust ?? 1));
    }
  }

  if (!group) {
    procedural = buildProcedural(config.shape);
    group = procedural.group;
    frontWidthMeters = procedural.frontWidthMeters;
  }
  const hingeHalfWidthLocal = (frontWidthMeters * (procedural ? 1 : config.glbSizeAdjust ?? 1)) / 2;

  // Ajustement fin par modèle, par-dessus le calage automatique.
  group.position.set(config.offset.x, config.offset.y, config.offset.z);
  group.rotation.set(
    (config.rotationDeg.x * Math.PI) / 180,
    (config.rotationDeg.y * Math.PI) / 180,
    (config.rotationDeg.z * Math.PI) / 180
  );
  applyRenderOrder(group);

  // Repère la monture et les verres. Procédural : noms de meshes stables
  // (cf. procedural/common.ts). .glb : les noms de NŒUDS sont arbitraires
  // ("Cube", "Plane"...), on s'appuie donc sur les noms de MATÉRIAUX du
  // fichier ; un matériau "frame" est remplacé par un vrai métal recolorable,
  // les autres (textures, plaquettes...) sont conservés tels quels.
  let frameMaterial: MeshStandardMaterial | null = procedural?.frameMaterial ?? null;
  const lensMeshes: Mesh[] = [];
  group.traverse((obj) => {
    if (!(obj instanceof Mesh)) return;
    if (procedural) {
      if (obj.name === "lensLeft" || obj.name === "lensRight") lensMeshes.push(obj);
      return;
    }
    if (isLensMesh(obj)) {
      lensMeshes.push(obj);
    } else if (isFrameMaterial((obj.material as Material).name, config)) {
      frameMaterial ??= createMetalFrameMaterial();
      obj.material = frameMaterial;
    }
  });
  if (!frameMaterial) {
    console.warn(`[glasses-loader] aucun matériau "frame" trouvé dans ${config.modelUrl}, couleur non modifiable.`);
  }

  const lensSide = (lensMeshes[0]?.material as Material | undefined)?.side;
  const lensMaterials = {
    clear: createLensMaterial("clear", lensSide),
    dark: createLensMaterial("dark", lensSide),
  };
  for (const lens of lensMeshes) {
    addLensGradient(lens.geometry);
    lens.renderOrder = LENS_RENDER_ORDER;
  }

  const setColor = (hexColor: string) => {
    if (frameMaterial) applyFrameColor(frameMaterial, hexColor);
  };

  const setLensTint = (tint: "clear" | "dark") => {
    for (const lens of lensMeshes) lens.material = lensMaterials[tint];
  };

  const applySize = (size: GlassesSize) => {
    const targetWidth = FACE_WIDTH_METERS * SIZE_FACTORS[size];
    group!.scale.setScalar(targetWidth / frontWidthMeters);
  };
  applySize("standard");

  return { group, config, frontWidthMeters, hingeHalfWidthLocal, setColor, setLensTint, applySize };
}
