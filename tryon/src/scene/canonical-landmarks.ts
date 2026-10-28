// Coordonnées FIXES (constantes) de quelques points du "canonical face model"
// officiel de MediaPipe (mediapipe/modules/face_geometry/data/canonical_face_model.obj).
// Ce modèle est le maillage de référence que la matrice de transformation
// faciale (facialTransformationMatrixes) projette dans l'espace caméra à
// chaque frame : en plaçant nos objets aux coordonnées de CE modèle (plutôt
// qu'à des offsets devinés à la main), ils restent exactement alignés sur le
// visage quels que soient la pose et les mouvements de tête.
//
// Unité : les coordonnées du modèle canonique sont dans la même unité que la
// translation de la matrice de transformation faciale (empiriquement proche
// du centimètre : un visage à ~30cm de la caméra donne une translation
// z ≈ -30). Notre géométrie procédurale (lentilles, branches...) est, elle,
// pensée en mètres. CANONICAL_UNIT_TO_METERS convertit donc les coordonnées
// canoniques en mètres pour pouvoir les utiliser directement dans le code
// des montures procédurales.
import { Vector3 } from "three";

export const CANONICAL_UNIT_TO_METERS = 0.01;

/** Points bruts du canonical face model (unité native MediaPipe, ≈ cm). */
export const CANONICAL_RAW = {
  /** Racine du nez, entre les yeux (nasion). */
  NOSE_BRIDGE_168: new Vector3(0, 3.271027, 5.236015),
  /** Coin externe œil gauche (image). */
  EYE_OUTER_33: new Vector3(-4.445859, 2.663991, 3.173422),
  /** Coin interne œil gauche (image). */
  EYE_INNER_133: new Vector3(-1.856432, 2.585245, 3.757904),
  /** Coin interne œil droit (image). */
  EYE_INNER_362: new Vector3(1.856432, 2.585245, 3.757904),
  /** Coin externe œil droit (image). */
  EYE_OUTER_263: new Vector3(4.445859, 2.663991, 3.173422),
  /** Tempe gauche. */
  TEMPLE_127: new Vector3(-7.743095, 2.364999, -2.005167),
  /** Tempe droite. */
  TEMPLE_356: new Vector3(7.743095, 2.364999, -2.005167),
} as const;

function midpoint(a: Vector3, b: Vector3): Vector3 {
  return a.clone().add(b).multiplyScalar(0.5);
}

/** Centre de l'œil gauche (moyenne coins interne/externe), coordonnées canoniques brutes. */
export const EYE_LEFT_CENTER_RAW = midpoint(
  CANONICAL_RAW.EYE_OUTER_33,
  CANONICAL_RAW.EYE_INNER_133
);
/** Centre de l'œil droit, coordonnées canoniques brutes. */
export const EYE_RIGHT_CENTER_RAW = midpoint(
  CANONICAL_RAW.EYE_INNER_362,
  CANONICAL_RAW.EYE_OUTER_263
);

/** Demi-distance pupillaire (écart entre centre d'un œil et l'axe central), en mètres. */
export const PUPIL_HALF_DISTANCE_METERS =
  EYE_RIGHT_CENTER_RAW.x * CANONICAL_UNIT_TO_METERS;

/** Largeur tempe à tempe (landmarks 127/356), en mètres — sert de référence
 * pour la mise à l'échelle Standard/Large de la monture (cf. spec produit). */
export const FACE_WIDTH_METERS =
  (CANONICAL_RAW.TEMPLE_356.x - CANONICAL_RAW.TEMPLE_127.x) * CANONICAL_UNIT_TO_METERS;

/** Décalage vertical (en mètres) entre le niveau des yeux et le pont du nez
 * (168) : les yeux sont plus bas que le nasion dans le modèle canonique. */
export const EYE_OFFSET_Y_METERS =
  (EYE_LEFT_CENTER_RAW.y - CANONICAL_RAW.NOSE_BRIDGE_168.y) * CANONICAL_UNIT_TO_METERS;

/** Décalage de profondeur (en mètres) entre les yeux et le pont du nez : les
 * yeux sont en retrait (le nez est le point le plus proéminent du visage). */
export const EYE_OFFSET_Z_METERS =
  (EYE_LEFT_CENTER_RAW.z - CANONICAL_RAW.NOSE_BRIDGE_168.z) * CANONICAL_UNIT_TO_METERS;

/** Décalage vers l'avant (+Z, vers la caméra/le visiteur) appliqué par défaut
 * au pivot de la monture pour qu'elle ne s'enfonce pas dans le nez (valeur
 * initiale du réglage "Ancrage Z", cf. ui/calibration-panel.ts). */
export const FORWARD_NUDGE_METERS = 0.01; // 1 cm
