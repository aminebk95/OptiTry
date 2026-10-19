// Monture procédurale "wayfarer" : verres trapézoïdaux PLUS LARGES EN HAUT
// qu'en bas (silhouette wayfarer classique), coins arrondis, ratio
// largeur/hauteur ≈1.4, rétrécissement du bas limité à ~12%. Le pivot du
// Group (0,0,0) correspond au point d'ancrage de la monture (nasion, cf.
// canonical-landmarks.ts) : toutes les positions ci-dessous sont relatives à
// ce point.
import { ExtrudeGeometry, Group, Mesh } from "three";
import { EYE_OFFSET_Y_METERS } from "../canonical-landmarks";
import {
  LENS_CENTER_X,
  createBridge,
  createFrameMaterial,
  createLensMaterial,
  createTemple,
  roundedPolygonShape,
  type ProceduralGlasses,
} from "./common";

/**
 * Trapèze PLUS LARGE EN HAUT que bas (silhouette wayfarer), coins arrondis.
 * `bottomNarrowingRatio` = fraction de la largeur retirée en bas (0.12 = 12%).
 */
function wayfarerLensOutline(
  width: number,
  height: number,
  bottomNarrowingRatio: number,
  cornerRadius: number
) {
  const hw = width / 2;
  const hh = height / 2;
  const slant = width * bottomNarrowingRatio * 0.5;
  const points: [number, number][] = [
    [-hw, hh],
    [hw, hh],
    [hw - slant, -hh],
    [-hw + slant, -hh],
  ];
  return roundedPolygonShape(points, cornerRadius);
}

export function createWayfarerGlasses(): ProceduralGlasses {
  const group = new Group();
  const frameMaterial = createFrameMaterial();
  const lensMaterial = createLensMaterial("dark");

  // Ratio largeur/hauteur ≈ 1.4, rétrécissement du bas ≈ 12% (specs produit).
  const lensWidth = 0.046;
  const lensHeight = lensWidth / 1.4; // ≈ 0.0329
  const bottomNarrowing = 0.12;
  const cornerRadius = 0.004;
  const rimThickness = 0.0035; // épaisseur du cadre (différence outer/inner)
  const depth = 0.0045; // profondeur (avant/arrière) ~4.5mm, cadre acétate

  const outerShape = wayfarerLensOutline(lensWidth, lensHeight, bottomNarrowing, cornerRadius);
  const innerShape = wayfarerLensOutline(
    lensWidth - rimThickness * 2,
    lensHeight - rimThickness * 2,
    bottomNarrowing,
    Math.max(cornerRadius - rimThickness, 0.001)
  );
  outerShape.holes.push(innerShape);

  // Biseau généreux (proche de 40% de la profondeur) pour arrondir les
  // tranches et éviter l'effet "boîte" (parois verticales trop nettes).
  const extrudeSettings = {
    depth,
    bevelEnabled: true,
    bevelThickness: depth * 0.4,
    bevelSize: depth * 0.4,
    bevelSegments: 3,
  };

  const rimGeometry = new ExtrudeGeometry(outerShape, extrudeSettings);
  const lensGeometry = new ExtrudeGeometry(
    wayfarerLensOutline(
      lensWidth - rimThickness * 2,
      lensHeight - rimThickness * 2,
      bottomNarrowing,
      Math.max(cornerRadius - rimThickness, 0.001)
    ),
    { depth: 0.001, bevelEnabled: false }
  );

  const lensY = EYE_OFFSET_Y_METERS;
  const lensHalfWidth = lensWidth / 2;
  const lensHalfHeight = lensHeight / 2;

  for (const side of [-1, 1] as const) {
    const rim = new Mesh(rimGeometry, frameMaterial);
    rim.name = "frame";
    rim.position.set(side * LENS_CENTER_X, lensY, -depth / 2);
    group.add(rim);

    const lens = new Mesh(lensGeometry, lensMaterial);
    lens.name = side < 0 ? "lensLeft" : "lensRight";
    lens.position.set(side * LENS_CENTER_X, lensY, -0.001);
    group.add(lens);

    const temple = createTemple(frameMaterial);
    temple.position.set(
      side * (LENS_CENTER_X + lensHalfWidth),
      lensY + lensHalfHeight * 0.4, // charnière un peu au-dessus du centre du verre
      0
    );
    group.add(temple);
  }

  // Pont épais, intégré visuellement à la barre supérieure (même hauteur
  // haute, chevauche légèrement le haut des cadres pour paraître continu).
  const bridgeWidth = 2 * LENS_CENTER_X - lensWidth + 0.014;
  const bridge = createBridge(frameMaterial, bridgeWidth);
  bridge.name = "frame";
  bridge.scale.set(1, 1.8, 1); // bombe plus épaisse, façon barre acétate
  bridge.position.y = lensY + lensHalfHeight * 0.75;
  group.add(bridge);

  // Largeur charnière à charnière, telle que construite (référence pour la
  // mise à l'échelle Standard/Large, cf. glasses-loader.ts).
  const frontWidthMeters = 2 * (LENS_CENTER_X + lensHalfWidth);

  return { group, frameMaterial, lensMaterial, frontWidthMeters };
}
