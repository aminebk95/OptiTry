// Export du modèle généré : .glb (GLTFExporter, binaire) + miniature PNG.
import {
  AmbientLight,
  Box3,
  DirectionalLight,
  PerspectiveCamera,
  PMREMGenerator,
  Scene,
  Vector3,
  WebGLRenderer,
  type Object3D,
} from "three";
import { GLTFExporter } from "three/examples/jsm/exporters/GLTFExporter.js";
import { RoomEnvironment } from "three/examples/jsm/environments/RoomEnvironment.js";

export async function exportGlb(root: Object3D): Promise<Blob> {
  const result = await new GLTFExporter().parseAsync(root, { binary: true });
  return new Blob([result as ArrayBuffer], { type: "model/gltf-binary" });
}

/** Vue 3/4 face sur fond transparent, cadrée sur la face avant. */
export function renderThumbnail(root: Object3D, width = 512, height = 320): Promise<Blob> {
  const renderer = new WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
  renderer.setSize(width, height, false);
  const scene = new Scene();
  const pmrem = new PMREMGenerator(renderer);
  scene.environment = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;
  scene.add(new AmbientLight(0xffffff, 0.6));
  const light = new DirectionalLight(0xffffff, 1.2);
  light.position.set(0.3, 0.5, 1);
  scene.add(light);

  const clone = root.clone();
  scene.add(clone);
  const box = new Box3().setFromObject(clone);
  const center = box.getCenter(new Vector3());
  const frontWidth = box.max.x - box.min.x;
  const camera = new PerspectiveCamera(30, width / height, 0.01, 10);
  const dist = (frontWidth * 0.62) / Math.tan((camera.fov * Math.PI) / 360) / camera.aspect;
  camera.position.set(center.x + dist * 0.45, center.y + dist * 0.12, box.max.z + dist * 0.9);
  camera.lookAt(center.x, center.y, box.max.z - 0.02);
  renderer.render(scene, camera);

  return new Promise((resolve, reject) => {
    renderer.domElement.toBlob((blob) => {
      pmrem.dispose();
      renderer.dispose();
      if (blob) resolve(blob);
      else reject(new Error("Miniature : échec toBlob"));
    }, "image/png");
  });
}

export function downloadBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
