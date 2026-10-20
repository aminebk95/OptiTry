// Montures créées depuis une photo (page « Ajouter une monture »), stockées
// localement dans IndexedDB pour être essayées immédiatement dans le try-on,
// avant (ou sans) envoi vers Firebase Storage.
import type { GlassesConfig } from "./scene/glasses-loader";

export interface StoredFrame {
  id: string;
  label: string;
  createdAt: number;
  glb: Blob;
  thumbnail: Blob;
  /** Métadonnées OptiTry (cf. add-frame/frame-model.ts), pour info. */
  meta: unknown;
}

const DB_NAME = "optitry";
const STORE = "customFrames";

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, 1);
    req.onupgradeneeded = () => req.result.createObjectStore(STORE, { keyPath: "id" });
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

function run<T>(mode: IDBTransactionMode, op: (store: IDBObjectStore) => IDBRequest<T>): Promise<T> {
  return openDb().then(
    (db) =>
      new Promise<T>((resolve, reject) => {
        const req = op(db.transaction(STORE, mode).objectStore(STORE));
        req.onsuccess = () => resolve(req.result);
        req.onerror = () => reject(req.error);
      })
  );
}

export function saveCustomFrame(frame: StoredFrame): Promise<IDBValidKey> {
  return run("readwrite", (store) => store.put(frame));
}

export async function listCustomFrames(): Promise<StoredFrame[]> {
  const frames = await run<StoredFrame[]>("readonly", (store) => store.getAll());
  return frames.sort((a, b) => b.createdAt - a.createdAt);
}

/** Entrée de catalogue pour le try-on : le .glb est servi via une URL blob,
 * et placé automatiquement grâce à ses métadonnées (cf. glasses-loader.ts). */
export function toGlassesConfig(frame: StoredFrame): GlassesConfig {
  return {
    id: frame.id,
    label: frame.label,
    shape: "wayfarer",
    modelUrl: URL.createObjectURL(frame.glb),
    offset: { x: 0, y: 0, z: 0 },
    rotationDeg: { x: 0, y: 0, z: 0 },
    colors: [],
  };
}
