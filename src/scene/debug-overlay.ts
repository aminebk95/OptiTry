// Overlay 2D de diagnostic (mode debug, touche D) : canvas NON mirroré posé
// par-dessus #stage, sur lequel on dessine directement en pixels écran
// (ScreenSpace.normToScreen / worldToScreen). Permet de vérifier séparément :
//  1. la conversion de coordonnées (points rouges = landmarks bruts),
//  2. la chaîne 2D -> 3D -> 2D (croix = points de la monture reprojetés).
import type { Vector2 } from "three";

export interface DebugMarker {
  point: Vector2;
  color: string;
  label?: string;
  /** "dot" = landmark MediaPipe, "cross" = point 3D de la monture reprojeté. */
  shape: "dot" | "cross";
}

export interface DebugOverlay {
  draw: (markers: DebugMarker[]) => void;
  clear: () => void;
}

export function createDebugOverlay(canvas: HTMLCanvasElement): DebugOverlay {
  const ctx = canvas.getContext("2d");
  if (!ctx) throw new Error("Impossible de créer le contexte 2D de debug.");

  // Redimensionne le buffer si la fenêtre a changé ; le contexte est ensuite
  // en pixels CSS (même unité que ScreenSpace).
  function prepare(): void {
    const dpr = window.devicePixelRatio || 1;
    const w = Math.round(canvas.clientWidth * dpr);
    const h = Math.round(canvas.clientHeight * dpr);
    if (canvas.width !== w || canvas.height !== h) {
      canvas.width = w;
      canvas.height = h;
    }
    ctx!.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx!.clearRect(0, 0, canvas.clientWidth, canvas.clientHeight);
  }

  function draw(markers: DebugMarker[]): void {
    prepare();
    ctx!.font = "11px system-ui, sans-serif";
    for (const { point, color, label, shape } of markers) {
      ctx!.fillStyle = color;
      ctx!.strokeStyle = color;
      if (shape === "dot") {
        ctx!.beginPath();
        ctx!.arc(point.x, point.y, 3.5, 0, Math.PI * 2);
        ctx!.fill();
      } else {
        ctx!.lineWidth = 1.5;
        ctx!.beginPath();
        ctx!.moveTo(point.x - 7, point.y);
        ctx!.lineTo(point.x + 7, point.y);
        ctx!.moveTo(point.x, point.y - 7);
        ctx!.lineTo(point.x, point.y + 7);
        ctx!.stroke();
      }
      if (label) ctx!.fillText(label, point.x + 6, point.y - 6);
    }
  }

  return { draw, clear: prepare };
}
