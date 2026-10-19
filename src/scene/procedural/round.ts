// Monture procédurale "ronde" : verres circulaires (TorusGeometry) + pont +
// branches. Pivot du Group (0,0,0) = point d'ancrage (nasion), cf. wayfarer.ts.
import { CircleGeometry, Group, Mesh, TorusGeometry } from "three";
import { EYE_OFFSET_Y_METERS } from "../canonical-landmarks";
import {
  LENS_CENTER_X,
  createBridge,
  createFrameMaterial,
  createLensMaterial,
  createTemple,
  type ProceduralGlasses,
} from "./common";

export function createRoundGlasses(): ProceduralGlasses {
  const group = new Group();
  const frameMaterial = createFrameMaterial();
  const lensMaterial = createLensMaterial("dark");

  const lensRadius = 0.021;
  const rimGeometry = new TorusGeometry(lensRadius, 0.0025, 12, 32);
  const lensGeometry = new CircleGeometry(lensRadius - 0.001, 32);

  const lensY = EYE_OFFSET_Y_METERS;

  for (const side of [-1, 1] as const) {
    const rim = new Mesh(rimGeometry, frameMaterial);
    rim.name = "frame";
    rim.position.set(side * LENS_CENTER_X, lensY, 0);
    group.add(rim);

    const lens = new Mesh(lensGeometry, lensMaterial);
    lens.name = side < 0 ? "lensLeft" : "lensRight";
    lens.position.set(side * LENS_CENTER_X, lensY, -0.001);
    group.add(lens);

    const temple = createTemple(frameMaterial);
    temple.position.set(
      side * (LENS_CENTER_X + lensRadius),
      lensY + lensRadius * 0.4,
      0
    );
    group.add(temple);
  }

  const bridgeWidth = 2 * LENS_CENTER_X - lensRadius * 2 + 0.012;
  const bridge = createBridge(frameMaterial, bridgeWidth);
  bridge.name = "frame";
  bridge.position.y = lensY + lensRadius * 0.5;
  group.add(bridge);

  const frontWidthMeters = 2 * (LENS_CENTER_X + lensRadius);

  return { group, frameMaterial, lensMaterial, frontWidthMeters };
}
