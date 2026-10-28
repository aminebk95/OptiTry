// Contrôle de l'angle de prise de vue après détourage : une photo catalogue
// de trois quarts donne une monture asymétrique (un verre plus étroit, une
// branche visible d'un seul côté). Un modèle généré depuis une telle photo
// serait déformé : on bloque la génération (contournable).
import type { CutoutResult } from "./cutout";

/** Écart gauche/droite toléré (largeur des verres, surface de la silhouette). */
export const MAX_ASYMMETRY_PCT = 10;

export interface ViewCheck {
  /** Écart de largeur entre les deux verres, en % (null si < 2 verres). */
  lensDiffPct: number | null;
  /** Écart de surface opaque entre moitié gauche et moitié droite, en %. */
  areaDiffPct: number;
  /** Nombre de verres détectés (2 attendus pour juger l'angle). */
  lensCount: number;
  frontal: boolean;
}

export function checkFrontalView(cutout: CutoutResult): ViewCheck {
  const { data, width } = cutout.image;
  const { frameBox: b, lenses } = cutout;
  const cx = b.x + b.w / 2;
  let left = 0;
  let right = 0;
  for (let y = b.y; y < b.y + b.h; y++) {
    for (let x = b.x; x < b.x + b.w; x++) {
      if (data[(y * width + x) * 4 + 3] < 128) continue;
      if (x < cx) left++;
      else right++;
    }
  }
  const areaDiffPct = pctDiff(left, right);
  const lensDiffPct = lenses.length === 2 ? pctDiff(lenses[0].box.w, lenses[1].box.w) : null;
  const frontal =
    areaDiffPct <= MAX_ASYMMETRY_PCT && (lensDiffPct === null || lensDiffPct <= MAX_ASYMMETRY_PCT) && lenses.length === 2;
  return { lensDiffPct, areaDiffPct, lensCount: lenses.length, frontal };
}

function pctDiff(a: number, b: number): number {
  const max = Math.max(a, b);
  return max ? Math.round((Math.abs(a - b) / max) * 1000) / 10 : 0;
}
