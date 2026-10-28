// Monture procédurale "aviator" : verres en forme de goutte (teardrop),
// approximés par une Shape custom extrudée, + pont fin + branches. Pivot du
// Group (0,0,0) = point d'ancrage (nasion), cf. wayfarer.ts.
import { ExtrudeGeometry, Group, Mesh, Shape } from "three";
import { EYE_OFFSET_Y_METERS } from "../canonical-landmarks";
import {
  LENS_CENTER_X,
  createBridge,
  createFrameMaterial,
  createLensMaterial,
  createTemple,
  type ProceduralGlasses,
} from "./common";

function teardropShape(radius: number, dropFactor: number): Shape {
  const shape = new Shape();
  const segments = 32;
  for (let i = 0; i <= segments; i++) {
    const angle = (i / segments) * Math.PI * 2;
    const r = radius * (1 + (angle > Math.PI * 0.5 && angle < Math.PI * 1.5 ? dropFactor : 0));
    const x = Math.cos(angle) * radius;
    const y = Math.sin(angle) * r;
    if (i === 0) shape.moveTo(x, y);
    else shape.lineTo(x, y);
  }
  shape.closePath();
  return shape;
}

export function createAviatorGlasses(): ProceduralGlasses {
  const group = new Group();
  const frameMaterial = createFrameMaterial(0xc9a24b); // monture dorée typique
  const lensMaterial = createLensMaterial("dark");

  const radius = 0.023;
  const outer = teardropShape(radius, 0.35);
  const inner = teardropShape(radius - 0.0035, 0.35);
  outer.holes.push(inner);

  const rimDepth = 0.0035;
  const rimGeometry = new ExtrudeGeometry(outer, {
    depth: rimDepth,
    bevelEnabled: true,
    bevelThickness: rimDepth * 0.4,
    bevelSize: rimDepth * 0.4,
    bevelSegments: 3,
  });
  const lensGeometry = new ExtrudeGeometry(inner, { depth: 0.001, bevelEnabled: false });

  const lensY = EYE_OFFSET_Y_METERS;

  for (const side of [-1, 1] as const) {
    const rim = new Mesh(rimGeometry, frameMaterial);
    rim.name = "frame";
    rim.position.set(side * LENS_CENTER_X, lensY, -0.0017);
    group.add(rim);

    const lens = new Mesh(lensGeometry, lensMaterial);
    lens.name = side < 0 ? "lensLeft" : "lensRight";
    lens.position.set(side * LENS_CENTER_X, lensY, -0.001);
    group.add(lens);

    const temple = createTemple(frameMaterial);
    temple.position.set(side * (LENS_CENTER_X + radius), lensY + radius * 0.5, 0);
    group.add(temple);
  }

  const bridgeWidth = 2 * LENS_CENTER_X - radius * 2 + 0.01;
  const bridge = createBridge(frameMaterial, bridgeWidth);
  bridge.name = "frame";
  bridge.position.y = lensY + radius * 0.6;
  group.add(bridge);

  const frontWidthMeters = 2 * (LENS_CENTER_X + radius);

  return { group, frameMaterial, lensMaterial, frontWidthMeters };
}
