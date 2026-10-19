// Orchestration complète du module try-on OptiTry (Phase 1) :
// caméra -> tracking facial MediaPipe -> lissage -> application au groupe
// Three.js (monture + occlusion) -> rendu -> UI (couleurs, teinte, taille,
// capture, partage) -> pont de communication avec Flutter (Phase 2).
import { Group, Matrix4, Quaternion, Vector3 } from "three";
import { CameraError, startFrontCamera } from "./camera";
import { captureComposite, downloadDataUrl, shareDataUrl } from "./capture";
import { detectFace, initFaceLandmarker } from "./face-tracking";
import { CANONICAL_UNIT_TO_METERS, FRAME_PIVOT_RAW } from "./scene/canonical-landmarks";
import { createLandmarkMarkers, createPivotAxesHelper } from "./scene/debug-helpers";
import { loadGlasses, type GlassesConfig, type LoadedGlasses } from "./scene/glasses-loader";
import { createOcclusionHead } from "./scene/occlusion-head";
import { createTryonScene } from "./scene/scene";
import { PoseSmoother } from "./smoothing";
import {
  emitCapture,
  emitError,
  emitFaceDetected,
  emitReady,
  registerBridge,
  type GlassesSize,
  type LensTint,
} from "./bridge";
import { setupCalibrationPanel } from "./ui/calibration-panel";
import { renderColorSwatches, setupControls } from "./ui/controls";

const videoEl = document.getElementById("video") as HTMLVideoElement;
const glCanvas = document.getElementById("gl-canvas") as HTMLCanvasElement;
const catalogPanel = document.getElementById("catalog-panel") as HTMLDivElement;
const statusBanner = document.getElementById("status-banner") as HTMLDivElement;
const colorSwatches = document.getElementById("color-swatches") as HTMLDivElement;
const lensToggleBtn = document.getElementById("lens-toggle-btn") as HTMLButtonElement;
const sizeSelect = document.getElementById("size-select") as HTMLSelectElement;
const captureBtn = document.getElementById("capture-btn") as HTMLButtonElement;
const shareBtn = document.getElementById("share-btn") as HTMLButtonElement;

function showStatus(message: string): void {
  statusBanner.textContent = message;
  statusBanner.classList.add("visible");
}

function hideStatus(): void {
  statusBanner.classList.remove("visible");
}

async function main(): Promise<void> {
  let catalog: GlassesConfig[] = [];
  try {
    const res = await fetch("/demo/catalog.json");
    catalog = await res.json();
  } catch (err) {
    emitError("Impossible de charger le catalogue de démo.");
    showStatus("Erreur de chargement du catalogue");
    console.error(err);
    return;
  }

  try {
    showStatus("Démarrage de la caméra...");
    await startFrontCamera(videoEl);
    hideStatus();
  } catch (err) {
    const msg = err instanceof CameraError ? err.message : "Erreur caméra inconnue.";
    showStatus(msg);
    emitError(msg);
    return;
  }

  showStatus("Chargement du modèle de détection faciale...");
  try {
    await initFaceLandmarker();
  } catch (err) {
    showStatus("Impossible de charger le modèle MediaPipe (vérifier public/models).");
    emitError("Échec initFaceLandmarker: " + String(err));
    return;
  }
  hideStatus();

  const { scene, camera, renderer, updateFovForCrop } = createTryonScene(glCanvas);

  // Calibre le FOV de la caméra Three.js sur le FOV réellement montré à
  // l'écran (vidéo source rognée par `object-fit: cover`), cf. scene.ts.
  // Recalculé aussi au resize (rotation d'écran, redimensionnement fenêtre).
  const videoAspect = videoEl.videoWidth / videoEl.videoHeight;
  updateFovForCrop(videoAspect);
  window.addEventListener("resize", () => updateFovForCrop(videoAspect));

  // glassesRoot reçoit DIRECTEMENT la matrice de transformation faciale brute
  // de MediaPipe (espace du canonical face model, ≈ centimètres).
  const glassesRoot = new Group();
  glassesRoot.matrixAutoUpdate = false;
  glassesRoot.visible = false;
  scene.add(glassesRoot);

  // anchorGroup : positionné au pivot de la monture (nasion + 1cm vers
  // l'avant), en coordonnées canoniques BRUTES (même unité que la matrice,
  // pas de conversion ici). C'est LE point d'ancrage anatomique, calculé une
  // fois pour toutes depuis le vrai canonical_face_model.obj de MediaPipe
  // (cf. canonical-landmarks.ts), plutôt qu'un offset deviné à la main.
  const anchorGroup = new Group();
  anchorGroup.position.copy(FRAME_PIVOT_RAW);
  glassesRoot.add(anchorGroup);

  // contentGroup : convertit notre géométrie (pensée en mètres) vers l'unité
  // canonique (≈ cm) — voir commentaire détaillé dans canonical-landmarks.ts.
  const contentGroup = new Group();
  contentGroup.scale.setScalar(1 / CANONICAL_UNIT_TO_METERS); // ×100
  anchorGroup.add(contentGroup);

  const occlusionHead = createOcclusionHead();
  contentGroup.add(occlusionHead.mesh);
  const occlusionDebugMesh = occlusionHead.debugMesh;
  occlusionDebugMesh.visible = false;
  contentGroup.add(occlusionDebugMesh);

  // calibrationWrapper : couche de calage manuel (sliders, mode debug),
  // appliquée PAR-DESSUS l'ancrage canonique — pour ajuster un .glb externe
  // (offset/rotation/échelle fins) sans toucher au pivot anatomique. Exportée
  // en JSON via le panneau de calage (cf. ui/calibration-panel.ts), et
  // enregistrée dans localStorage pour être réappliquée sans recharger.
  const calibrationWrapper = new Group();
  contentGroup.add(calibrationWrapper);
  const { panel: calibrationPanel, setModel: loadCalibrationFor } = setupCalibrationPanel(
    calibrationWrapper,
    occlusionHead
  );

  // Outils de debug (touche D) : landmarks bruts sous glassesRoot (espace
  // caméra direct, sans anchor/contentGroup) + axes sur le pivot réel.
  const landmarkMarkers = createLandmarkMarkers();
  landmarkMarkers.visible = false;
  glassesRoot.add(landmarkMarkers);
  const pivotAxes = createPivotAxesHelper();
  pivotAxes.visible = false;
  anchorGroup.add(pivotAxes);

  let debugEnabled = false;
  window.addEventListener("keydown", (e) => {
    if (e.key.toLowerCase() !== "d") return;
    debugEnabled = !debugEnabled;
    landmarkMarkers.visible = debugEnabled;
    pivotAxes.visible = debugEnabled;
    occlusionDebugMesh.visible = debugEnabled;
    calibrationPanel.classList.toggle("visible", debugEnabled);
    console.log(`[debug] mode debug ${debugEnabled ? "activé" : "désactivé"}`);
  });

  const smoother = new PoseSmoother();

  let currentGlasses: LoadedGlasses | null = null;
  let currentSize: GlassesSize = "standard";
  let currentLensTint: LensTint = "dark";
  let lastFaceVisible = false;

  async function switchGlasses(config: GlassesConfig): Promise<void> {
    if (currentGlasses) {
      calibrationWrapper.remove(currentGlasses.group);
    }
    currentGlasses = await loadGlasses(config);
    currentGlasses.setLensTint(currentLensTint);
    currentGlasses.applySize(currentSize);
    calibrationWrapper.add(currentGlasses.group);
    loadCalibrationFor(config.id);
    renderColorSwatches(colorSwatches, config.colors);
    if (config.colors[0]) currentGlasses.setColor(config.colors[0]);
  }

  function renderCatalogPanel(): void {
    catalogPanel.innerHTML = "";
    catalog.forEach((config, i) => {
      const btn = document.createElement("button");
      btn.textContent = config.label;
      if (i === 0) btn.classList.add("active");
      btn.addEventListener("click", () => {
        catalogPanel.querySelectorAll("button").forEach((b) => b.classList.remove("active"));
        btn.classList.add("active");
        void switchGlasses(config);
      });
      catalogPanel.appendChild(btn);
    });
  }

  renderCatalogPanel();
  await switchGlasses(catalog[0]);

  let lastCapture: string | null = null;

  setupControls(
    {
      colorSwatches,
      lensToggleBtn,
      sizeSelect,
      captureBtn,
      shareBtn,
    },
    {
      onColorSelect: (hex) => currentGlasses?.setColor(hex),
      onLensToggle: (tint) => {
        currentLensTint = tint;
        currentGlasses?.setLensTint(tint);
      },
      onSizeChange: (size) => {
        currentSize = size;
        currentGlasses?.applySize(size);
      },
      onCapture: () => {
        const mirrored = true; // #stage est mirroré via CSS
        const dataUrl = captureComposite(videoEl, glCanvas, mirrored);
        lastCapture = dataUrl;
        emitCapture(dataUrl.split(",")[1] ?? dataUrl);
        downloadDataUrl(dataUrl);
      },
      onShare: async () => {
        if (!lastCapture) return;
        const ok = await shareDataUrl(lastCapture);
        if (!ok) downloadDataUrl(lastCapture);
      },
    }
  );

  // API appelée depuis Flutter (ou la console, en test navigateur).
  registerBridge({
    loadFrame: async (params) => {
      const config = catalog.find((c) => c.id === params.modelId);
      if (!config) {
        emitError(`Modèle inconnu: ${params.modelId}`);
        return;
      }
      await switchGlasses(config);
      if (params.color) currentGlasses?.setColor(params.color);
      if (params.lensTint) {
        currentLensTint = params.lensTint;
        currentGlasses?.setLensTint(params.lensTint);
      }
      if (params.size) {
        currentSize = params.size;
        currentGlasses?.applySize(params.size);
      }
    },
    setColor: (hex) => currentGlasses?.setColor(hex),
    setLens: (tint) => {
      currentLensTint = tint;
      currentGlasses?.setLensTint(tint);
    },
    setSize: (size) => {
      currentSize = size;
      currentGlasses?.applySize(size);
    },
  });

  emitReady();

  const smoothedMatrix = new Matrix4();
  const rawMatrix = new Matrix4();
  const pos = new Vector3();
  const quat = new Quaternion();
  const scale = new Vector3();

  function loop(): void {
    requestAnimationFrame(loop);

    const now = performance.now();
    const result = videoEl.readyState >= 2 ? detectFace(videoEl, now) : null;

    const matrixData = result?.facialTransformationMatrixes?.[0]?.data;
    const faceVisible = Boolean(matrixData);

    if (faceVisible !== lastFaceVisible) {
      lastFaceVisible = faceVisible;
      emitFaceDetected(faceVisible);
    }

    glassesRoot.visible = faceVisible;

    if (matrixData) {
      rawMatrix.fromArray(matrixData as unknown as number[]);
      rawMatrix.decompose(pos, quat, scale);

      const smoothedPos = smoother.smoothPosition(pos, now);
      const smoothedQuat = smoother.smoothRotation(quat);
      smoothedMatrix.compose(smoothedPos, smoothedQuat, scale);
      glassesRoot.matrix.copy(smoothedMatrix);
    } else {
      smoother.reset();
    }

    renderer.render(scene, camera);
  }

  loop();
}

main().catch((err) => {
  console.error(err);
  showStatus("Erreur fatale au démarrage, voir la console.");
  emitError("Erreur fatale: " + String(err));
});
