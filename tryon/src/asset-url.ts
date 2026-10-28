// URL absolue d'un fichier de public/, résolue par rapport à la page.
// Indispensable avec `base: './'` : l'application Android sert le build
// sous https://appassets.androidplatform.net/assets/tryon/, pas à la racine,
// donc un chemin "/models/..." ne pointerait nulle part.
export function assetUrl(path: string): string {
  return new URL(path.replace(/^\//, ""), document.baseURI).href;
}
