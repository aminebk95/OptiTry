// Mesures du visage à partir des landmarks MediaPipe Face Landmarker (468 points).
// Logique PURE (aucune dépendance au DOM ni à Three.js) : testée unitairement
// (measures.test.ts) et remplaçable plus tard par un petit classifieur entraîné.
//
// Les landmarks MediaPipe sont normalisés (x, y ∈ [0, 1]) : on repasse en
// pixels (× largeur / hauteur de la vidéo) pour que les distances horizontales
// et verticales soient comparables, puis on exprime tout RELATIVEMENT à la
// largeur aux pommettes (indépendant de la distance à la caméra).

export interface Point2 {
  x: number;
  y: number;
}

/** Indices du maillage MediaPipe utilisés (cf. carte officielle des landmarks). */
export const LM = {
  /** Haut du front (sommet du maillage, sous la naissance des cheveux). */
  FOREHEAD_TOP: 10,
  /** Pointe du menton. */
  CHIN: 152,
  /** Pommettes : bords du visage au niveau des pommettes. */
  CHEEK_LEFT: 234,
  CHEEK_RIGHT: 454,
  /** Front : bords du front au-dessus des sourcils. */
  FOREHEAD_LEFT: 54,
  FOREHEAD_RIGHT: 284,
  /** Mâchoire : angles de la mâchoire (gonions). */
  JAW_LEFT: 172,
  JAW_RIGHT: 397,
  /** Points de la mâchoire sous les oreilles (pour l'angle de la mâchoire). */
  JAW_UPPER_LEFT: 132,
  JAW_UPPER_RIGHT: 361,
  /** Bout du nez (contrôle de symétrie gauche / droite). */
  NOSE_TIP: 1,
} as const;

/**
 * Mesures d'un visage, relatives à la largeur aux pommettes (= 1).
 * Mêmes clés que face_profiles.measures (jsonb) côté base.
 */
export interface FaceMeasures {
  /** Longueur front -> menton / largeur aux pommettes. */
  faceLength: number;
  foreheadWidth: number;
  /** Toujours 1 (référence). */
  cheekboneWidth: number;
  jawWidth: number;
  /** Angle de la mâchoire au gonion, en degrés (moyenne gauche / droite) :
   * petit (~120°) = mâchoire carrée, grand (~150°) = mâchoire arrondie / pointue. */
  jawAngleDeg: number;
}

export function distance(a: Point2, b: Point2): number {
  return Math.hypot(a.x - b.x, a.y - b.y);
}

/** Angle ABC (sommet B), en degrés. */
export function angleDeg(a: Point2, b: Point2, c: Point2): number {
  const v1 = { x: a.x - b.x, y: a.y - b.y };
  const v2 = { x: c.x - b.x, y: c.y - b.y };
  const cos = (v1.x * v2.x + v1.y * v2.y) / (Math.hypot(v1.x, v1.y) * Math.hypot(v2.x, v2.y));
  return (Math.acos(Math.min(1, Math.max(-1, cos))) * 180) / Math.PI;
}

/** Landmarks normalisés -> pixels de la vidéo. */
export function toPixels(landmarks: Point2[], width: number, height: number): Point2[] {
  return landmarks.map((p) => ({ x: p.x * width, y: p.y * height }));
}

/** Mesures relatives d'un visage (landmarks en PIXELS). null si points manquants. */
export function computeMeasures(px: Point2[]): FaceMeasures | null {
  if (px.length < 468) return null;
  const cheek = distance(px[LM.CHEEK_LEFT], px[LM.CHEEK_RIGHT]);
  if (cheek <= 0) return null;
  const jawAngle =
    (angleDeg(px[LM.JAW_UPPER_LEFT], px[LM.JAW_LEFT], px[LM.CHIN]) +
      angleDeg(px[LM.JAW_UPPER_RIGHT], px[LM.JAW_RIGHT], px[LM.CHIN])) /
    2;
  return {
    faceLength: distance(px[LM.FOREHEAD_TOP], px[LM.CHIN]) / cheek,
    foreheadWidth: distance(px[LM.FOREHEAD_LEFT], px[LM.FOREHEAD_RIGHT]) / cheek,
    cheekboneWidth: 1,
    jawWidth: distance(px[LM.JAW_LEFT], px[LM.JAW_RIGHT]) / cheek,
    jawAngleDeg: jawAngle,
  };
}

/**
 * Asymétrie gauche / droite autour du nez (0 = parfaitement de face).
 * Un visage tourné rapproche le nez d'un bord : les largeurs mesurées en 2D
 * seraient alors faussées.
 */
export function yawAsymmetry(px: Point2[]): number {
  const left = distance(px[LM.NOSE_TIP], px[LM.CHEEK_LEFT]);
  const right = distance(px[LM.NOSE_TIP], px[LM.CHEEK_RIGHT]);
  return Math.abs(left - right) / (left + right);
}

/** Inclinaison de la tête (roulis), en degrés : ligne des pommettes vs horizontale. */
export function rollDeg(px: Point2[]): number {
  const a = px[LM.CHEEK_LEFT];
  const b = px[LM.CHEEK_RIGHT];
  return Math.abs((Math.atan2(b.y - a.y, b.x - a.x) * 180) / Math.PI);
}

/** Largeur aux pommettes rapportée à la largeur de l'image (taille du visage à l'écran). */
export function faceWidthRatio(px: Point2[], imageWidth: number): number {
  return distance(px[LM.CHEEK_LEFT], px[LM.CHEEK_RIGHT]) / imageWidth;
}

/** Moyenne de plusieurs mesures (lissage du bruit image par image). */
export function averageMeasures(list: FaceMeasures[]): FaceMeasures {
  const n = list.length;
  const avg = (k: keyof FaceMeasures) => list.reduce((s, m) => s + m[k], 0) / n;
  return {
    faceLength: avg("faceLength"),
    foreheadWidth: avg("foreheadWidth"),
    cheekboneWidth: 1,
    jawWidth: avg("jawWidth"),
    jawAngleDeg: avg("jawAngleDeg"),
  };
}
