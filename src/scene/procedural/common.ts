// Briques communes aux montures procédurales (fallback utilisé quand aucun
// .glb n'est disponible pour une monture). Chaque shape expose une Group
// avec des noms de meshes stables ("lensLeft", "lensRight", "frame",
// "templeLeft", "templeRight") pour permettre le changement de couleur/teinte,
// et un "frontWidthMeters" (largeur charnière à charnière telle que construite)
// utilisé pour calculer l'échelle Standard/Large (cf. glasses-loader.ts).
import {
  CylinderGeometry,
  Group,
  Mesh,
  MeshStandardMaterial,
  Shape,
  TorusGeometry,
  Vector2,
} from "three";
import { PUPIL_HALF_DISTANCE_METERS } from "../canonical-landmarks";

export interface ProceduralGlasses {
  group: Group;
  frameMaterial: MeshStandardMaterial;
  lensMaterial: MeshStandardMaterial;
  frontWidthMeters: number;
}

/** Offset horizontal (X) des centres de lentilles : aligné sur la demi-distance
 * pupillaire réelle du canonical face model, pour que chaque verre tombe
 * exactement sur le centre de l'œil correspondant une fois la monture posée
 * sur le pivot (nasion). */
export const LENS_CENTER_X = PUPIL_HALF_DISTANCE_METERS;

export function createFrameMaterial(color = 0x1a1a1a): MeshStandardMaterial {
  return new MeshStandardMaterial({ color, roughness: 0.35, metalness: 0.4 });
}

export function createLensMaterial(tint: "clear" | "dark" = "dark"): MeshStandardMaterial {
  return new MeshStandardMaterial({
    color: tint === "dark" ? 0x111111 : 0xbfe3ff,
    transparent: true,
    opacity: tint === "dark" ? 0.75 : 0.25,
    roughness: 0.05,
    metalness: 0.1,
  });
}

/**
 * Construit un polygone aux coins arrondis (rayon `radius`) à partir d'une
 * liste de sommets. Utilisé pour éviter les angles vifs façon "boîte" sur
 * les montures procédurales (ex: coins du wayfarer).
 */
export function roundedPolygonShape(points: [number, number][], radius: number): Shape {
  const shape = new Shape();
  const n = points.length;
  const pts = points.map(([x, y]) => new Vector2(x, y));

  for (let i = 0; i < n; i++) {
    const prev = pts[(i - 1 + n) % n];
    const curr = pts[i];
    const next = pts[(i + 1) % n];

    const inDir = curr.clone().sub(prev).normalize();
    const outDir = next.clone().sub(curr).normalize();
    const r = Math.min(radius, curr.distanceTo(prev) / 2, curr.distanceTo(next) / 2);

    const startPoint = curr.clone().sub(inDir.multiplyScalar(r));
    const endPoint = curr.clone().add(outDir.multiplyScalar(r));

    if (i === 0) shape.moveTo(startPoint.x, startPoint.y);
    else shape.lineTo(startPoint.x, startPoint.y);
    shape.quadraticCurveTo(curr.x, curr.y, endPoint.x, endPoint.y);
  }
  shape.closePath();
  return shape;
}

/**
 * Branche (temple) réaliste : part de la charnière (coin supérieur externe de
 * la face avant) et va vers l'ARRIÈRE (-Z local, vers l'oreille), avec une
 * légère courbe vers le bas sur le dernier tiers (comme une vraie branche qui
 * épouse l'oreille). Retourne un Group positionnable à la charnière.
 */
export function createTemple(material: MeshStandardMaterial, length = 0.14): Group {
  const hinge = new Group();
  const straightLength = length * 0.7;
  const curvedLength = length * 0.3;
  const radius = 0.0022;

  // Segment droit, depuis la charnière vers l'arrière.
  const straightGeom = new CylinderGeometry(radius, radius, straightLength, 8);
  const straight = new Mesh(straightGeom, material);
  straight.rotation.x = Math.PI / 2; // axe du cylindre (Y) -> aligné sur Z local
  straight.position.z = -straightLength / 2;
  hinge.add(straight);

  // Segment courbé vers le bas, au bout (approximation : un second cylindre
  // incliné, raccordé à la fin du segment droit).
  const curveAngle = Math.PI / 7; // ~25°, légère inclinaison vers le bas
  const curvedGeom = new CylinderGeometry(radius * 0.9, radius * 0.7, curvedLength, 8);
  const curved = new Mesh(curvedGeom, material);
  curved.rotation.x = Math.PI / 2 + curveAngle;
  const curveStartZ = -straightLength;
  curved.position.set(
    0,
    -Math.sin(curveAngle) * (curvedLength / 2),
    curveStartZ - Math.cos(curveAngle) * (curvedLength / 2)
  );
  hinge.add(curved);

  return hinge;
}

/**
 * Pont central reliant les deux verres, par-dessus l'arête du nez : un arc
 * peu profond (sagitta de quelques mm) dans le plan HORIZONTAL (X/Z), pas un
 * "C" vertical. `width` = écart entre les points d'attache gauche/droite.
 */
export function createBridge(material: MeshStandardMaterial, width: number): Mesh {
  const halfArc = (25 * Math.PI) / 180; // arc peu profond (~50° au total)
  const radius = width / 2 / Math.sin(halfArc);

  const geometry = new TorusGeometry(radius, 0.0022, 8, 24, halfArc * 2);
  // 1) centre l'arc (qui démarre par défaut à l'angle 0) autour du "haut" du
  //    cercle, pour qu'il soit symétrique par rapport à l'axe que l'on va
  //    faire correspondre à l'avant (+Z) après bascule.
  geometry.rotateZ(Math.PI / 2 - halfArc);
  // 2) bascule l'anneau du plan XY vers le plan XZ : l'arc devient horizontal
  //    (il s'étend en X, bombe légèrement vers +Z) au lieu de rester vertical.
  geometry.rotateX(Math.PI / 2);
  // 3) ramène les DEUX EXTRÉMITÉS de l'arc à z≈0 (plan des verres) ; seul le
  //    centre reste légèrement en avant (sagitta), pour un bombé réaliste.
  geometry.translate(0, 0, -radius * Math.cos(halfArc));

  return new Mesh(geometry, material);
}
