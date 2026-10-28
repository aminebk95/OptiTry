// Classification de la forme du visage par RÈGLES sur des rapports de mesures.
// Méthode heuristique (présentée comme telle dans le rapport) : les seuils
// ci-dessous traduisent les définitions usuelles des opticiens ; ils sont
// regroupés ici pour être ajustés après essais sur de vrais visages (les
// mesures sont affichées pendant l'analyse) ou remplacés par un classifieur
// entraîné (même entrée FaceMeasures, même sortie FaceShape).
import type { FaceMeasures } from "./measures.ts";

/** Mêmes valeurs que l'enum Postgres face_shape. « rectangulaire » = visage long. */
export type FaceShape = "ovale" | "ronde" | "carree" | "rectangulaire" | "coeur" | "diamant";

/**
 * Seuils (rapports à la largeur aux pommettes = 1).
 * Repères : un visage « moyen » (ovale) mesure environ 1,15 de long pour 1 de
 * large aux pommettes, avec un front et une mâchoire un peu plus étroits.
 */
export const THRESHOLDS = {
  /** Visage long : longueur ≥ 1,25 × largeur. */
  longMinLength: 1.25,
  /** Visage court (rond ou carré) : longueur < 1,08 × largeur. */
  shortMaxLength: 1.08,
  /** Diamant : front ET mâchoire nettement plus étroits que les pommettes. */
  diamondMaxForehead: 0.78,
  diamondMaxJaw: 0.8,
  /** Cœur : front plus large que la mâchoire d'au moins 0,08… */
  heartMinForeheadOverJaw: 0.08,
  /** …et menton fin (angle de mâchoire ouvert). */
  heartMinJawAngle: 138,
  /** Mâchoire « carrée » : large (≥ 0,85) et anguleuse (angle < 132°). */
  squareMinJaw: 0.85,
  squareMaxJawAngle: 132,
} as const;

/** Règles appliquées dans l'ordre : la première qui correspond l'emporte. */
export function classify(m: FaceMeasures): FaceShape {
  const t = THRESHOLDS;
  if (m.faceLength >= t.longMinLength) return "rectangulaire";
  if (m.foreheadWidth < t.diamondMaxForehead && m.jawWidth < t.diamondMaxJaw) return "diamant";
  if (m.foreheadWidth - m.jawWidth >= t.heartMinForeheadOverJaw && m.jawAngleDeg >= t.heartMinJawAngle) {
    return "coeur";
  }
  const squareJaw = m.jawWidth >= t.squareMinJaw && m.jawAngleDeg < t.squareMaxJawAngle;
  if (m.faceLength < t.shortMaxLength) return squareJaw ? "carree" : "ronde";
  if (squareJaw) return "carree";
  return "ovale";
}

export interface FaceShapeResult {
  shape: FaceShape;
  /** 0 à 1 : part des images analysées qui donnent la même forme. */
  confidence: number;
  /** Mesures moyennes (+ nombre d'images), enregistrées dans face_profiles. */
  measures: FaceMeasures & { frames: number };
}

/**
 * Résultat final sur plusieurs images : classification de la MOYENNE des
 * mesures (robuste au bruit), confiance = accord des images individuelles
 * avec cette forme (une forme « à la limite » entre deux classes donne une
 * confiance faible, ce qui est honnête).
 */
export function classifyFrames(frames: FaceMeasures[], average: FaceMeasures): FaceShapeResult {
  const shape = classify(average);
  const agree = frames.filter((m) => classify(m) === shape).length;
  return {
    shape,
    confidence: frames.length ? Math.round((agree / frames.length) * 100) / 100 : 0,
    measures: { ...roundMeasures(average), frames: frames.length },
  };
}

function roundMeasures(m: FaceMeasures): FaceMeasures {
  const r = (v: number) => Math.round(v * 1000) / 1000;
  return {
    faceLength: r(m.faceLength),
    foreheadWidth: r(m.foreheadWidth),
    cheekboneWidth: 1,
    jawWidth: r(m.jawWidth),
    jawAngleDeg: Math.round(m.jawAngleDeg * 10) / 10,
  };
}
