// Orchestration complète du module try-on OptiTry (Phase 1) :
// caméra -> tracking facial MediaPipe -> lissage -> application au groupe
// Three.js (monture + occlusion) -> rendu -> UI (couleurs, teinte, taille,
// capture, partage) -> pont de communication avec Flutter (Phase 2).
import { Group, Matrix4, Quaternion, Vector2, Vector3 } from "three";
import { assetUrl } from "./asset-url";
import { runAnalysisMode } from "./face-shape/analysis-page.ts";
import { CameraError, startFrontCamera } from "./camera";
import { captureComposite, downloadDataUrl, shareDataUrl } from "./capture";
import { listCustomFrames, toGlassesConfig } from "./custom-frames";
import { detectFace, initFaceLandmarker } from "./face-tracking";
import { FACE_WIDTH_METERS } from "./scene/canonical-landmarks";
import { createDebugOverlay, type DebugMarker } from "./scene/debug-overlay";
import { createPivotAxesHelper } from "./scene/debug-helpers";
import { loadGlasses, type GlassesConfig, type LoadedGlasses, type ProceduralShape } from "./scene/glasses-loader";
import { createOcclusionHead } from "./scene/occlusion-head";
import { createTryonScene } from "./scene/scene";
import { ScreenSpace } from "./screen-space";
import { ScreenPoseSmoother } from "./smoothing";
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
const stageEl = document.getElementById("stage") as HTMLDivElement;
const debugCanvas = document.getElementById("debug-canvas") as HTMLCanvasElement;
const catalogPanel = document.getElementById("catalog-panel") as HTMLDivElement;
const statusBanner = document.getElementById("status-banner") as HTMLDivElement;
const colorSwatches = document.getElementById("color-swatches") as HTMLDivElement;
const lensToggleBtn = document.getElementById("lens-toggle-btn") as HTMLButtonElement;
const sizeSelect = document.getElementById("size-select") as HTMLSelectElement;
const captureBtn = document.getElementById("capture-btn") as HTMLButtonElement;
const shareBtn = document.getElementById("share-btn") as HTMLButtonElement;

// Landmarks MediaPipe utilisés pour le placement (indices du face mesh).
const LM_NOSE_BRIDGE = 168;
const LM_TEMPLE_LEFT = 127;
const LM_TEMPLE_RIGHT = 356;
/** Landmarks dessinés en mode debug (points rouges). */
const DEBUG_LANDMARK_INDICES = [168, 33, 263, 127, 356];

/** Profondeur fixe (mètres) à laquelle la monture est posée dans la scène.
 * Arbitraire : position ET échelle sont dérivées des pixels écran à cette
 * même profondeur, donc le rendu à l'écran n'en dépend pas (seule la force
 * de la perspective sur la monture en dépend un peu). */
const ANCHOR_DEPTH = 0.5;

/** Borne basse de la correction de lacet de la largeur mesurée (cf. loop) :
 * au-delà de ~60° de rotation, la mesure 2D devient trop peu fiable. */
const MIN_YAW_PROJECTION = 0.5;

function showStatus(message: string): void {
  statusBanner.textContent = message;
  statusBanner.classList.add("visible");
}

function hideStatus(): void {
  statusBanner.classList.remove("visible");
}

// Paramètres de la page. Fournis par l'application Android :
//   embedded=1            interface allégée (catalogue de démo et « Partager » masqués)
//   modelId=<id>          monture de la bibliothèque (catalog.json)
//   modelUrl=<url .glb>   monture numérisée (Supabase Storage)
//   shape=wayfarer|round|aviator  forme de repli si le .glb ne se charge pas
//   label=…, color=#RRGGBB
const pageParams = new URLSearchParams(location.search);
const EMBEDDED = pageParams.get("embedded") === "1";
if (EMBEDDED) document.body.classList.add("embedded");

const PROCEDURAL_SHAPES: ProceduralShape[] = ["wayfarer", "round", "aviator"];

function hostConfigFor(modelUrl: string, shape?: string | null, label?: string | null): GlassesConfig {
  return {
    id: modelUrl,
    label: label || "Monture",
    shape: PROCEDURAL_SHAPES.includes(shape as ProceduralShape) ? (shape as ProceduralShape) : "wayfarer",
    modelUrl,
    offset: { x: 0, y: 0, z: 0 },
    rotationDeg: { x: 0, y: 0, z: 0 },
    colors: [],
  };
}

/** Monture demandée par l'URL : modèle numérisé, sinon id de la bibliothèque. */
function hostFrameConfig(catalog: GlassesConfig[]): GlassesConfig | null {
  const modelUrl = pageParams.get("modelUrl");
  if (modelUrl) return hostConfigFor(modelUrl, pageParams.get("shape"), pageParams.get("label"));
  const modelId = pageParams.get("modelId");
  return (modelId && catalog.find((c) => c.id === modelId)) || null;
}

async function main(): Promise<void> {
  // ?mode=analyze : analyse de la forme du visage (pas d'essayage).
  if (pageParams.get("mode") === "analyze") {
    await runAnalysisMode(videoEl, (msg) => (msg ? showStatus(msg) : hideStatus()));
    return;
  }

  let catalog: GlassesConfig[] = [];
  try {
    const res = await fetch(assetUrl("demo/catalog.json"));
    catalog = await res.json();
    // Les .glb du catalogue sont notés "/glasses/..." : résolus par rapport à la page.
    for (const config of catalog) {
      if (config.modelUrl?.startsWith("/")) config.modelUrl = assetUrl(config.modelUrl);
    }
  } catch (err) {
    emitError("Impossible de charger le catalogue de démo.");
    showStatus("Erreur de chargement du catalogue");
    console.error(err);
    return;
  }

  // Montures créées via la page « Ajouter une monture » (IndexedDB local).
  // ?frame=<id> : celle à essayer en premier (bouton « Essayer maintenant »).
  try {
    const customConfigs = (await listCustomFrames()).map(toGlassesConfig);
    const wanted = new URLSearchParams(location.search).get("frame");
    const first = customConfigs.findIndex((c) => c.id === wanted);
    if (first >= 0) catalog.unshift(...customConfigs.splice(first, 1));
    catalog.push(...customConfigs);
  } catch (err) {
    console.warn("[custom-frames] lecture IndexedDB impossible", err);
  }

  // Monture imposée par l'application hôte (?modelId= ou ?modelUrl=) : essayée en premier.
  const hostConfig = hostFrameConfig(catalog);
  if (hostConfig) catalog = [hostConfig, ...catalog.filter((c) => c !== hostConfig)];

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

  // Le placement (position/échelle) ne dépend plus du FOV (ancrage écran, cf.
  // loop) ; ce calage ne sert qu'à garder une perspective réaliste sur la
  // monture quand on tourne la tête. Recalculé aussi au resize.
  const videoAspect = videoEl.videoWidth / videoEl.videoHeight;
  updateFovForCrop(videoAspect);
  window.addEventListener("resize", () => updateFovForCrop(videoAspect));

  const screenSpace = new ScreenSpace(videoEl, stageEl);
  const debugOverlay = createDebugOverlay(debugCanvas);

  // Placement "ancré écran" (cf. loop) : glassesRoot est posé à la position
  // MONDE du landmark 168 dé-projeté à ANCHOR_DEPTH, orienté par la rotation
  // seule de la matrice faciale MediaPipe, et mis à l'échelle de sorte que
  // 1 unité locale = largeur tempe-à-tempe mesurée à l'écran (en mètres monde).
  const glassesRoot = new Group();
  glassesRoot.visible = false;
  scene.add(glassesRoot);

  // contentGroup : ramène l'unité "largeur du visage" vers des mètres du
  // canonical face model (FACE_WIDTH_METERS = largeur mesurée). La géométrie
  // des montures et de l'occluder, pensée en mètres pour un visage canonique,
  // s'y place telle quelle et suit donc exactement la même transformation.
  const contentGroup = new Group();
  contentGroup.scale.setScalar(1 / FACE_WIDTH_METERS);
  glassesRoot.add(contentGroup);

  // anchorGroup : pivot de la monture (centre du pont) = point 168 + petit
  // décalage local (espace monture, après rotation), réglable en mode debug.
  const anchorGroup = new Group();
  contentGroup.add(anchorGroup);

  const occlusionHead = createOcclusionHead();
  anchorGroup.add(occlusionHead.mesh);
  const occlusionDebugMesh = occlusionHead.debugMesh;
  occlusionDebugMesh.visible = false;
  anchorGroup.add(occlusionDebugMesh);

  // calibrationWrapper : couche de calage manuel (sliders, mode debug),
  // appliquée PAR-DESSUS l'ancrage — pour ajuster un .glb externe
  // (offset/rotation/échelle fins) sans toucher au pivot. Exportée
  // en JSON via le panneau de calage (cf. ui/calibration-panel.ts), et
  // enregistrée dans localStorage pour être réappliquée sans recharger.
  const calibrationWrapper = new Group();
  anchorGroup.add(calibrationWrapper);
  const { panel: calibrationPanel, setModel: loadCalibrationFor } = setupCalibrationPanel(
    calibrationWrapper,
    occlusionHead,
    anchorGroup
  );

  // Outils de debug (touche D) : landmarks 2D sur l'overlay (cf. drawDebug)
  // + axes sur le pivot réel.
  const pivotAxes = createPivotAxesHelper();
  pivotAxes.visible = false;
  anchorGroup.add(pivotAxes);

  let debugEnabled = false;
  window.addEventListener("keydown", (e) => {
    if (e.key.toLowerCase() !== "d") return;
    debugEnabled = !debugEnabled;
    if (!debugEnabled) debugOverlay.clear();
    pivotAxes.visible = debugEnabled;
    occlusionDebugMesh.visible = debugEnabled;
    calibrationPanel.classList.toggle("visible", debugEnabled);
    console.log(`[debug] mode debug ${debugEnabled ? "activé" : "désactivé"}`);
  });

  const smoother = new ScreenPoseSmoother();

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
  // Couleur de l'article (montures procédurales recolorables).
  const initialColor = pageParams.get("color");
  // (cast : TypeScript ne voit pas l'affectation faite dans switchGlasses)
  if (hostConfig && initialColor) (currentGlasses as LoadedGlasses | null)?.setColor(initialColor);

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
        // Dans l'application, c'est elle qui enregistre et partage la photo
        // (un téléchargement <a download> ne fonctionne pas dans une WebView).
        if (!EMBEDDED) downloadDataUrl(dataUrl);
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
      const config = params.modelUrl
        ? hostConfigFor(params.modelUrl, params.shape, params.label)
        : catalog.find((c) => c.id === params.modelId);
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

  const rawMatrix = new Matrix4();
  const rotationMatrix = new Matrix4();
  const pos = new Vector3();
  const rawQuat = new Quaternion();
  const scale = new Vector3();
  const bridgeNorm = new Vector2();
  const bridgeScreen = new Vector2();

  function loop(): void {
    requestAnimationFrame(loop);

    const now = performance.now();
    const result = videoEl.readyState >= 2 ? detectFace(videoEl, now) : null;

    const matrixData = result?.facialTransformationMatrixes?.[0]?.data;
    const landmarks = result?.faceLandmarks?.[0];
    const faceVisible = Boolean(matrixData && landmarks);

    if (faceVisible !== lastFaceVisible) {
      lastFaceVisible = faceVisible;
      emitFaceDetected(faceVisible);
    }

    glassesRoot.visible = faceVisible;

    if (matrixData && landmarks) {
      // Rotation : UNIQUEMENT la partie rotation de la matrice faciale (sa
      // translation dépend du FOV supposé par MediaPipe, on l'ignore).
      rawMatrix.fromArray(matrixData as unknown as number[]);
      rawMatrix.decompose(pos, rawQuat, scale);
      smoother.smoothRotation(rawQuat, now, glassesRoot.quaternion);

      // Position : landmark 168 -> pixels écran -> monde à ANCHOR_DEPTH.
      const bridge = landmarks[LM_NOSE_BRIDGE];
      smoother.smoothPoint(bridge.x, bridge.y, now, bridgeNorm);
      screenSpace.normToScreen(bridgeNorm.x, bridgeNorm.y, bridgeScreen);
      screenSpace.screenToWorld(bridgeScreen.x, bridgeScreen.y, ANCHOR_DEPTH, camera, glassesRoot.position);

      // Échelle : distance écran 127 <-> 356, lissée en pixels VIDÉO SOURCE
      // (= pixels écran / coverScale) pour rester stable au redimensionnement.
      // Divisée par la longueur à l'écran de l'axe X de la tête (≈ cos du
      // lacet), sinon la monture rétrécirait quand on tourne la tête. De
      // face ce facteur vaut ≈1 : la largeur est exactement la mesure 2D.
      const left = landmarks[LM_TEMPLE_LEFT];
      const right = landmarks[LM_TEMPLE_RIGHT];
      const templePx = Math.hypot(
        (right.x - left.x) * videoEl.videoWidth,
        (right.y - left.y) * videoEl.videoHeight
      );
      const e = rotationMatrix.makeRotationFromQuaternion(rawQuat).elements;
      const yawProjection = Math.max(Math.hypot(e[0], e[1]), MIN_YAW_PROJECTION);
      const faceWidthVideoPx = smoother.smoothScale(templePx / yawProjection, now);
      glassesRoot.scale.setScalar(
        faceWidthVideoPx * screenSpace.coverScale() * screenSpace.worldPerPixel(ANCHOR_DEPTH, camera)
      );
    } else {
      smoother.reset();
    }

    renderer.render(scene, camera);

    if (debugEnabled) drawDebug(landmarks);
  }

  // Points rouges : landmarks bruts convertis par normToScreen (s'ils ne sont
  // pas sur le visage -> bug de conversion de coordonnées).
  // Croix verte : pivot de la monture 3D reprojeté (doit tomber sur 168).
  // Croix cyan : charnières reprojetées (de face, sur 127/356 × facteur taille).
  function drawDebug(landmarks: { x: number; y: number }[] | undefined): void {
    const markers: DebugMarker[] = [];
    if (landmarks) {
      for (const index of DEBUG_LANDMARK_INDICES) {
        const lm = landmarks[index];
        markers.push({
          point: screenSpace.normToScreen(lm.x, lm.y),
          color: "#ff2a2a",
          label: String(index),
          shape: "dot",
        });
      }
    }
    if (glassesRoot.visible) {
      const pivot = anchorGroup.getWorldPosition(new Vector3());
      markers.push({ point: screenSpace.worldToScreen(pivot, camera), color: "#2aff6a", shape: "cross" });
      if (currentGlasses) {
        const half = currentGlasses.hingeHalfWidthLocal;
        for (const x of [-half, half]) {
          const hinge = currentGlasses.group.localToWorld(new Vector3(x, 0, 0));
          markers.push({ point: screenSpace.worldToScreen(hinge, camera), color: "#2ad4ff", shape: "cross" });
        }
      }
    }
    debugOverlay.draw(markers);
  }

  loop();
}

main().catch((err) => {
  console.error(err);
  showStatus("Erreur fatale au démarrage, voir la console.");
  emitError("Erreur fatale: " + String(err));
});
