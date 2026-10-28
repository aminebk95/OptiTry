// Mode « analyse de la forme du visage » de index.html (?mode=analyze) :
// caméra + MediaPipe (déjà utilisés par l'essayage), mais au lieu d'afficher
// une monture, on mesure le visage sur REQUIRED_FRAMES images stables, puis
// on envoie le résultat à l'application hôte (événement onFaceShape).
import { CameraError, startFrontCamera } from "../camera";
import { detectFace, initFaceLandmarker } from "../face-tracking";
import { emitError, emitFaceShape, emitReady } from "../bridge";
import { FaceShapeAnalyzer, HINT_TEXT, type AnalyzerStatus } from "./analyzer.ts";
import type { FaceMeasures } from "./measures.ts";

declare global {
  interface Window {
    /** Appelée par l'hôte (« Recommencer ») : relance une analyse. */
    restartAnalysis?: () => void;
  }
}

/** Interface de l'analyse, créée par-dessus la vidéo. */
function createOverlay(): {
  setStatus: (status: AnalyzerStatus) => void;
} {
  const root = document.createElement("div");
  root.id = "analysis-overlay";
  root.innerHTML = `
    <div class="analysis-guide"></div>
    <div class="analysis-panel">
      <p class="analysis-hint"></p>
      <p class="analysis-tip">Regardez la caméra, dégagez le front (cheveux, lunettes), éclairage de face.</p>
      <div class="analysis-progress"><div class="analysis-progress-bar"></div></div>
      <p class="analysis-measures"></p>
    </div>`;
  document.getElementById("app")!.appendChild(root);
  const hint = root.querySelector<HTMLParagraphElement>(".analysis-hint")!;
  const bar = root.querySelector<HTMLDivElement>(".analysis-progress-bar")!;
  const measures = root.querySelector<HTMLParagraphElement>(".analysis-measures")!;
  const guide = root.querySelector<HTMLDivElement>(".analysis-guide")!;

  return {
    setStatus(status) {
      hint.textContent = HINT_TEXT[status.hint];
      bar.style.width = `${Math.round(status.progress * 100)}%`;
      guide.classList.toggle("ok", status.hint === "hold" || status.hint === "done");
      measures.textContent = status.current ? formatMeasures(status.current) : "";
    },
  };
}

/** Mesures affichées pendant l'analyse (contrôle et calibration des seuils). */
function formatMeasures(m: FaceMeasures): string {
  const f = (v: number) => v.toFixed(2).replace(".", ",");
  return `longueur ${f(m.faceLength)} · front ${f(m.foreheadWidth)} · mâchoire ${f(m.jawWidth)} · angle ${Math.round(m.jawAngleDeg)}°`;
}

export async function runAnalysisMode(video: HTMLVideoElement, showStatus: (msg: string | null) => void): Promise<void> {
  document.body.classList.add("analyze");
  try {
    showStatus("Démarrage de la caméra...");
    await startFrontCamera(video);
    showStatus("Chargement du modèle de détection faciale...");
    await initFaceLandmarker();
    showStatus(null);
  } catch (err) {
    const msg = err instanceof CameraError ? err.message : "Impossible de démarrer l'analyse.";
    showStatus(msg);
    emitError(msg + (err instanceof CameraError ? "" : " " + String(err)));
    return;
  }

  const overlay = createOverlay();
  const analyzer = new FaceShapeAnalyzer();
  let running = true;

  window.restartAnalysis = () => {
    analyzer.reset();
    if (!running) {
      running = true;
      requestAnimationFrame(loop);
    }
  };

  emitReady();

  function loop(): void {
    if (!running) return;
    const result = video.readyState >= 2 ? detectFace(video, performance.now()) : null;
    const landmarks = result?.faceLandmarks?.[0] ?? null;
    const status = analyzer.push(landmarks, video.videoWidth, video.videoHeight);
    overlay.setStatus(status);
    if (status.result) {
      running = false;
      emitFaceShape(status.result);
      return;
    }
    requestAnimationFrame(loop);
  }
  requestAnimationFrame(loop);
}
