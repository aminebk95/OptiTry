// Conversions de coordonnées entre les trois espaces du try-on :
//  - normalisé MediaPipe (x,y ∈ [0,1] sur l'image SOURCE de la webcam),
//  - écran (pixels CSS tels que VUS par l'utilisateur, relatifs à #stage),
//  - monde Three.js (caméra à l'origine, regard vers -Z).
// C'est le SEUL endroit qui connaît le recadrage `object-fit: cover` et le
// miroir CSS de #stage : tout le reste du code passe par normToScreen().
import { Vector2, Vector3, type PerspectiveCamera } from "three";

export class ScreenSpace {
  constructor(
    private readonly video: HTMLVideoElement,
    private readonly stage: HTMLElement,
    /** #stage est mirroré via CSS (`transform: scaleX(-1)`, cf. styles.css). */
    private readonly mirrored = true
  ) {}

  get width(): number {
    return this.stage.clientWidth;
  }

  get height(): number {
    return this.stage.clientHeight;
  }

  /** Facteur `object-fit: cover` : pixels vidéo source -> pixels CSS affichés. */
  coverScale(): number {
    return Math.max(this.width / this.video.videoWidth, this.height / this.video.videoHeight);
  }

  /** Coordonnées normalisées MediaPipe -> pixels écran affichés (cover + miroir). */
  normToScreen(x: number, y: number, out = new Vector2()): Vector2 {
    const s = this.coverScale();
    const displayedW = this.video.videoWidth * s;
    const displayedH = this.video.videoHeight * s;
    // Pixel dans #stage AVANT miroir (cover centre l'image et rogne l'excédent).
    const px = (this.width - displayedW) / 2 + x * displayedW;
    const py = (this.height - displayedH) / 2 + y * displayedH;
    return out.set(this.mirrorX(px), py);
  }

  /** Point écran -> point monde sur le plan z = -depth (repère caméra). Le
   * canvas WebGL est DANS #stage, donc lui aussi mirroré : on dé-mirroire X
   * avant de passer en NDC. */
  screenToWorld(sx: number, sy: number, depth: number, camera: PerspectiveCamera, out = new Vector3()): Vector3 {
    const ndcX = (this.mirrorX(sx) / this.width) * 2 - 1;
    const ndcY = 1 - (sy / this.height) * 2;
    const dir = out.set(ndcX, ndcY, 0.5).unproject(camera).sub(camera.position);
    const t = (-depth - camera.position.z) / dir.z;
    return dir.multiplyScalar(t).add(camera.position);
  }

  /** Point monde -> pixels écran (inverse de screenToWorld, pour le debug). */
  worldToScreen(world: Vector3, camera: PerspectiveCamera, out = new Vector2()): Vector2 {
    const ndc = world.clone().project(camera);
    const cx = ((ndc.x + 1) / 2) * this.width;
    const cy = ((1 - ndc.y) / 2) * this.height;
    return out.set(this.mirrorX(cx), cy);
  }

  /** Taille (unités monde) d'un pixel écran sur le plan z = -depth. Dépend du
   * FOV, mais le FOV s'annule au rendu : la monture retombe toujours sur la
   * même taille en pixels, quel que soit le FOV de la caméra Three.js. */
  worldPerPixel(depth: number, camera: PerspectiveCamera): number {
    const fovRad = (camera.getEffectiveFOV() * Math.PI) / 180;
    return (2 * depth * Math.tan(fovRad / 2)) / this.height;
  }

  private mirrorX(x: number): number {
    return this.mirrored ? this.width - x : x;
  }
}
