// Composite la frame vidéo courante + le rendu Three.js (canvas transparent)
// dans un canvas hors-écran, en respectant le miroir visuel appliqué au
// conteneur #stage, pour produire une photo PNG fidèle à ce que voit l'utilisateur.

export function captureComposite(
  video: HTMLVideoElement,
  glCanvas: HTMLCanvasElement,
  mirrored: boolean
): string {
  const width = video.videoWidth;
  const height = video.videoHeight;

  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d");
  if (!ctx) throw new Error("Impossible de créer le contexte 2D de capture.");

  if (mirrored) {
    ctx.translate(width, 0);
    ctx.scale(-1, 1);
  }

  ctx.drawImage(video, 0, 0, width, height);
  // Le canvas Three.js est transparent : il se superpose proprement à la vidéo.
  ctx.drawImage(glCanvas, 0, 0, width, height);

  return canvas.toDataURL("image/png");
}

export function downloadDataUrl(dataUrl: string, filename = "optitry-essayage.png"): void {
  const a = document.createElement("a");
  a.href = dataUrl;
  a.download = filename;
  a.click();
}

export async function shareDataUrl(dataUrl: string): Promise<boolean> {
  if (!navigator.share || !navigator.canShare) return false;
  try {
    const res = await fetch(dataUrl);
    const blob = await res.blob();
    const file = new File([blob], "optitry-essayage.png", { type: "image/png" });
    if (!navigator.canShare({ files: [file] })) return false;
    await navigator.share({ files: [file], title: "Mon essayage OptiTry" });
    return true;
  } catch (err) {
    console.warn("[capture] partage annulé ou impossible:", err);
    return false;
  }
}
