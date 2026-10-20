// Pont de communication Flutter <-> Web via flutter_inappwebview.
//
// Flutter -> Web : appelle directement les fonctions globales exposées ici
//   (window.loadFrame / window.setColor / window.setLens / window.setSize).
// Web -> Flutter : utilise window.flutter_inappwebview.callHandler(name, ...)
//   pour émettre onReady / onFaceDetected / onCapture / onError.
//
// En dehors d'une WebView Flutter (test navigateur PC), les émissions
// retombent simplement sur un console.log pour ne pas planter la démo.

export type LensTint = "clear" | "dark";
export type GlassesSize = "standard" | "large";

export interface LoadFrameParams {
  modelId: string;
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

declare global {
  interface Window {
    flutter_inappwebview?: {
      callHandler: (name: string, ...args: unknown[]) => Promise<unknown>;
    };
    loadFrame?: (params: LoadFrameParams) => void;
    setColor?: (hexColor: string) => void;
    setLens?: (tint: LensTint) => void;
    setSize?: (size: GlassesSize) => void;
  }
}

function emit(handlerName: string, ...args: unknown[]): void {
  if (window.flutter_inappwebview?.callHandler) {
    window.flutter_inappwebview.callHandler(handlerName, ...args);
  } else {
    console.log(`[bridge:${handlerName}]`, ...args);
  }
}

export const emitReady = (): void => emit("onReady");
export const emitFaceDetected = (detected: boolean): void => emit("onFaceDetected", detected);
export const emitCapture = (base64Png: string): void => emit("onCapture", base64Png);
export const emitError = (message: string): void => emit("onError", message);
/** Page « Ajouter une monture » : modèle généré et enregistré localement. */
export const emitFrameCreated = (info: { id: string; label: string; meta: unknown }): void =>
  emit("onFrameCreated", info);

/** Branche les fonctions globales appelées par Flutter sur le moteur try-on. */
export function registerBridge(handlers: TryonEngineHandlers): void {
  window.loadFrame = (params) => void handlers.loadFrame(params);
  window.setColor = (hexColor) => handlers.setColor(hexColor);
  window.setLens = (tint) => handlers.setLens(tint);
  window.setSize = (size) => handlers.setSize(size);
}
