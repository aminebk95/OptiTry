// Gestion de la caméra frontale : flux vidéo plein écran, effet miroir,
// et remontée d'erreurs explicites (permission refusée, aucune caméra...).

export class CameraError extends Error {
  constructor(message: string, public readonly cause?: unknown) {
    super(message);
    this.name = "CameraError";
  }
}

export async function startFrontCamera(videoEl: HTMLVideoElement): Promise<void> {
  if (!navigator.mediaDevices?.getUserMedia) {
    throw new CameraError("getUserMedia non supporté par ce navigateur.");
  }

  let stream: MediaStream;
  try {
    stream = await navigator.mediaDevices.getUserMedia({
      video: {
        facingMode: "user",
        width: { ideal: 1280 },
        height: { ideal: 720 },
      },
      audio: false,
    });
  } catch (err) {
    const e = err as DOMException;
    if (e.name === "NotAllowedError") {
      throw new CameraError("Accès à la caméra refusé par l'utilisateur.", err);
    }
    if (e.name === "NotFoundError") {
      throw new CameraError("Aucune caméra trouvée sur cet appareil.", err);
    }
    throw new CameraError(`Erreur caméra: ${e.message ?? err}`, err);
  }

  videoEl.srcObject = stream;
  // Le miroir horizontal est appliqué au conteneur #stage (vidéo + canvas 3D
  // ensemble) dans index.html/main.ts, pas ici, pour que l'alignement entre
  // la vidéo et la monture reste parfait quel que soit le sens du miroir.

  await new Promise<void>((resolve, reject) => {
    videoEl.onloadedmetadata = () => resolve();
    videoEl.onerror = () => reject(new CameraError("Impossible de démarrer le flux vidéo."));
  });

  await videoEl.play();
}

export function stopCamera(videoEl: HTMLVideoElement): void {
  const stream = videoEl.srcObject as MediaStream | null;
  stream?.getTracks().forEach((track) => track.stop());
  videoEl.srcObject = null;
}
