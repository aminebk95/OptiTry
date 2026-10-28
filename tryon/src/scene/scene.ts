// Scène Three.js superposée à la vidéo de la webcam. Le canvas est transparent
// (alpha: true, pas de clear color). La caméra imite le modèle de caméra
// interne de MediaPipe pour une perspective réaliste ; le placement de la
// monture, lui, est ancré en pixels écran et n'en dépend pas (cf. main.ts).
import {
  AmbientLight,
  DirectionalLight,
  PerspectiveCamera,
  PMREMGenerator,
  Scene,
  WebGLRenderer,
} from "three";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";

export interface TryonScene {
  scene: Scene;
  camera: PerspectiveCamera;
  renderer: WebGLRenderer;
  resize: () => void;
  /** Recalcule le FOV vertical effectif de la caméra à partir du FOV natif
   * de MediaPipe et du recadrage `object-fit: cover` (vidéo source vs
   * conteneur affiché), cf. commentaire détaillé ci-dessous. */
  updateFovForCrop: (videoAspect: number) => void;
}

// Valeur EXACTE utilisée en interne par MediaPipe pour calculer la matrice de
// transformation faciale (confirmé dans le code source officiel :
// face_geometry_from_landmarks_graph.cc -> ConfigureFaceGeometryEnvGeneratorCalculator
// -> perspective_camera.set_vertical_fov_degrees(63.0)). Si notre caméra
// Three.js n'utilise pas ce même FOV (vertical, sur l'image SOURCE non
// recadrée), la perspective 3D diverge de plus en plus de la vidéo au fur et
// à mesure qu'on s'éloigne du centre de l'image ou qu'on tourne la tête.
export const MEDIAPIPE_NATIVE_VERTICAL_FOV_DEG = 63;

export function createTryonScene(canvas: HTMLCanvasElement): TryonScene {
  const scene = new Scene();

  const camera = new PerspectiveCamera(
    MEDIAPIPE_NATIVE_VERTICAL_FOV_DEG,
    canvas.clientWidth / canvas.clientHeight,
    0.01,
    100
  );
  camera.position.set(0, 0, 0);

  const renderer = new WebGLRenderer({
    canvas,
    alpha: true, // transparent pour laisser voir la vidéo en dessous
    antialias: true,
  });
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
  renderer.setClearColor(0x000000, 0); // totalement transparent

  // Environnement de reflets (studio neutre) : indispensable aux montures
  // métal (metalness≈1, qui ne font que refléter) et au reflet des verres.
  // Pas de fond : scene.background reste vide, la vidéo reste visible.
  const pmrem = new PMREMGenerator(renderer);
  scene.environment = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;
  pmrem.dispose();

  scene.add(new AmbientLight(0xffffff, 1.2));
  const dirLight = new DirectionalLight(0xffffff, 0.8);
  dirLight.position.set(0, 1, 2);
  scene.add(dirLight);

  function resize(): void {
    const { clientWidth, clientHeight } = canvas;
    camera.aspect = clientWidth / clientHeight;
    camera.updateProjectionMatrix();
    renderer.setSize(clientWidth, clientHeight, false);
  }

  // La vidéo est affichée en `object-fit: cover` dans le conteneur : si
  // l'aspect du conteneur diffère de l'aspect natif de la webcam (ex: webcam
  // 1280x720 affichée dans une fenêtre qui n'est pas 16:9), l'image est
  // ROGNÉE en haut/bas OU à gauche/droite pour remplir le conteneur. Le FOV
  // "effectif" réellement montré à l'écran n'est donc PAS le FOV natif
  // (63° vertical) tel quel : il faut le recalculer à partir du recadrage,
  // sinon la caméra Three.js "voit" un champ différent de ce que montre la
  // vidéo, et l'alignement 3D dérive de plus en plus loin du centre.
  function updateFovForCrop(videoAspect: number): void {
    const containerAspect = canvas.clientWidth / canvas.clientHeight;
    const nativeVerticalRad = (MEDIAPIPE_NATIVE_VERTICAL_FOV_DEG * Math.PI) / 180;
    const nativeHorizontalRad = 2 * Math.atan(Math.tan(nativeVerticalRad / 2) * videoAspect);

    let effectiveVerticalRad: number;
    if (containerAspect >= videoAspect) {
      // Conteneur relativement plus large que la vidéo -> cover rogne haut/bas,
      // le FOV horizontal natif est conservé, le vertical se réduit d'autant.
      effectiveVerticalRad = 2 * Math.atan(Math.tan(nativeHorizontalRad / 2) / containerAspect);
    } else {
      // Conteneur relativement plus étroit -> cover rogne les côtés, le FOV
      // vertical natif (63°) est conservé tel quel.
      effectiveVerticalRad = nativeVerticalRad;
    }

    camera.fov = (effectiveVerticalRad * 180) / Math.PI;
    camera.updateProjectionMatrix();
  }

  resize();
  window.addEventListener("resize", resize);

  return { scene, camera, renderer, resize, updateFovForCrop };
}
