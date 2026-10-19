// Télécharge le modèle MediaPipe FaceLandmarker pré-entraîné une seule fois,
// pour qu'il soit servi en local (hors ligne) au lieu de passer par un CDN.
import { createWriteStream, existsSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import https from "node:https";

const __dirname = dirname(fileURLToPath(import.meta.url));
const destDir = join(__dirname, "..", "public", "models");
const destFile = join(destDir, "face_landmarker.task");
const url =
  "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task";

if (existsSync(destFile)) {
  console.log("[fetch-model] face_landmarker.task déjà présent, skip.");
  process.exit(0);
}

mkdirSync(destDir, { recursive: true });

console.log(`[fetch-model] téléchargement depuis ${url} ...`);
https.get(url, (res) => {
  if (res.statusCode !== 200) {
    console.error(`[fetch-model] échec HTTP ${res.statusCode}`);
    process.exit(1);
  }
  const file = createWriteStream(destFile);
  res.pipe(file);
  file.on("finish", () => {
    file.close();
    console.log("[fetch-model] modèle téléchargé dans public/models/face_landmarker.task");
  });
}).on("error", (err) => {
  console.error("[fetch-model] erreur réseau:", err.message);
  process.exit(1);
});
