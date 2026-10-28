// Envoi d'une monture générée vers le back-office (Firebase Storage).
//
// À BRANCHER : ce module est volontairement un point d'extension unique.
// Implémentation prévue (SDK Firebase web modulaire) :
//   const storage = getStorage(app);
//   await uploadBytes(ref(storage, `frames/${id}/model.glb`), glb, { contentType: "model/gltf-binary" });
//   await uploadBytes(ref(storage, `frames/${id}/thumbnail.png`), thumbnail, { contentType: "image/png" });
//   + document Firestore { id, label, meta, modelPath, thumbnailPath }.
// Alternative si l'upload doit passer par l'app Flutter (auth déjà gérée côté
// Flutter) : envoyer les fichiers en base64 via
// window.flutter_inappwebview.callHandler("onFrameCreated", ...).
import type { OptiTryFrameMeta } from "./frame-model";

export interface FrameUpload {
  id: string;
  label: string;
  glb: Blob;
  thumbnail: Blob;
  meta: OptiTryFrameMeta;
}

export const UPLOAD_AVAILABLE = false;

export async function uploadFrame(frame: FrameUpload): Promise<{ modelUrl: string; thumbnailUrl: string }> {
  console.info("[uploadFrame] non branché (Firebase Storage à venir)", frame.id, frame.meta);
  throw new Error("Envoi vers Firebase Storage pas encore branché.");
}
