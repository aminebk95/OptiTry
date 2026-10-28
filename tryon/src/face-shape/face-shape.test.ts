// Tests unitaires de l'analyse de forme du visage.
// Lancement : npm test   (node --test, TypeScript exécuté directement par Node 22)
import { test } from "node:test";
import assert from "node:assert/strict";
import { classify, classifyFrames, THRESHOLDS } from "./classifier.ts";
import { angleDeg, computeMeasures, LM, yawAsymmetry, type FaceMeasures, type Point2 } from "./measures.ts";
import { FaceShapeAnalyzer, REQUIRED_FRAMES } from "./analyzer.ts";

/** Mesures types : ovale de référence, modifiées par [over]. */
const face = (over: Partial<FaceMeasures> = {}): FaceMeasures => ({
  faceLength: 1.15,
  foreheadWidth: 0.85,
  cheekboneWidth: 1,
  jawWidth: 0.82,
  jawAngleDeg: 135,
  ...over,
});

// ---------------------------------------------------------------------------
// Classification par règles
// ---------------------------------------------------------------------------

test("visage de proportions moyennes -> ovale", () => {
  assert.equal(classify(face()), "ovale");
});

test("visage long -> rectangulaire", () => {
  assert.equal(classify(face({ faceLength: 1.32 })), "rectangulaire");
  assert.equal(classify(face({ faceLength: THRESHOLDS.longMinLength })), "rectangulaire"); // seuil inclus
});

test("visage court, mâchoire arrondie -> ronde", () => {
  assert.equal(classify(face({ faceLength: 1.0, jawWidth: 0.86, jawAngleDeg: 140 })), "ronde");
});

test("visage court, mâchoire large et anguleuse -> carrée", () => {
  assert.equal(classify(face({ faceLength: 1.02, jawWidth: 0.92, jawAngleDeg: 122 })), "carree");
});

test("mâchoire carrée même à longueur moyenne -> carrée", () => {
  assert.equal(classify(face({ faceLength: 1.15, jawWidth: 0.9, jawAngleDeg: 125 })), "carree");
});

test("front large, menton fin -> cœur", () => {
  assert.equal(classify(face({ foreheadWidth: 0.9, jawWidth: 0.78, jawAngleDeg: 145 })), "coeur");
});

test("pommettes dominantes (front et mâchoire étroits) -> diamant", () => {
  assert.equal(classify(face({ foreheadWidth: 0.72, jawWidth: 0.74, jawAngleDeg: 145 })), "diamant");
});

test("confiance = accord des images avec la forme de la moyenne", () => {
  const frames = [...Array(27).fill(face()), ...Array(3).fill(face({ faceLength: 1.3 }))];
  const result = classifyFrames(frames, face());
  assert.equal(result.shape, "ovale");
  assert.equal(result.confidence, 0.9);
  assert.equal(result.measures.frames, 30);
});

// ---------------------------------------------------------------------------
// Mesures géométriques
// ---------------------------------------------------------------------------

/**
 * Visage synthétique (468 points, image 1000 × 1000) : seuls les points
 * utilisés par l'analyse sont placés, symétriques autour de x = 500.
 * Largeur aux pommettes = 400 px.
 */
function syntheticLandmarks(opts: { length: number; forehead: number; jaw: number; noseShift?: number }): Point2[] {
  const W = 1000;
  const pts: Point2[] = Array.from({ length: 468 }, () => ({ x: 0.5, y: 0.5 }));
  const set = (i: number, x: number, y: number) => (pts[i] = { x: x / W, y: y / W });
  const half = 200; // demi-largeur aux pommettes
  set(LM.CHEEK_LEFT, 500 - half, 480);
  set(LM.CHEEK_RIGHT, 500 + half, 480);
  set(LM.FOREHEAD_TOP, 500, 500 - (opts.length * 2 * half) * 0.45);
  set(LM.CHIN, 500, 500 + (opts.length * 2 * half) * 0.55);
  set(LM.FOREHEAD_LEFT, 500 - opts.forehead * half, 330);
  set(LM.FOREHEAD_RIGHT, 500 + opts.forehead * half, 330);
  set(LM.JAW_LEFT, 500 - opts.jaw * half, 640);
  set(LM.JAW_RIGHT, 500 + opts.jaw * half, 640);
  set(LM.JAW_UPPER_LEFT, 500 - opts.jaw * half - 5, 560);
  set(LM.JAW_UPPER_RIGHT, 500 + opts.jaw * half + 5, 560);
  set(LM.NOSE_TIP, 500 + (opts.noseShift ?? 0), 520);
  return pts;
}

test("angle entre deux segments", () => {
  assert.equal(Math.round(angleDeg({ x: 0, y: 1 }, { x: 0, y: 0 }, { x: 1, y: 0 })), 90);
  assert.equal(Math.round(angleDeg({ x: -1, y: 0 }, { x: 0, y: 0 }, { x: 1, y: 0 })), 180);
});

test("mesures relatives à la largeur aux pommettes", () => {
  const px = syntheticLandmarks({ length: 1.2, forehead: 0.85, jaw: 0.8 }).map((p) => ({ x: p.x * 1000, y: p.y * 1000 }));
  const m = computeMeasures(px)!;
  assert.ok(Math.abs(m.faceLength - 1.2) < 1e-9);
  assert.ok(Math.abs(m.foreheadWidth - 0.85) < 1e-9);
  assert.ok(Math.abs(m.jawWidth - 0.8) < 1e-9);
  assert.equal(m.cheekboneWidth, 1);
  assert.ok(m.jawAngleDeg > 90 && m.jawAngleDeg < 180);
});

test("visage de face : asymétrie nulle ; tourné : asymétrie forte", () => {
  const toPx = (pts: Point2[]) => pts.map((p) => ({ x: p.x * 1000, y: p.y * 1000 }));
  assert.ok(yawAsymmetry(toPx(syntheticLandmarks({ length: 1.15, forehead: 0.85, jaw: 0.8 }))) < 0.01);
  assert.ok(yawAsymmetry(toPx(syntheticLandmarks({ length: 1.15, forehead: 0.85, jaw: 0.8, noseShift: 60 }))) > 0.1);
});

// ---------------------------------------------------------------------------
// Analyseur (collecte sur plusieurs images)
// ---------------------------------------------------------------------------

test("analyse complète après REQUIRED_FRAMES images stables", () => {
  const analyzer = new FaceShapeAnalyzer();
  const lm = syntheticLandmarks({ length: 1.32, forehead: 0.85, jaw: 0.82 });
  let status = analyzer.push(lm, 1000, 1000);
  for (let i = 1; i < REQUIRED_FRAMES; i++) status = analyzer.push(lm, 1000, 1000);
  assert.equal(status.hint, "done");
  assert.equal(status.result?.shape, "rectangulaire");
  assert.equal(status.result?.confidence, 1);
});

test("consignes : pas de visage, tête tournée, trop loin", () => {
  const analyzer = new FaceShapeAnalyzer();
  assert.equal(analyzer.push(null, 1000, 1000).hint, "no-face");
  const turned = syntheticLandmarks({ length: 1.15, forehead: 0.85, jaw: 0.8, noseShift: 60 });
  assert.equal(analyzer.push(turned, 1000, 1000).hint, "turn");
  // Même visage filmé en 2000 px de large : il n'occupe plus que 20 % de l'image.
  const far = syntheticLandmarks({ length: 1.15, forehead: 0.85, jaw: 0.8 }).map((p) => ({ x: p.x / 2, y: p.y }));
  assert.equal(analyzer.push(far, 1000, 1000).hint, "closer");
  assert.equal(analyzer.push(far, 1000, 1000).progress, 0); // aucune image retenue
});

test("les images non conformes ne comptent pas", () => {
  const analyzer = new FaceShapeAnalyzer();
  const ok = syntheticLandmarks({ length: 1.15, forehead: 0.85, jaw: 0.82 });
  const turned = syntheticLandmarks({ length: 1.15, forehead: 0.85, jaw: 0.82, noseShift: 60 });
  for (let i = 0; i < 10; i++) analyzer.push(ok, 1000, 1000);
  analyzer.push(turned, 1000, 1000);
  const status = analyzer.push(ok, 1000, 1000);
  assert.equal(Math.round(status.progress * REQUIRED_FRAMES), 11);
});
