import { defineConfig } from "vite";

// Config Vite minimale : build statique pur (HTML/CSS/JS), facilement
// embarquable dans les assets Flutter (flutter_inappwebview) en Phase 2.
// Deux pages : le try-on (index.html) et « Ajouter une monture » (add-frame.html).
export default defineConfig({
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
