// Charge une monture 3D : essaie d'abord un fichier .glb (via GLTFLoader) avec
// son JSON de calage (offset/échelle), et si absent/échec, retombe sur une
// monture procédurale (wayfarer / ronde / aviateur) générée en Three.js.
//
// Le GROUP retourné a son origine (0,0,0) au point d'ancrage de la monture
// (nasion du canonical face model, cf. canonical-landmarks.ts) : `offset` et
// `rotationDeg` ne servent plus qu'à de PETITS ajustements fins par modèle
// (quelques mm pour un modèle déjà calé), ou à un calage plus large pour un
// .glb externe pas encore calibré (cf. panneau de calage, touche D).
import { Box3, Group, Mesh, MeshStandardMaterial, Object3D, Vector3, type Material } from "three";
import { GLTFLoader } from "three/examples/jsm/loaders/GLTFLoader.js";
import { FACE_WIDTH_METERS } from "./canonical-landmarks";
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

/** Facteur d'échelle Standard/Large appliqué à FACE_WIDTH_METERS (spec produit). */
const SIZE_FACTORS: Record<GlassesSize, number> = {
  standard: 1.0,
  large: 1.08,
};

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
  /** Largeur cible (mètres) à laquelle normaliser automatiquement le .glb
   * au chargement (unités d'origine du fichier souvent arbitraires/inconnues).
   * Par défaut : largeur tempe-à-tempe du canonical face model. */
  glbFrontWidthMeters?: number;
  /** Multiplicateur de taille supplémentaire pour un .glb (défaut 1), utile
   * quand la bounding box du fichier ne correspond pas exactement à la
   * largeur "monture portée" (ex: branches écartées en pose d'exposition
   * produit, qui élargissent la bbox au-delà de la vraie largeur du visage). */
  glbSizeAdjust?: number;
  colors: string[]; // couleurs disponibles (hex)
}

export interface LoadedGlasses {
  group: Group;
  config: GlassesConfig;
  /** Largeur charnière-à-charnière telle que construite (avant mise à l'échelle). */
  frontWidthMeters: number;
  setColor: (hexColor: string) => void;
  setLensTint: (tint: "clear" | "dark") => void;
  /** Applique l'échelle Standard/Large (basée sur la largeur tempe-à-tempe
   * du canonical face model, cf. canonical-landmarks.ts). */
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
 * Normalise un .glb dont l'unité d'origine est inconnue/arbitraire : recentre
 * sa bounding box sur (0,0,0) et le met à l'échelle pour que sa largeur (X)
 * corresponde à `targetWidthMeters`. Indispensable car beaucoup de modèles
 * téléchargés (Poly, Sketchfab...) ne sont pas en mètres réels. Le résultat
 * reste une ESTIMATION : l'orientation (quel axe est "l'avant") et le centre
 * exact du pivot doivent ensuite être affinés à la main via le panneau de
 * calage (touche D) puisqu'on ne peut pas les déduire du fichier seul.
 */
function normalizeGlbScale(rawScene: Group, targetWidthMeters: number, sizeAdjust: number): Group {
  const box = new Box3().setFromObject(rawScene);
  const size = box.getSize(new Vector3());
  const center = box.getCenter(new Vector3());
  const rawWidth = Math.max(size.x, 1e-6);
  // `sizeAdjust` est appliqué ICI, à l'intérieur du wrapper (donc PAS reflété
  // dans le frontWidthMeters renvoyé à l'appelant) : contrairement à
  // targetWidthMeters, il n'est donc pas annulé par le calcul Standard/Large
  // de applySize() plus bas, qui divise par frontWidthMeters.
  const normalizeScale = (targetWidthMeters / rawWidth) * sizeAdjust;

  console.info(
    `[glasses-loader] normalisation .glb : bbox brute=${size.x.toFixed(2)}x${size.y.toFixed(2)}x${size.z.toFixed(2)} (unité inconnue), ` +
      `échelle appliquée=×${normalizeScale.toExponential(3)}, centre recentré. ` +
      `Affiner offset/rotation/échelle via le panneau de calage (touche D).`
  );

  // La matrice locale compose T * R * S : la géométrie est D'ABORD mise à
  // l'échelle, PUIS translatée par `position` tel quel (non affecté par le
  // scale du même objet). Si on translate du centre en unités BRUTES (ex:
  // 109) après avoir réduit la géométrie à ~0.07 unité, on la propulse à
  // 109 unités de son origine = hors champ, invisible. Il faut donc aussi
  // mettre `position` à l'échelle.
  rawScene.position.set(
    -center.x * normalizeScale,
    -center.y * normalizeScale,
    -center.z * normalizeScale
  );
  rawScene.scale.setScalar(normalizeScale);

  const wrapper = new Group();
  wrapper.add(rawScene);
  return wrapper;
}

export async function loadGlasses(config: GlassesConfig): Promise<LoadedGlasses> {
  let group: Group | null = null;
  let procedural: ProceduralGlasses | null = null;
  let frontWidthMeters = config.glbFrontWidthMeters ?? FACE_WIDTH_METERS;

  if (config.modelUrl) {
    const rawScene = await tryLoadGlb(config.modelUrl);
    if (rawScene) {
      group = normalizeGlbScale(rawScene, frontWidthMeters, config.glbSizeAdjust ?? 1);
    }
  }

  if (!group) {
    procedural = buildProcedural(config.shape);
    group = procedural.group;
    frontWidthMeters = procedural.frontWidthMeters;
  }

  // Ajustement fin : le pivot (0,0,0) du group est au nasion pour les
  // montures procédurales déjà calées ; pour un .glb tout juste normalisé,
  // ceci sert au calage GROSSIER initial (à affiner avec les sliders debug).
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
  // fichier ("frame", "lense"), et on remplace le matériau mat/gris du
  // fichier par un vrai métal.
  let frameMaterial: MeshStandardMaterial | null = procedural?.frameMaterial ?? null;
  const lensMeshes: Mesh[] = [];
  group.traverse((obj) => {
    if (!(obj instanceof Mesh)) return;
    if (procedural) {
      if (obj.name === "lensLeft" || obj.name === "lensRight") lensMeshes.push(obj);
      return;
    }
    const materialName = (obj.material as Material).name;
    if (materialName === "frame") {
      frameMaterial ??= createMetalFrameMaterial();
      obj.material = frameMaterial;
    } else if (materialName === "lense") {
      lensMeshes.push(obj);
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

  return { group, config, frontWidthMeters, setColor, setLensTint, applySize };
}
