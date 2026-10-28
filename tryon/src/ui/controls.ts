// Construit et branche les contrôles de l'interface try-on : pastilles de
// couleur, bouton verres clairs/foncés, sélecteur de taille, capture, partage.
import type { GlassesSize, LensTint } from "../bridge";
import { METAL_FINISHES } from "../scene/materials";

export interface ControlsCallbacks {
  onColorSelect: (hexColor: string) => void;
  onLensToggle: (tint: LensTint) => void;
  onSizeChange: (size: GlassesSize) => void;
  onCapture: () => void;
  onShare: () => void;
}

export interface ControlsRefs {
  colorSwatches: HTMLElement;
  lensToggleBtn: HTMLButtonElement;
  sizeSelect: HTMLSelectElement;
  captureBtn: HTMLButtonElement;
  shareBtn: HTMLButtonElement;
}

let currentLensTint: LensTint = "dark";

export function renderColorSwatches(container: HTMLElement, colors: string[]): void {
  container.innerHTML = "";
  colors.forEach((hex, i) => {
    const btn = document.createElement("button");
    btn.className = "swatch";
    btn.style.backgroundColor = hex;
    btn.dataset.color = hex;
    const label = METAL_FINISHES[hex.toLowerCase()]?.label ?? `Couleur ${hex}`;
    btn.setAttribute("aria-label", label);
    btn.title = label;
    if (i === 0) btn.classList.add("active");
    container.appendChild(btn);
  });
}

export function setupControls(refs: ControlsRefs, callbacks: ControlsCallbacks): void {
  refs.colorSwatches.addEventListener("click", (e) => {
    const target = e.target as HTMLElement;
    if (!target.classList.contains("swatch")) return;
    refs.colorSwatches.querySelectorAll(".swatch").forEach((el) => el.classList.remove("active"));
    target.classList.add("active");
    callbacks.onColorSelect(target.dataset.color!);
  });

  refs.lensToggleBtn.addEventListener("click", () => {
    currentLensTint = currentLensTint === "dark" ? "clear" : "dark";
    refs.lensToggleBtn.textContent = currentLensTint === "dark" ? "Verres clairs" : "Verres foncés";
    callbacks.onLensToggle(currentLensTint);
  });

  refs.sizeSelect.addEventListener("change", () => {
    callbacks.onSizeChange(refs.sizeSelect.value as GlassesSize);
  });

  refs.captureBtn.addEventListener("click", () => callbacks.onCapture());
  refs.shareBtn.addEventListener("click", () => callbacks.onShare());
}
