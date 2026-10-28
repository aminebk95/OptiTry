// Chargement paresseux d'OpenCV.js (~10 Mo, WASM embarqué) servi en local
// depuis public/vendor (copié par scripts/copy-assets.mjs) : pas de CDN,
// fonctionne hors ligne et dans les assets Flutter.
import type { CV } from "./cutout";
import { assetUrl } from "../asset-url";

declare global {
  interface Window {
    cv?: CV;
  }
}

let loading: Promise<{ cv: CV }> | null = null;

/** Résout sur `{ cv }` et non sur `cv` : le module Emscripten est un
 * « thenable » qui se résout sur lui-même, l'attendre directement (await,
 * ou le retourner depuis un .then) bouclerait à l'infini. */
export function loadOpenCv(): Promise<{ cv: CV }> {
  loading ??= new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = assetUrl("vendor/opencv.js");
    script.async = true;
    script.onerror = () => reject(new Error("Impossible de charger vendor/opencv.js (lancer npm install)."));
    script.onload = () => {
      const cv = window.cv;
      if (!cv) return reject(new Error("OpenCV.js chargé mais `cv` absent."));
      if (cv.Mat) resolve({ cv });
      else cv.onRuntimeInitialized = () => resolve({ cv });
    };
    document.head.appendChild(script);
  });
  return loading;
}
