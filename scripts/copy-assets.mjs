// Copie les binaires WASM du runtime MediaPipe (livrés dans le package npm)
// vers public/models/wasm, pour qu'ils soient servis en local par Vite
// (pas de dépendance à un CDN, fonctionnement hors ligne garanti).
import { cpSync, existsSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = dirname(fileURLToPath(import.meta.url));
const srcDir = join(__dirname, "..", "node_modules", "@mediapipe", "tasks-vision", "wasm");
const destDir = join(__dirname, "..", "public", "models", "wasm");

if (!existsSync(srcDir)) {
  console.warn("[copy-assets] dossier wasm introuvable dans node_modules, skip (lancer npm install d'abord).");
  process.exit(0);
}

mkdirSync(destDir, { recursive: true });
cpSync(srcDir, destDir, { recursive: true });
console.log("[copy-assets] fichiers wasm MediaPipe copiés dans public/models/wasm");
