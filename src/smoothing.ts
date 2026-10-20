// Filtre "One Euro" (Casiez et al.) : lisse un signal bruité en adaptant la
// coupure du filtre passe-bas selon la vitesse du signal, pour éviter le
// tremblement de la monture tout en restant réactif aux mouvements rapides.
import { Quaternion, Vector2 } from "three";

class LowPassFilter {
  private initialized = false;
  private storedValue = 0;

  filter(value: number, alpha: number): number {
    if (!this.initialized) {
      this.storedValue = value;
      this.initialized = true;
    } else {
      this.storedValue = alpha * value + (1 - alpha) * this.storedValue;
    }
    return this.storedValue;
  }
}

class OneEuroFilter {
  private xFilter = new LowPassFilter();
  private dxFilter = new LowPassFilter();
  private lastTime: number | null = null;
  private lastValue = 0;

  constructor(
    private minCutoff = 1.0,
    private beta = 0.3,
    private dCutoff = 1.0
  ) {}

  private alpha(cutoff: number, dt: number): number {
    const tau = 1 / (2 * Math.PI * cutoff);
    return 1 / (1 + tau / dt);
  }

  filter(value: number, timestampMs: number): number {
    if (this.lastTime === null) {
      this.lastTime = timestampMs;
      this.lastValue = value;
      this.xFilter.filter(value, 1);
      return value;
    }
    const dt = Math.max((timestampMs - this.lastTime) / 1000, 1e-3);
    this.lastTime = timestampMs;

    const dx = (value - this.lastValue) / dt;
    this.lastValue = value;
    const edx = this.dxFilter.filter(dx, this.alpha(this.dCutoff, dt));

    const cutoff = this.minCutoff + this.beta * Math.abs(edx);
    return this.xFilter.filter(value, this.alpha(cutoff, dt));
  }
}

/** Lisse la pose "ancrée écran" de la monture (cf. main.ts) : position du
 * landmark 168 (coordonnées normalisées, donc indépendantes de la taille de
 * la fenêtre), largeur du visage (pixels vidéo source) et rotation. Tout
 * passe par des filtres One Euro (le quaternion composante par composante,
 * puis renormalisé). */
export class ScreenPoseSmoother {
  private fx!: OneEuroFilter;
  private fy!: OneEuroFilter;
  private fScale!: OneEuroFilter;
  private fq!: OneEuroFilter[];
  private lastQuat: Quaternion | null = null;

  constructor() {
    this.reset();
  }

  /** Position normalisée MediaPipe (x,y ∈ [0,1]) : une vitesse de ~0.5/s
   * correspond déjà à un mouvement de tête rapide, d'où un beta élevé. */
  smoothPoint(x: number, y: number, timestampMs: number, out = new Vector2()): Vector2 {
    return out.set(this.fx.filter(x, timestampMs), this.fy.filter(y, timestampMs));
  }

  smoothScale(value: number, timestampMs: number): number {
    return this.fScale.filter(value, timestampMs);
  }

  smoothRotation(target: Quaternion, timestampMs: number, out = new Quaternion()): Quaternion {
    // q et -q sont la même rotation : on garde l'hémisphère du quaternion
    // précédent, sinon le filtre interpolerait à travers une rotation de 360°.
    const sign = this.lastQuat && this.lastQuat.dot(target) < 0 ? -1 : 1;
    out.set(
      this.fq[0].filter(sign * target.x, timestampMs),
      this.fq[1].filter(sign * target.y, timestampMs),
      this.fq[2].filter(sign * target.z, timestampMs),
      this.fq[3].filter(sign * target.w, timestampMs)
    ).normalize();
    (this.lastQuat ??= new Quaternion()).copy(out);
    return out;
  }

  reset(): void {
    this.fx = new OneEuroFilter(1.4, 20);
    this.fy = new OneEuroFilter(1.4, 20);
    this.fScale = new OneEuroFilter(1.0, 0.05);
    this.fq = [0, 1, 2, 3].map(() => new OneEuroFilter(1.5, 1.0));
    this.lastQuat = null;
  }
}
