// Outils de debug visuel (touche D dans main.ts) : points colorés sur les
// landmarks clés du canonical face model, et repère d'axes sur le pivot de
// la monture. Permet de vérifier à l'œil que l'ancrage/l'échelle sont
// corrects, sans avoir à lire des logs de console.
import { AxesHelper, Group, LineBasicMaterial, Mesh, MeshBasicMaterial, SphereGeometry } from "three";
import { DEBUG_LANDMARKS } from "./canonical-landmarks";

/** Petites sphères colorées, une par landmark de DEBUG_LANDMARKS, à ajouter
 * directement sous glassesRoot (coordonnées canoniques BRUTES, sans
 * conversion d'unité ni décalage d'ancrage). */
export function createLandmarkMarkers(): Group {
  const group = new Group();
  const geometry = new SphereGeometry(0.15, 8, 8); // ~1.5mm de rayon (unité canonique ≈ cm)
  for (const lm of DEBUG_LANDMARKS) {
    const material = new MeshBasicMaterial({ color: lm.color, depthTest: false });
    const marker = new Mesh(geometry, material);
    marker.position.copy(lm.position);
    marker.name = `landmark_${lm.index}`;
    marker.renderOrder = 999;
    group.add(marker);
  }
  return group;
}

/** Repère d'axes (rouge=X, vert=Y, bleu=Z) à poser sur le pivot de la
 * monture (anchorGroup), en unité canonique brute (taille 3 = 3cm visibles). */
export function createPivotAxesHelper(): AxesHelper {
  const axes = new AxesHelper(3);
  (axes.material as LineBasicMaterial).depthTest = false;
  axes.renderOrder = 999;
  return axes;
}
