// Maillage de tête invisible : écrit dans le depth buffer (depthWrite=true)
// mais pas dans le color buffer (colorWrite=false). Rendu AVANT la monture
// (renderOrder plus petit), il masque les branches derrière les joues/oreilles
// quand la tête tourne, sans jamais apparaître lui-même à l'écran.
// Approximation du "canonical face model" MediaPipe par un ellipsoïde dont
// la section horizontale est une SUPER-ellipse (|x|^n + |z|^n = 1) : avec
// n > 2, les côtés (tempes, joues) avancent vers l'avant comme sur un vrai
// visage, sans avancer le centre (nez) ni élargir la tête.
//
// Position/échelle exprimées en mètres, RELATIVES au pivot de la monture
// (nasion + décalage avant, cf. canonical-landmarks.ts) puisque ce mesh est
// ajouté comme enfant du même Group ancré sur ce point (voir main.ts).
// Réglable en mode debug (touche D) via le panneau de calage.
import { Mesh, MeshBasicMaterial, SphereGeometry } from "three";

export const OCCLUSION_RENDER_ORDER = 0;
export const GLASSES_RENDER_ORDER = 1;
/** Verres rendus APRÈS l'occluder et la monture : le test de profondeur
 * s'applique donc à ce qui est vu à travers eux (branche masquée par la tête). */
export const LENS_RENDER_ORDER = 2;

export interface OcclusionParams {
  /** Largeur totale (X), tempe à tempe. Doit rester < écartement des
   * branches, sinon la branche côté caméra est masquée de profil. */
  width: number;
  /** Profondeur totale (Z), avant -> arrière du crâne. */
  depth: number;
  /** Z de la face avant (centre, au niveau du nez), relatif au pivot. Doit
   * rester derrière le plan des verres (z≈0), sinon il masque les verres. */
  frontZ: number;
  /** Exposant de la super-ellipse horizontale : 2 = ellipsoïde, plus grand =
   * côtés (tempes/joues) plus avancés. */
  sideExponent: number;
}

// Tête complète (le canonical face model de MediaPipe n'a ni arrière de
// crâne ni oreilles : sans cet occluder, les branches "flottent" dans le
// vide côté éloigné dès qu'on tourne la tête). Dimensions ~ tête humaine
// moyenne : largeur 15cm, profondeur 19cm, hauteur 17cm.
export const DEFAULT_OCCLUSION_PARAMS: OcclusionParams = {
  width: 0.15,
  depth: 0.19,
  frontZ: -0.005,
  sideExponent: 3,
};

const HEIGHT = 0.17;
// Centre vertical : vers le bas (joues/menton) par rapport au pivot.
const CENTER_Y = -0.025;

function buildGeometry(params: OcclusionParams): SphereGeometry {
  const geometry = new SphereGeometry(1, 48, 32);
  const position = geometry.getAttribute("position");
  const n = params.sideExponent;
  for (let i = 0; i < position.count; i++) {
    let x = position.getX(i);
    const y = position.getY(i);
    let z = position.getZ(i);
    // Ramène le point du cercle horizontal (rayon r) sur la super-ellipse de
    // même "rayon", dans la même direction. |x| et |z| : symétrique par
    // construction (gauche/droite et avant/arrière).
    const r = Math.hypot(x, z);
    if (r > 1e-6) {
      const k = r / Math.pow(Math.pow(Math.abs(x), n) + Math.pow(Math.abs(z), n), 1 / n);
      x *= k;
      z *= k;
    }
    position.setXYZ(i, (x * params.width) / 2, (y * HEIGHT) / 2, (z * params.depth) / 2);
  }
  position.needsUpdate = true;
  geometry.computeVertexNormals();
  geometry.computeBoundingBox();
  geometry.computeBoundingSphere();
  return geometry;
}

export interface OcclusionHead {
  /** Occluder invisible (depth only). */
  mesh: Mesh;
  /** Même géométrie en fil de fer visible, pour le mode debug (touche D). */
  debugMesh: Mesh;
  getParams: () => OcclusionParams;
  setParams: (params: OcclusionParams) => void;
}

export function createOcclusionHead(initial: OcclusionParams = DEFAULT_OCCLUSION_PARAMS): OcclusionHead {
  const mesh = new Mesh(
    undefined,
    new MeshBasicMaterial({
      colorWrite: false, // invisible à l'écran...
      depthWrite: true, // ...mais occulte bien les objets derrière lui
    })
  );
  mesh.renderOrder = OCCLUSION_RENDER_ORDER;

  const debugMesh = new Mesh(
    undefined,
    new MeshBasicMaterial({
      color: 0xff00ff,
      wireframe: true,
      transparent: true,
      opacity: 0.35,
      depthWrite: false,
    })
  );
  debugMesh.renderOrder = LENS_RENDER_ORDER + 1;

  let current = { ...initial };

  const setParams = (params: OcclusionParams) => {
    current = { ...params };
    const old = mesh.geometry;
    const geometry = buildGeometry(current);
    mesh.geometry = geometry;
    debugMesh.geometry = geometry;
    old?.dispose();
    for (const m of [mesh, debugMesh]) {
      m.position.set(0, CENTER_Y, current.frontZ - current.depth / 2);
    }
  };
  setParams(current);

  return { mesh, debugMesh, getParams: () => ({ ...current }), setParams };
}
