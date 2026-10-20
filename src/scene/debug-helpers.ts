// Outil de debug visuel 3D (touche D dans main.ts) : repère d'axes sur le
// pivot de la monture. Les landmarks, eux, sont dessinés en 2D par-dessus la
// vidéo (cf. debug-overlay.ts), pour vérifier la conversion de coordonnées
// indépendamment du rendu 3D.
import { AxesHelper, LineBasicMaterial } from "three";

/** Repère d'axes (rouge=X, vert=Y, bleu=Z) à poser sur le pivot de la
 * monture (anchorGroup), en mètres du canonical face model (3cm visibles). */
export function createPivotAxesHelper(): AxesHelper {
  const axes = new AxesHelper(0.03);
  (axes.material as LineBasicMaterial).depthTest = false;
  axes.renderOrder = 999;
  return axes;
}
