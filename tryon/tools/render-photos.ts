// Rendu « photo produit » d'une monture : même chargeur, mêmes matériaux et
// mêmes modèles que l'essayage (src/scene/glasses-loader.ts), donc l'image du
// catalogue correspond exactement à ce que le client essaie.
//
// Mise en scène identique pour toutes les montures (cohérence du catalogue) :
// fond clair uni, éclairage studio (RoomEnvironment pour les reflets métal),
// ombre douce au sol, monture cadrée à 78 % de la largeur.
//
// API exposée à scripts/render-demo-photos.mjs :
//   window.renderFrame({ modelId, color, view: "trois-quarts" | "face" }) -> data URL WebP
import {
  ACESFilmicToneMapping,
  Box3,
  CanvasTexture,
  Color,
  Mesh,
  MeshBasicMaterial,
  PerspectiveCamera,
  PlaneGeometry,
  PMREMGenerator,
  Scene,
  SRGBColorSpace,
  Vector3,
  WebGLRenderer,
} from "three";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";
import { loadGlasses, type GlassesConfig, type LoadedGlasses } from "../src/scene/glasses-loader";

/** 16:10, comme le carrousel de la fiche article ; 2× la largeur d'un téléphone. */
const WIDTH = 1200;
const HEIGHT = 750;
const BACKGROUND = "#eef1f5"; // proche de surfaceContainer du thème de l'application
/** Part de la largeur de l'image occupée par la monture. */
const FILL = 0.78;

const VIEWS = {
  // Légère vue de trois quarts, un peu plongeante : montre les branches.
  "trois-quarts": { yawDeg: -28, pitchDeg: 10 },
  // Strictement de face : les branches restent cachées derrière la face avant.
  face: { yawDeg: 0, pitchDeg: 0 },
} as const;
type View = keyof typeof VIEWS;

const renderer = new WebGLRenderer({ antialias: true, preserveDrawingBuffer: true });
renderer.setPixelRatio(1);
renderer.setSize(WIDTH, HEIGHT);
renderer.outputColorSpace = SRGBColorSpace;
renderer.toneMapping = ACESFilmicToneMapping;
renderer.toneMappingExposure = 1.05;
document.body.appendChild(renderer.domElement);

const scene = new Scene();
scene.background = new Color(BACKGROUND);
scene.environment = new PMREMGenerator(renderer).fromScene(new RoomEnvironment(), 0.04).texture;

const camera = new PerspectiveCamera(22, WIDTH / HEIGHT, 0.01, 10);

/** Ombre de contact : dégradé radial sous la monture (plus doux qu'une shadow map). */
function createContactShadow(): Mesh {
  const canvas = document.createElement("canvas");
  canvas.width = canvas.height = 256;
  const ctx = canvas.getContext("2d")!;
  const gradient = ctx.createRadialGradient(128, 128, 0, 128, 128, 128);
  gradient.addColorStop(0, "rgba(20, 30, 45, 0.30)");
  gradient.addColorStop(0.6, "rgba(20, 30, 45, 0.08)");
  gradient.addColorStop(1, "rgba(20, 30, 45, 0)");
  ctx.fillStyle = gradient;
  ctx.fillRect(0, 0, 256, 256);
  const shadow = new Mesh(
    new PlaneGeometry(1, 1),
    new MeshBasicMaterial({ map: new CanvasTexture(canvas), transparent: true, depthWrite: false })
  );
  shadow.rotation.x = -Math.PI / 2;
  return shadow;
}
const shadow = createContactShadow();
scene.add(shadow);

let catalog: GlassesConfig[] | null = null;
const cache = new Map<string, LoadedGlasses>();
let current: LoadedGlasses | null = null;

async function getGlasses(modelId: string): Promise<LoadedGlasses> {
  catalog ??= (await (await fetch("/demo/catalog.json")).json()) as GlassesConfig[];
  const config = catalog.find((c) => c.id === modelId);
  if (!config) throw new Error(`Modèle inconnu : ${modelId}`);
  let glasses = cache.get(modelId);
  if (!glasses) {
    glasses = await loadGlasses(config);
    glasses.setLensTint("clear");
    cache.set(modelId, glasses);
  }
  return glasses;
}

async function renderFrame({ modelId, color, view }: { modelId: string; color: string; view: View }): Promise<string> {
  const glasses = await getGlasses(modelId);
  if (current && current !== glasses) scene.remove(current.group);
  current = glasses;
  scene.add(glasses.group);
  glasses.setColor(color);

  // Orientation de la vue, puis cadrage sur la boîte englobante réelle.
  const { yawDeg, pitchDeg } = VIEWS[view];
  glasses.group.rotation.set(0, (yawDeg * Math.PI) / 180, 0);
  glasses.group.updateMatrixWorld(true);
  const box = new Box3().setFromObject(glasses.group);
  const size = box.getSize(new Vector3());
  const center = box.getCenter(new Vector3());

  const halfFovY = (camera.fov * Math.PI) / 360;
  const halfFovX = Math.atan(Math.tan(halfFovY) * camera.aspect);
  const distance = size.x / 2 / FILL / Math.tan(halfFovX) + size.z / 2;
  const pitch = (pitchDeg * Math.PI) / 180;
  camera.position.set(center.x, center.y + Math.sin(pitch) * distance, center.z + Math.cos(pitch) * distance);
  camera.lookAt(center);

  shadow.position.set(center.x, box.min.y - size.y * 0.15, center.z);
  shadow.scale.set(size.x * 1.25, size.z * 1.6 + size.x * 0.25, 1);

  renderer.render(scene, camera);
  return renderer.domElement.toDataURL("image/webp", 0.9);
}

declare global {
  interface Window {
    renderFrame: typeof renderFrame;
    renderReady: boolean;
  }
}
window.renderFrame = renderFrame;
window.renderReady = true;

// Ouverture manuelle : ?model=…&color=…&view=…
const params = new URLSearchParams(location.search);
const manualModel = params.get("model");
if (manualModel) {
  void renderFrame({
    modelId: manualModel,
    color: params.get("color") ?? "#1a1a1a",
    view: (params.get("view") as View | null) ?? "trois-quarts",
  });
}
