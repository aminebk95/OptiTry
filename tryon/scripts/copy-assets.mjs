// Copie les binaires livrés dans les packages npm vers public/, pour qu'ils
// soient servis en local par Vite (pas de dépendance à un CDN, fonctionnement
// hors ligne garanti) :
//  - runtime WASM MediaPipe -> public/models/wasm
//  - OpenCV.js (détourage, page « Ajouter une monture ») -> public/vendor
import { copyFileSync, cpSync, existsSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");

const wasmSrc = join(root, "node_modules", "@mediapipe", "tasks-vision", "wasm");
if (existsSync(wasmSrc)) {
  const destDir = join(root, "public", "models", "wasm");
  mkdirSync(destDir, { recursive: true });
  cpSync(wasmSrc, destDir, { recursive: true });
  console.log("[copy-assets] fichiers wasm MediaPipe copiés dans public/models/wasm");
} else {
  console.warn("[copy-assets] dossier wasm MediaPipe introuvable dans node_modules, skip (lancer npm install d'abord).");
}

const opencvSrc = join(root, "node_modules", "@techstark", "opencv-js", "dist", "opencv.js");
if (existsSync(opencvSrc)) {
  const destDir = join(root, "public", "vendor");
  mkdirSync(destDir, { recursive: true });
  copyFileSync(opencvSrc, join(destDir, "opencv.js"));
  console.log("[copy-assets] opencv.js copié dans public/vendor");
} else {
  console.warn("[copy-assets] opencv.js introuvable dans node_modules, skip (lancer npm install d'abord).");
}
