// Pont de communication entre l'application hôte et le module web.
//
// Hôte -> Web : l'hôte appelle directement les fonctions globales exposées ici
//   (window.loadFrame / window.setColor / window.setLens / window.setSize).
//
// Web -> Hôte, selon l'hôte détecté :
//   - Application Android native (Kotlin) : objet injecté par
//     WebView.addJavascriptInterface sous le nom `OptiTryAndroid`, méthode
//     postMessage(événement, json). Une interface Java n'accepte que des types
//     simples : les arguments sont donc envoyés en une chaîne JSON.
//   - Flutter (flutter_inappwebview) : window.flutter_inappwebview.callHandler.
//   - Navigateur PC (développement) : simple console.log.

export type LensTint = "clear" | "dark";
export type GlassesSize = "standard" | "large";

export interface LoadFrameParams {
  /** Id d'une monture du catalogue (bibliothèque). */
  modelId?: string;
  /** Ou URL d'un .glb (monture numérisée), avec sa forme de repli et son nom. */
  modelUrl?: string;
  shape?: string;
  label?: string;
  color?: string;
  lensTint?: LensTint;
  size?: GlassesSize;
}

export interface TryonEngineHandlers {
  loadFrame: (params: LoadFrameParams) => Promise<void> | void;
  setColor: (hexColor: string) => void;
  setLens: (tint: LensTint) => void;
  setSize: (size: GlassesSize) => void;
}

/** Objet injecté par l'application Android (cf. TryonJsBridge.kt). */
interface AndroidHostBridge {
  postMessage(event: string, payloadJson: string): void;
}

declare global {
  interface Window {
    OptiTryAndroid?: AndroidHostBridge;
    flutter_inappwebview?: {
      callHandler: (name: string, ...args: unknown[]) => Promise<unknown>;
    };
    loadFrame?: (params: LoadFrameParams) => void;
    setColor?: (hexColor: string) => void;
    setLens?: (tint: LensTint) => void;
    setSize?: (size: GlassesSize) => void;
  }
}

/** Vrai quand la page tourne dans l'application Android OptiTry. */
export function isAndroidHost(): boolean {
  return typeof window.OptiTryAndroid?.postMessage === "function";
}

function emit(handlerName: string, payload?: unknown): void {
  if (isAndroidHost()) {
    window.OptiTryAndroid!.postMessage(handlerName, JSON.stringify(payload ?? null));
  } else if (window.flutter_inappwebview?.callHandler) {
    window.flutter_inappwebview.callHandler(handlerName, ...(payload === undefined ? [] : [payload]));
  } else {
    console.log(`[bridge:${handlerName}]`, payload);
  }
}

export const emitReady = (): void => emit("onReady");
export const emitFaceDetected = (detected: boolean): void => emit("onFaceDetected", detected);
export const emitCapture = (base64Png: string): void => emit("onCapture", base64Png);
export const emitError = (message: string): void => emit("onError", message);
/** Page « Ajouter une monture » : modèle généré et enregistré localement. */
export const emitFrameCreated = (info: { id: string; label: string; meta: unknown }): void =>
  emit("onFrameCreated", info);

/** Mode analyse : forme du visage détectée (cf. face-shape/). */
export const emitFaceShape = (result: { shape: string; confidence: number; measures: unknown }): void =>
  emit("onFaceShape", result);

/** Demande d'envoi d'une monture générée (cf. add-frame/upload.ts). */
export interface FrameUploadRequest {
  requestId: string;
  label: string;
  meta: unknown;
  glbBase64: string;
  thumbnailBase64: string;
}
export const emitFrameUpload = (request: FrameUploadRequest): void => emit("onFrameUpload", request);

/**
 * Mode automatique (photo du scanner de lunettes) : la génération n'a pas pu
 * aller jusqu'au bout ; la page reste ouverte pour un réglage manuel.
 */
export const emitAutoFailed = (reason: string): void => emit("onAutoFailed", { reason });

/** Branche les fonctions globales appelées par l'hôte sur le moteur try-on. */
export function registerBridge(handlers: TryonEngineHandlers): void {
  window.loadFrame = (params) => void handlers.loadFrame(params);
  window.setColor = (hexColor) => handlers.setColor(hexColor);
  window.setLens = (tint) => handlers.setLens(tint);
  window.setSize = (size) => handlers.setSize(size);
}
