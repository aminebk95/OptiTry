// Filtre "One Euro" (Casiez et al.) : lisse un signal bruité en adaptant la
// coupure du filtre passe-bas selon la vitesse du signal, pour éviter le
// tremblement de la monture tout en restant réactif aux mouvements rapides.
import { Quaternion, Vector3 } from "three";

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

/** Lisse une pose complète (position + rotation) extraite de la matrice de
 * transformation faciale MediaPipe. Position : un OneEuroFilter par axe.
 * Rotation : slerp vers la nouvelle orientation (plus simple et stable). */
export class PoseSmoother {
  // minCutoff/beta relevés par rapport aux valeurs par défaut du filtre
  // (1.0/0.3) : la version précédente accumulait trop de retard pendant les
  // rotations de tête rapides (le verre "éloigné" ne suivait pas assez vite
  // pour rester plaqué au visage). beta plus élevé = plus réactif aux
  // mouvements rapides, au prix d'un peu plus de micro-tremblement statique.
  private fx = new OneEuroFilter(1.4, 0.7);
  private fy = new OneEuroFilter(1.4, 0.7);
  private fz = new OneEuroFilter(1.4, 0.7);
  private currentQuat = new Quaternion();
  private hasQuat = false;

  constructor(private rotationSlerpFactor = 0.65) {}

  smoothPosition(position: Vector3, timestampMs: number): Vector3 {
    return new Vector3(
      this.fx.filter(position.x, timestampMs),
      this.fy.filter(position.y, timestampMs),
      this.fz.filter(position.z, timestampMs)
    );
  }

  smoothRotation(targetQuat: Quaternion): Quaternion {
    if (!this.hasQuat) {
      this.currentQuat.copy(targetQuat);
      this.hasQuat = true;
    } else {
      this.currentQuat.slerp(targetQuat, this.rotationSlerpFactor);
    }
    return this.currentQuat.clone();
  }

  reset(): void {
    this.hasQuat = false;
  }
}
