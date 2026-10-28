// Panneau de calage (mode debug, touche D) : sliders pour ajuster à la main
// l'offset/rotation/échelle d'UNE monture (.glb ou procédurale) et la forme
// de l'occluder de tête, et exporter le résultat en JSON au format attendu
// par GlassesConfig (offset, rotationDeg) — pour que la boutique/l'intégrateur
// n'ait qu'à coller ces valeurs dans le catalogue une fois le calage validé.
// L'export est AUSSI enregistré dans localStorage : calage par modèle (id du
// catalogue) et occluder (commun à tous les modèles), réappliqués
// automatiquement au changement de monture et au rechargement de la page.
// L'ancrage (décalage du pivot par rapport au landmark 168, en espace monture)
// est commun à tous les modèles et enregistré à part.
import type { Group } from "three";
import { FORWARD_NUDGE_METERS } from "../scene/canonical-landmarks";
import {
  DEFAULT_OCCLUSION_PARAMS,
  type OcclusionHead,
  type OcclusionParams,
} from "../scene/occlusion-head";

export interface GlbCalibration {
  offset: { x: number; y: number; z: number };
  rotationDeg: { x: number; y: number; z: number };
  scale: number;
}

const DEFAULT_CALIBRATION: GlbCalibration = {
  offset: { x: 0, y: 0, z: 0 },
  rotationDeg: { x: 0, y: 0, z: 0 },
  scale: 1,
};

/** Décalage local (mètres, espace monture après rotation) du pivot par
 * rapport au point 168 projeté. Par défaut : 1cm vers l'avant (le pont de la
 * monture repose devant la peau, pas dedans). */
export interface AnchorOffset {
  x: number;
  y: number;
  z: number;
}

export const DEFAULT_ANCHOR_OFFSET: AnchorOffset = { x: 0, y: 0, z: FORWARD_NUDGE_METERS };

const CALIBRATION_KEY_PREFIX = "optitry.calibration.";
const OCCLUDER_KEY = "optitry.occluder";
const ANCHOR_KEY = "optitry.anchor";

// localStorage peut être indisponible (navigation privée, WebView sans
// stockage) : le calage marche alors normalement, sans persistance.
function loadJson<T>(key: string): T | null {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : null;
  } catch {
    return null;
  }
}

function saveJson(key: string, value: unknown): boolean {
  try {
    localStorage.setItem(key, JSON.stringify(value));
    return true;
  } catch {
    return false;
  }
}

function removeKey(key: string): void {
  try {
    localStorage.removeItem(key);
  } catch {
    // ignoré, cf. loadJson
  }
}

function el<T extends HTMLElement>(id: string): T {
  return document.getElementById(id) as T;
}

export function setupCalibrationPanel(
  target: Group,
  occlusion: OcclusionHead,
  anchor: Group
): {
  panel: HTMLElement;
  /** Charge le calage enregistré pour ce modèle (ou les valeurs par défaut). */
  setModel: (modelId: string) => void;
} {
  const panel = el<HTMLDivElement>("calibration-panel");
  const sliders = {
    offsetX: el<HTMLInputElement>("cal-offset-x"),
    offsetY: el<HTMLInputElement>("cal-offset-y"),
    offsetZ: el<HTMLInputElement>("cal-offset-z"),
    rotX: el<HTMLInputElement>("cal-rot-x"),
    rotY: el<HTMLInputElement>("cal-rot-y"),
    rotZ: el<HTMLInputElement>("cal-rot-z"),
    scale: el<HTMLInputElement>("cal-scale"),
  };
  const labels = {
    offsetX: el<HTMLSpanElement>("cal-offset-x-val"),
    offsetY: el<HTMLSpanElement>("cal-offset-y-val"),
    offsetZ: el<HTMLSpanElement>("cal-offset-z-val"),
    rotX: el<HTMLSpanElement>("cal-rot-x-val"),
    rotY: el<HTMLSpanElement>("cal-rot-y-val"),
    rotZ: el<HTMLSpanElement>("cal-rot-z-val"),
    scale: el<HTMLSpanElement>("cal-scale-val"),
  };
  // Sliders occluder en cm (plus lisible), convertis en mètres à l'application.
  const occSliders = {
    width: el<HTMLInputElement>("occ-width"),
    depth: el<HTMLInputElement>("occ-depth"),
    frontZ: el<HTMLInputElement>("occ-front-z"),
    sideExponent: el<HTMLInputElement>("occ-sides"),
  };
  const occLabels = {
    width: el<HTMLSpanElement>("occ-width-val"),
    depth: el<HTMLSpanElement>("occ-depth-val"),
    frontZ: el<HTMLSpanElement>("occ-front-z-val"),
    sideExponent: el<HTMLSpanElement>("occ-sides-val"),
  };
  // Sliders d'ancrage en cm, convertis en mètres à l'application.
  const anchorSliders = {
    x: el<HTMLInputElement>("anchor-x"),
    y: el<HTMLInputElement>("anchor-y"),
    z: el<HTMLInputElement>("anchor-z"),
  };
  const anchorLabels = {
    x: el<HTMLSpanElement>("anchor-x-val"),
    y: el<HTMLSpanElement>("anchor-y-val"),
    z: el<HTMLSpanElement>("anchor-z-val"),
  };
  const exportBtn = el<HTMLButtonElement>("cal-export-btn");
  const resetBtn = el<HTMLButtonElement>("cal-reset-btn");
  const output = el<HTMLPreElement>("cal-export-output");

  let currentModelId: string | null = null;

  function readCalibration(): GlbCalibration {
    return {
      offset: {
        x: parseFloat(sliders.offsetX.value),
        y: parseFloat(sliders.offsetY.value),
        z: parseFloat(sliders.offsetZ.value),
      },
      rotationDeg: {
        x: parseFloat(sliders.rotX.value),
        y: parseFloat(sliders.rotY.value),
        z: parseFloat(sliders.rotZ.value),
      },
      scale: parseFloat(sliders.scale.value),
    };
  }

  function readOcclusion(): OcclusionParams {
    return {
      width: parseFloat(occSliders.width.value) / 100,
      depth: parseFloat(occSliders.depth.value) / 100,
      frontZ: parseFloat(occSliders.frontZ.value) / 100,
      sideExponent: parseFloat(occSliders.sideExponent.value),
    };
  }

  function readAnchor(): AnchorOffset {
    return {
      x: parseFloat(anchorSliders.x.value) / 100,
      y: parseFloat(anchorSliders.y.value) / 100,
      z: parseFloat(anchorSliders.z.value) / 100,
    };
  }

  function applyAnchor(): void {
    const offset = readAnchor();
    anchor.position.set(offset.x, offset.y, offset.z);
    anchorLabels.x.textContent = `${(offset.x * 100).toFixed(2)} cm`;
    anchorLabels.y.textContent = `${(offset.y * 100).toFixed(2)} cm`;
    anchorLabels.z.textContent = `${(offset.z * 100).toFixed(2)} cm`;
  }

  function setAnchorSliders(offset: AnchorOffset): void {
    anchorSliders.x.value = String(offset.x * 100);
    anchorSliders.y.value = String(offset.y * 100);
    anchorSliders.z.value = String(offset.z * 100);
    applyAnchor();
  }

  function apply(): void {
    const { offset, rotationDeg, scale } = readCalibration();
    target.position.set(offset.x, offset.y, offset.z);
    target.rotation.set(
      (rotationDeg.x * Math.PI) / 180,
      (rotationDeg.y * Math.PI) / 180,
      (rotationDeg.z * Math.PI) / 180
    );
    target.scale.setScalar(scale);

    labels.offsetX.textContent = offset.x.toFixed(4);
    labels.offsetY.textContent = offset.y.toFixed(4);
    labels.offsetZ.textContent = offset.z.toFixed(4);
    labels.rotX.textContent = `${rotationDeg.x}°`;
    labels.rotY.textContent = `${rotationDeg.y}°`;
    labels.rotZ.textContent = `${rotationDeg.z}°`;
    labels.scale.textContent = `×${scale.toFixed(2)}`;
  }

  function applyOcclusion(): void {
    const params = readOcclusion();
    occlusion.setParams(params);
    occLabels.width.textContent = `${(params.width * 100).toFixed(1)} cm`;
    occLabels.depth.textContent = `${(params.depth * 100).toFixed(1)} cm`;
    occLabels.frontZ.textContent = `${(params.frontZ * 100).toFixed(2)} cm`;
    occLabels.sideExponent.textContent = params.sideExponent.toFixed(1);
  }

  function setCalibrationSliders(cal: GlbCalibration): void {
    sliders.offsetX.value = String(cal.offset.x);
    sliders.offsetY.value = String(cal.offset.y);
    sliders.offsetZ.value = String(cal.offset.z);
    sliders.rotX.value = String(cal.rotationDeg.x);
    sliders.rotY.value = String(cal.rotationDeg.y);
    sliders.rotZ.value = String(cal.rotationDeg.z);
    sliders.scale.value = String(cal.scale);
    apply();
  }

  function setOcclusionSliders(params: OcclusionParams): void {
    occSliders.width.value = String(params.width * 100);
    occSliders.depth.value = String(params.depth * 100);
    occSliders.frontZ.value = String(params.frontZ * 100);
    occSliders.sideExponent.value = String(params.sideExponent);
    applyOcclusion();
  }

  function setModel(modelId: string): void {
    currentModelId = modelId;
    const saved = loadJson<GlbCalibration>(CALIBRATION_KEY_PREFIX + modelId);
    setCalibrationSliders(saved ?? DEFAULT_CALIBRATION);
    output.textContent = saved ? `Calage enregistré chargé pour « ${modelId} ».` : "";
  }

  Object.values(sliders).forEach((input) => input.addEventListener("input", apply));
  Object.values(occSliders).forEach((input) => input.addEventListener("input", applyOcclusion));
  Object.values(anchorSliders).forEach((input) => input.addEventListener("input", applyAnchor));

  resetBtn.addEventListener("click", () => {
    setCalibrationSliders(DEFAULT_CALIBRATION);
    setOcclusionSliders(DEFAULT_OCCLUSION_PARAMS);
    setAnchorSliders(DEFAULT_ANCHOR_OFFSET);
    if (currentModelId) removeKey(CALIBRATION_KEY_PREFIX + currentModelId);
    removeKey(OCCLUDER_KEY);
    removeKey(ANCHOR_KEY);
    output.textContent = "Valeurs par défaut rétablies (calage enregistré supprimé).";
  });

  exportBtn.addEventListener("click", () => {
    const calibration = readCalibration();
    const occluder = readOcclusion();
    const anchorOffset = readAnchor();
    const saved =
      (currentModelId ? saveJson(CALIBRATION_KEY_PREFIX + currentModelId, calibration) : false) &&
      saveJson(OCCLUDER_KEY, occluder) &&
      saveJson(ANCHOR_KEY, anchorOffset);
    output.textContent =
      JSON.stringify({ ...calibration, occluder, anchor: anchorOffset }, null, 2) +
      (saved
        ? `\n\n✓ Enregistré (localStorage) pour « ${currentModelId} ».`
        : "\n\n⚠ localStorage indisponible : calage non enregistré.");
  });

  setOcclusionSliders({ ...DEFAULT_OCCLUSION_PARAMS, ...loadJson<Partial<OcclusionParams>>(OCCLUDER_KEY) });
  setAnchorSliders({ ...DEFAULT_ANCHOR_OFFSET, ...loadJson<Partial<AnchorOffset>>(ANCHOR_KEY) });
  setCalibrationSliders(DEFAULT_CALIBRATION);

  return { panel, setModel };
}
