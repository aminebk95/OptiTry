// Analyseur image par image : ne retient que les images où le visage est de
// face, assez grand et immobile, jusqu'à en avoir REQUIRED_FRAMES, puis
// calcule le résultat. Indique à chaque image la consigne à afficher.
// Logique pure, testée dans analyzer.test.ts.
import { classifyFrames, type FaceShapeResult } from "./classifier.ts";
import {
  averageMeasures,
  computeMeasures,
  faceWidthRatio,
  LM,
  rollDeg,
  toPixels,
  yawAsymmetry,
  type FaceMeasures,
  type Point2,
} from "./measures.ts";

/** Nombre d'images stables nécessaires (≈ 1 à 2 s de vidéo). */
export const REQUIRED_FRAMES = 30;

export const QUALITY = {
  /** Asymétrie gauche / droite max (0,08 ≈ tête tournée de ~10°). */
  maxYawAsymmetry: 0.08,
  /** Inclinaison max de la tête, en degrés. */
  maxRollDeg: 8,
  /** Le visage doit occuper au moins 30 % de la largeur de l'image… */
  minFaceWidthRatio: 0.3,
  /** …et au plus 85 % (sinon le menton ou le front sortent du cadre). */
  maxFaceWidthRatio: 0.85,
  /** Déplacement max du nez entre deux images (fraction de la largeur du visage). */
  maxMovement: 0.03,
} as const;

/** Consigne courante (affichée à l'utilisateur). */
export type AnalysisHint = "no-face" | "turn" | "tilt" | "closer" | "farther" | "hold" | "done";

export const HINT_TEXT: Record<AnalysisHint, string> = {
  "no-face": "Placez votre visage dans le cadre",
  turn: "Regardez droit vers la caméra",
  tilt: "Gardez la tête droite",
  closer: "Rapprochez-vous un peu",
  farther: "Reculez légèrement",
  hold: "Ne bougez plus…",
  done: "Analyse terminée",
};

export interface AnalyzerStatus {
  hint: AnalysisHint;
  /** 0 à 1 : avancement de la collecte. */
  progress: number;
  /** Mesures de l'image courante (affichage de contrôle / calibration). */
  current: FaceMeasures | null;
  result: FaceShapeResult | null;
}

export class FaceShapeAnalyzer {
  private frames: FaceMeasures[] = [];
  private lastNose: Point2 | null = null;
  private result: FaceShapeResult | null = null;

  reset(): void {
    this.frames = [];
    this.lastNose = null;
    this.result = null;
  }

  /** Traite une image ; [landmarks] normalisés (null si aucun visage). */
  push(landmarks: Point2[] | null, width: number, height: number): AnalyzerStatus {
    if (this.result) return this.status("done", null);
    if (!landmarks || landmarks.length < 468) {
      this.lastNose = null;
      return this.status("no-face", null);
    }
    const px = toPixels(landmarks, width, height);
    const measures = computeMeasures(px);
    if (!measures) return this.status("no-face", null);

    const widthRatio = faceWidthRatio(px, width);
    if (widthRatio < QUALITY.minFaceWidthRatio) return this.status("closer", measures);
    if (widthRatio > QUALITY.maxFaceWidthRatio) return this.status("farther", measures);
    if (yawAsymmetry(px) > QUALITY.maxYawAsymmetry) return this.status("turn", measures);
    if (rollDeg(px) > QUALITY.maxRollDeg) return this.status("tilt", measures);

    // Immobilité : le nez ne doit presque pas bouger d'une image à l'autre.
    const nose = px[LM.NOSE_TIP];
    const faceWidth = widthRatio * width;
    const moved = this.lastNose
      ? Math.hypot(nose.x - this.lastNose.x, nose.y - this.lastNose.y) / faceWidth
      : 0;
    this.lastNose = nose;
    if (moved > QUALITY.maxMovement) return this.status("hold", measures);

    this.frames.push(measures);
    if (this.frames.length >= REQUIRED_FRAMES) {
      this.result = classifyFrames(this.frames, averageMeasures(this.frames));
      return this.status("done", measures);
    }
    return this.status("hold", measures);
  }

  private status(hint: AnalysisHint, current: FaceMeasures | null): AnalyzerStatus {
    return {
      hint,
      progress: Math.min(1, this.frames.length / REQUIRED_FRAMES),
      current,
      result: this.result,
    };
  }
}
