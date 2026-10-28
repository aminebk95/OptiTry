import { defineConfig } from "vite";

// Config Vite minimale : build statique pur (HTML/CSS/JS), embarqué dans les
// assets de l'application Android (copie automatique par Gradle, servie par
// WebViewAssetLoader). Deux pages : le try-on (index.html) et « Ajouter une
// monture » (add-frame.html).
export default defineConfig({
  // Chemins relatifs : le build est servi sous /assets/tryon/ dans l'app.
  base: "./",
  server: {
    host: true, // accessible depuis le réseau local (test sur mobile en dev)
    port: 5173,
  },
  build: {
    outDir: "dist",
    assetsDir: "assets",
    rollupOptions: {
      input: {
        main: "index.html",
        addFrame: "add-frame.html",
      },
    },
  },
});
