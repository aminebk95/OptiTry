// Mise à l'échelle photo -> millimètres à partir des mesures imprimées sur
// la branche (ex. « 52□18 140 » = verre 52 mm, pont 18 mm, branche 140 mm).
import type { LensRegion } from "./cutout";

/** Largeur approximative de chaque bord extérieur (tenon + cercle au-delà du
 * verre), ajoutée de part et d'autre : la largeur totale de la face avant
 * n'est pas imprimée sur la monture. */
export const RIM_EDGE_MM = 5;

/** Profondeur de sertissage du verre dans le cercle, de chaque côté : la
 * partie VISIBLE du verre est plus étroite que la largeur imprimée. */
export const LENS_GROOVE_MM = 1;

export interface FrameMeasures {
  lensWidthMm: number;
  bridgeWidthMm: number;
  templeLengthMm: number;
}

/** Lit un marquage de branche : « 52□18 140 », « 52-18-140 », « 52 18 145 »… */
export function parseFrameMarking(text: string): FrameMeasures | null {
  const nums = text.match(/\d+(?:[.,]\d+)?/g)?.map((s) => parseFloat(s.replace(",", ".")));
  if (!nums || nums.length < 3) return null;
  const [lensWidthMm, bridgeWidthMm, templeLengthMm] = nums;
  return { lensWidthMm, bridgeWidthMm, templeLengthMm };
}

export function totalFrontWidthMm(m: FrameMeasures): number {
  return 2 * m.lensWidthMm + m.bridgeWidthMm + 2 * RIM_EDGE_MM;
}

export function computeScale(frameWidthPx: number, m: FrameMeasures): { realWidthMm: number; mmPerPx: number } {
  const realWidthMm = totalFrontWidthMm(m);
  return { realWidthMm, mmPerPx: realWidthMm / frameWidthPx };
}

export interface LensCheck {
  /** Largeur visible mesurée sur la photo. */
  measuredMm: number;
  /** Largeur visible attendue = largeur imprimée − 2 × sertissage. */
  expectedMm: number;
  /** Écart relatif, en % (positif = verre mesuré plus large qu'attendu). */
  deviationPct: number;
}

/** Contrôle de cohérence : largeur visible des verres détectés vs largeur
 * imprimée (moins le sertissage).
 * Un écart de plus de ~8 % signale un détourage ou des mesures douteux. */
export function measureLenses(lenses: LensRegion[], mmPerPx: number, printedMm: number): LensCheck[] {
  const expectedMm = printedMm - 2 * LENS_GROOVE_MM;
  return lenses.map((l) => {
    const measuredMm = l.box.w * mmPerPx;
    return {
      measuredMm: Math.round(measuredMm * 10) / 10,
      expectedMm,
      deviationPct: Math.round(((measuredMm - expectedMm) / expectedMm) * 1000) / 10,
    };
  });
}
