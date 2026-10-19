// Matériaux partagés des montures : finitions métal (pastilles Or / Argent /
// Gunmetal / Noir mat) et verres (MeshPhysicalMaterial avec reflet + teinte).
// Ces matériaux ne rendent correctement que si scene.environment est défini
// (RoomEnvironment via PMREMGenerator, cf. scene.ts) : un métal à
// metalness=1 n'a pas de diffus, il ne fait QUE refléter son environnement.
import {
  BufferAttribute,
  FrontSide,
  MeshPhysicalMaterial,
  MeshStandardMaterial,
  type BufferGeometry,
  type Side,
} from "three";
import type { LensTint } from "../bridge";

export interface FrameFinish {
  label: string;
  metalness: number;
  roughness: number;
}

/** Finitions métal, indexées par la couleur hex utilisée dans le catalogue
 * (`colors`) et par le pont Flutter (setColor). Une couleur absente de cette
 * table ne change que la teinte du matériau (montures acétate). */
export const METAL_FINISHES: Record<string, FrameFinish> = {
  "#d4af37": { label: "Or", metalness: 1, roughness: 0.25 },
  "#c8c9cc": { label: "Argent", metalness: 1, roughness: 0.25 },
  "#53565c": { label: "Gunmetal", metalness: 1, roughness: 0.25 },
  "#1c1c1c": { label: "Noir mat", metalness: 0.3, roughness: 0.6 },
};

export function createMetalFrameMaterial(): MeshStandardMaterial {
  return new MeshStandardMaterial({ color: 0xd4af37, metalness: 1, roughness: 0.25 });
}

export function applyFrameColor(material: MeshStandardMaterial, hexColor: string): void {
  material.color.set(hexColor);
  const finish = METAL_FINISHES[hexColor.toLowerCase()];
  if (finish) {
    material.metalness = finish.metalness;
    material.roughness = finish.roughness;
  }
}

/** Opacité du dégradé des verres foncés (via l'alpha des vertex colors) :
 * plus foncé en haut, moyenne ≈ 0.75. */
const DARK_LENS_ALPHA = { top: 0.9, bottom: 0.6 } as const;

/**
 * Verre : léger reflet (clearcoat + envMap) et très légère teinte même en
 * mode « clair », pour qu'on voie qu'il y a du verre. depthWrite=false : un
 * verre ne doit jamais masquer ce qui est derrière lui (la branche est déjà
 * masquée, ou non, par l'occluder de tête rendu avant).
 */
export function createLensMaterial(tint: LensTint, side: Side = FrontSide): MeshPhysicalMaterial {
  const dark = tint === "dark";
  return new MeshPhysicalMaterial({
    color: dark ? 0x1a1d22 : 0xd8ecf5,
    // Verres foncés : l'opacité vient du dégradé vertical (cf. addLensGradient).
    opacity: dark ? 1 : 0.15,
    transparent: true,
    depthWrite: false,
    metalness: 0,
    roughness: 0.05,
    clearcoat: 1,
    clearcoatRoughness: 0.05,
    envMapIntensity: 1,
    vertexColors: dark,
    side,
  });
}

/** Ajoute à la géométrie d'un verre un attribut `color` RGBA dont l'alpha
 * varie selon la hauteur (Y local), utilisé uniquement par le matériau foncé
 * (vertexColors=true) : les verres clairs l'ignorent. */
export function addLensGradient(geometry: BufferGeometry): void {
  if (geometry.getAttribute("color")) return;
  geometry.computeBoundingBox();
  const { min, max } = geometry.boundingBox!;
  const height = Math.max(max.y - min.y, 1e-9);
  const position = geometry.getAttribute("position");
  const colors = new Float32Array(position.count * 4);
  for (let i = 0; i < position.count; i++) {
    const t = (position.getY(i) - min.y) / height; // 0 = bas, 1 = haut
    colors.set([1, 1, 1, DARK_LENS_ALPHA.bottom + (DARK_LENS_ALPHA.top - DARK_LENS_ALPHA.bottom) * t], i * 4);
  }
  geometry.setAttribute("color", new BufferAttribute(colors, 4));
}
