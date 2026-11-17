// Produit les photos catalogue des 20 montures de démonstration :
//   npm run demo-photos
//   npm run demo-photos -- --only=<id de monture> [--color=#rrggbb]   (essai sur une monture)
// -> ../supabase/demo-photos/<frame_id>-1.webp (trois quarts) et -2.webp (face)
//
// Lit la liste des montures (id, couleur, modèle 3D) dans supabase/seed.sql,
// démarre le serveur Vite, ouvre tools/render-photos.html dans Chrome (ou Edge)
// sans interface et récupère chaque image par le protocole DevTools.
// Ensuite : node ../supabase/upload-demo-photos.mjs (envoi dans Supabase).
import { spawn } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const SEED = resolve(ROOT, "../supabase/seed.sql");
const OUT = resolve(ROOT, "../supabase/demo-photos");
const VITE_PORT = 5179;
const DEBUG_PORT = 9333;
const VIEWS = ["trois-quarts", "face"];

const BROWSERS = [
  process.env.CHROME_PATH,
  "C:/Program Files/Google/Chrome/Application/chrome.exe",
  "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe",
  "/usr/bin/google-chrome",
  "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
].filter(Boolean);

/** Lignes « ('f000…', '5000…', marque, modèle, …, '#hex', …, 'modele-3d', …) » du seed. */
function readDemoFrames() {
  const sql = readFileSync(SEED, "utf8");
  // Les colonnes du seed sont alignées par des espaces : \s* partout.
  const row = /\('(f0000000-[0-9a-f-]+)',\s*'[0-9a-f-]+',\s*'([^']+)',\s*'([^']+)',[^\n]*?'(#[0-9a-fA-F]{6})',\s*\d+,\s*\d+,\s*\d+,\s*'([^']+)'/g;
  const frames = [...sql.matchAll(row)].map((m) => ({ id: m[1], name: `${m[2]} ${m[3]}`, color: m[4], modelId: m[5] }));
  if (frames.length === 0) throw new Error("Aucune monture trouvée dans seed.sql");
  return frames;
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function waitFor(url, timeoutMs = 30000) {
  const end = Date.now() + timeoutMs;
  while (Date.now() < end) {
    try {
      const res = await fetch(url);
      if (res.ok) return res;
    } catch {
      /* pas encore prêt */
    }
    await sleep(300);
  }
  throw new Error(`Pas de réponse de ${url}`);
}

/** Client minimal du protocole DevTools (une page). */
async function connect(wsUrl) {
  const ws = new WebSocket(wsUrl);
  await new Promise((r, j) => {
    ws.addEventListener("open", r, { once: true });
    ws.addEventListener("error", j, { once: true });
  });
  let nextId = 1;
  const pending = new Map();
  ws.addEventListener("message", (e) => {
    const msg = JSON.parse(e.data);
    if (msg.id && pending.has(msg.id)) {
      pending.get(msg.id)(msg);
      pending.delete(msg.id);
    }
  });
  const send = (method, params = {}) =>
    new Promise((r) => {
      const id = nextId++;
      pending.set(id, r);
      ws.send(JSON.stringify({ id, method, params }));
    });
  const evaluate = async (expression) => {
    const msg = await send("Runtime.evaluate", { expression, awaitPromise: true, returnByValue: true });
    if (msg.result?.exceptionDetails) throw new Error(msg.result.exceptionDetails.exception?.description ?? "Erreur JS");
    return msg.result?.result?.value;
  };
  return { evaluate, close: () => ws.close() };
}

async function main() {
  const only = process.argv.find((a) => a.startsWith("--only="))?.slice(7);
  const color = process.argv.find((a) => a.startsWith("--color="))?.slice(8);
  const frames = readDemoFrames()
    .filter((f) => !only || f.id.endsWith(only))
    .map((f) => (color ? { ...f, color } : f));
  if (frames.length === 0) throw new Error(`Aucune monture ne correspond à ${only}`);
  const browser = BROWSERS.find((p) => existsSync(p));
  if (!browser) throw new Error("Chrome ou Edge introuvable (variable CHROME_PATH)");
  mkdirSync(OUT, { recursive: true });

  const vite = spawn(process.execPath, [join(ROOT, "node_modules/vite/bin/vite.js"), "--port", String(VITE_PORT), "--strictPort"], {
    cwd: ROOT,
    stdio: "ignore",
  });
  const chrome = spawn(
    browser,
    [
      "--headless=new",
      `--remote-debugging-port=${DEBUG_PORT}`,
      `--user-data-dir=${join(tmpdir(), "optitry-render-photos")}`,
      "--use-angle=swiftshader",
      "--enable-unsafe-swiftshader",
      "--window-size=1300,900",
      `http://localhost:${VITE_PORT}/tools/render-photos.html`,
    ],
    { stdio: "ignore" }
  );

  try {
    await waitFor(`http://localhost:${VITE_PORT}/tools/render-photos.html`);
    const targets = await (await waitFor(`http://127.0.0.1:${DEBUG_PORT}/json`)).json();
    const page = targets.find((t) => t.type === "page");
    const cdp = await connect(page.webSocketDebuggerUrl);
    for (let i = 0; i < 100 && !(await cdp.evaluate("window.renderReady === true")); i++) await sleep(300);

    for (const frame of frames) {
      for (const [index, view] of VIEWS.entries()) {
        const dataUrl = await cdp.evaluate(
          `window.renderFrame(${JSON.stringify({ modelId: frame.modelId, color: frame.color, view })})`
        );
        const file = join(OUT, `${frame.id}-${index + 1}.webp`);
        writeFileSync(file, Buffer.from(dataUrl.split(",")[1], "base64"));
      }
      console.log(`✓ ${frame.name} (${frame.modelId}, ${frame.color})`);
    }
    cdp.close();
    console.log(`${frames.length * VIEWS.length} images dans ${OUT}`);
  } finally {
    chrome.kill();
    vite.kill();
  }
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
