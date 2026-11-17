// Envoie les photos de démonstration (supabase/demo-photos/*.webp) dans le
// bucket frame-photos et les rattache aux montures :
//   node supabase/upload-demo-photos.mjs
//
// À lancer UNE fois après seed.sql (et après chaque nouveau rendu des photos).
// Ensuite, seed.sql retrouve les fichiers tout seul à chaque réexécution.
//
// Aucune clé secrète : le script se connecte comme chaque opticien de démo
// (mot de passe commun du README) et la RLS ne l'autorise qu'à écrire dans
// SA boutique, exactement comme l'application.
import { readdirSync, readFileSync } from "node:fs";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const HERE = dirname(fileURLToPath(import.meta.url));
const PHOTOS = join(HERE, "demo-photos");
const DEMO_PASSWORD = "OptiTry2026!";
/** Boutique de démo -> compte de l'opticien (cf. seed.sql). */
const SHOPS = {
  "50000000-0000-4000-8000-000000000001": "opticien1@demo.optitry.tn",
  "50000000-0000-4000-8000-000000000002": "opticien2@demo.optitry.tn",
  "50000000-0000-4000-8000-000000000003": "opticien3@demo.optitry.tn",
};

function readLocalProperties() {
  const text = readFileSync(resolve(HERE, "../local.properties"), "utf8");
  const get = (key) => text.match(new RegExp(`^${key}=(.*)$`, "m"))?.[1]?.trim();
  const url = get("SUPABASE_URL")?.replace(/\/+(rest\/v1\/?)?$/, "");
  const key = get("SUPABASE_ANON_KEY");
  if (!url || !key) throw new Error("SUPABASE_URL / SUPABASE_ANON_KEY absents de local.properties");
  return { url, key };
}

/** Monture -> boutique, lu dans seed.sql (source de vérité des données de démo). */
function readFrameShops() {
  const sql = readFileSync(join(HERE, "seed.sql"), "utf8");
  const pairs = [...sql.matchAll(/\('(f0000000-[0-9a-f-]+)',\s*'(50000000-[0-9a-f-]+)'/g)];
  return new Map(pairs.map((m) => [m[1], m[2]]));
}

async function call(url, init, what) {
  const res = await fetch(url, init);
  if (!res.ok) throw new Error(`${what} : HTTP ${res.status} ${await res.text()}`);
  return res;
}

async function main() {
  const { url, key } = readLocalProperties();
  const frameShops = readFrameShops();
  const files = readdirSync(PHOTOS).filter((f) => /^f0000000-.*-\d\.webp$/.test(f));
  if (files.length === 0) throw new Error("Aucune photo : lancez d'abord « npm run demo-photos » dans tryon/");

  for (const [shopId, email] of Object.entries(SHOPS)) {
    const auth = await call(
      `${url}/auth/v1/token?grant_type=password`,
      { method: "POST", headers: { apikey: key, "Content-Type": "application/json" }, body: JSON.stringify({ email, password: DEMO_PASSWORD }) },
      `Connexion ${email}`
    ).then((r) => r.json());
    const headers = { apikey: key, Authorization: `Bearer ${auth.access_token}` };

    const mine = files.filter((f) => frameShops.get(f.slice(0, 36)) === shopId);
    for (const file of mine) {
      const frameId = file.slice(0, 36);
      const n = Number(file.slice(37, 38));
      const path = `${shopId}/${frameId}/demo-${n}.webp`;
      await call(
        `${url}/storage/v1/object/frame-photos/${path}`,
        { method: "POST", headers: { ...headers, "Content-Type": "image/webp", "x-upsert": "true" }, body: readFileSync(join(PHOTOS, file)) },
        `Envoi ${path}`
      );
      await call(
        `${url}/rest/v1/frame_photos?on_conflict=frame_id,position`,
        {
          method: "POST",
          headers: { ...headers, "Content-Type": "application/json", Prefer: "resolution=merge-duplicates,return=minimal" },
          body: JSON.stringify({ frame_id: frameId, path, position: n - 1 }),
        },
        `Photo ${path}`
      );
      if (n === 1) {
        await call(
          `${url}/rest/v1/frames?id=eq.${frameId}`,
          { method: "PATCH", headers: { ...headers, "Content-Type": "application/json", Prefer: "return=minimal" }, body: JSON.stringify({ thumbnail_path: path }) },
          `Vignette ${frameId}`
        );
      }
    }
    console.log(`✓ ${email} : ${mine.length} photos`);
  }
}

main().catch((e) => {
  console.error(e.message ?? e);
  process.exit(1);
});
