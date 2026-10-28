// Wrapper autour de MediaPipe FaceLandmarker (tâche pré-entraînée, aucun
// entraînement nécessaire). Charge le modèle et le runtime WASM EN LOCAL
// (public/models/) pour un fonctionnement garanti hors ligne.
import {
  FaceLandmarker,
  FilesetResolver,
  type FaceLandmarkerResult,
} from "@mediapipe/tasks-vision";
import { assetUrl } from "./asset-url";

let landmarker: FaceLandmarker | null = null;

export async function initFaceLandmarker(): Promise<FaceLandmarker> {
  if (landmarker) return landmarker;

  const filesetResolver = await FilesetResolver.forVisionTasks(
    assetUrl("models/wasm") // servi localement, pas de CDN
  );

  const options = {
    runningMode: "VIDEO" as const,
    numFaces: 1,
    outputFaceBlendshapes: false,
    outputFacialTransformationMatrixes: true,
  };

  try {
    landmarker = await FaceLandmarker.createFromOptions(filesetResolver, {
      baseOptions: { modelAssetPath: assetUrl("models/face_landmarker.task"), delegate: "GPU" },
      ...options,
    });
  } catch (err) {
    // Le délégué GPU échoue sur certains GPU/navigateurs : on retombe sur le CPU.
    console.warn("[face-tracking] délégué GPU indisponible, repli sur CPU.", err);
    landmarker = await FaceLandmarker.createFromOptions(filesetResolver, {
      baseOptions: { modelAssetPath: assetUrl("models/face_landmarker.task"), delegate: "CPU" },
      ...options,
    });
  }

  return landmarker;
}

export function detectFace(
  video: HTMLVideoElement,
  timestampMs: number
): FaceLandmarkerResult | null {
  if (!landmarker) return null;
  return landmarker.detectForVideo(video, timestampMs);
}

/** Indices du canonical face model MediaPipe (468 points) utilisés pour la
 * détection de forme du visage (Phase 7 : ovale/ronde/carrée/cœur/longue). */
export const LANDMARK_LEFT_TEMPLE = 234;
export const LANDMARK_RIGHT_TEMPLE = 454;

/** Distance euclidienne normalisée entre les deux tempes (landmarks image,
 * pas le canonical face model). Réservé à la Phase 7 (ratios de forme du
 * visage) — la mise à l'échelle de la monture utilise désormais la largeur
 * fixe du canonical face model, cf. scene/canonical-landmarks.ts. */
export function getFaceWidth(result: FaceLandmarkerResult): number | null {
  const lm = result.faceLandmarks?.[0];
  if (!lm) return null;
  const left = lm[LANDMARK_LEFT_TEMPLE];
  const right = lm[LANDMARK_RIGHT_TEMPLE];
  if (!left || !right) return null;
  const dx = left.x - right.x;
  const dy = left.y - right.y;
  const dz = (left.z ?? 0) - (right.z ?? 0);
  return Math.sqrt(dx * dx + dy * dy + dz * dz);
}

export function disposeFaceLandmarker(): void {
  landmarker?.close();
  landmarker = null;
}
