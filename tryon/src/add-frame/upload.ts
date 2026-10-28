// Envoi d'une monture générée vers la boutique de l'opticien.
//
// L'envoi passe par l'application hôte Android (cf. docs/decisions.md, D6) :
// elle possède déjà la session Supabase de l'opticien, la page web n'a donc
// besoin ni du SDK Supabase ni d'un jeton. Déroulement :
//   1. la page émet « onFrameUpload » (.glb et miniature en base64) ;
//   2. Kotlin les envoie dans Supabase Storage et lie le .glb à l'article ;
//   3. Kotlin répond via window.onFrameUploaded({ requestId, ok, ... }).
import { emitFrameUpload, isAndroidHost } from "../bridge";
import type { OptiTryFrameMeta } from "./frame-model";

export interface FrameUpload {
  id: string;
  label: string;
  glb: Blob;
  thumbnail: Blob;
  meta: OptiTryFrameMeta;
}

/** Réponse de l'hôte à une demande d'envoi. */
interface FrameUploadResponse {
  requestId: string;
  ok: boolean;
  error?: string;
  modelUrl?: string;
  thumbnailUrl?: string;
}

declare global {
  interface Window {
    onFrameUploaded?: (response: FrameUploadResponse) => void;
  }
}

/** Envoi possible seulement dans l'application (sinon : téléchargement manuel). */
export const UPLOAD_AVAILABLE = isAndroidHost();

/** Délai maximal d'envoi (réseau mobile lent, fichier de quelques Mo). */
const UPLOAD_TIMEOUT_MS = 120_000;

const pending = new Map<string, { resolve: (r: FrameUploadResponse) => void; reject: (e: Error) => void }>();

window.onFrameUploaded = (response) => {
  const request = pending.get(response.requestId);
  if (!request) return;
  pending.delete(response.requestId);
  if (response.ok) request.resolve(response);
  else request.reject(new Error(response.error || "Envoi refusé par l'application."));
};

function blobToBase64(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result).split(",")[1] ?? "");
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(blob);
  });
}

export async function uploadFrame(frame: FrameUpload): Promise<{ modelUrl: string; thumbnailUrl: string }> {
  if (!isAndroidHost()) {
    throw new Error("L'envoi se fait depuis l'application OptiTry. Ici, téléchargez le .glb.");
  }
  const requestId = `${frame.id}-${Date.now().toString(36)}`;
  const [glbBase64, thumbnailBase64] = await Promise.all([blobToBase64(frame.glb), blobToBase64(frame.thumbnail)]);

  const response = await new Promise<FrameUploadResponse>((resolve, reject) => {
    const timer = setTimeout(() => {
      pending.delete(requestId);
      reject(new Error("L'envoi a pris trop de temps. Vérifiez la connexion et réessayez."));
    }, UPLOAD_TIMEOUT_MS);
    pending.set(requestId, {
      resolve: (r) => {
        clearTimeout(timer);
        resolve(r);
      },
      reject: (e) => {
        clearTimeout(timer);
        reject(e);
      },
    });
    emitFrameUpload({ requestId, label: frame.label, meta: frame.meta, glbBase64, thumbnailBase64 });
  });
  return { modelUrl: response.modelUrl ?? "", thumbnailUrl: response.thumbnailUrl ?? "" };
}
