"""
OptiTry — moteur de recommandation de montures selon la forme du visage.

Principe (règle du contraste, utilisée par les opticiens) :
la monture doit *compenser* la forme du visage, pas la répéter.
  - visage rond      → montures anguleuses
  - visage carré     → montures arrondies
  - visage long      → montures hautes / larges
  - visage cœur      → équilibrer le bas du visage
  - visage ovale     → presque tout convient

Le modèle renvoie des probabilités ; on combine les règles des classes
pondérées par leur probabilité, car un visage est souvent « entre deux » formes.
"""
from __future__ import annotations
import json

FACE_SHAPES = ["Heart", "Oblong", "Oval", "Round", "Square"]

# Formes de montures utilisées dans le catalogue OptiTry
FRAME_SHAPES = ["rectangle", "square", "round", "oval", "cat_eye", "aviator",
                "browline", "wayfarer", "geometric", "oversized", "rimless"]

# Score d'adéquation : 2 = idéal, 1 = convient, 0 = neutre, -2 = à éviter
RULES: dict[str, dict] = {
    "Round": {
        "fr": "Rond",
        "description": "Largeur et longueur proches, joues pleines, mâchoire douce.",
        "goal": "Structurer et allonger le visage avec des lignes droites.",
        "scores": {"rectangle": 2, "square": 2, "geometric": 2, "wayfarer": 2, "browline": 1,
                   "cat_eye": 1, "aviator": 0, "oversized": 0, "oval": -1, "rimless": -1, "round": -2},
        "tips": ["Monture plus large que haute", "Branches fixées haut pour allonger le visage",
                 "Éviter les petites montures rondes qui accentuent la rondeur"],
    },
    "Square": {
        "fr": "Carré",
        "description": "Front large, mâchoire marquée et anguleuse, largeur ≈ longueur.",
        "goal": "Adoucir les angles avec des courbes.",
        "scores": {"round": 2, "oval": 2, "cat_eye": 2, "aviator": 1, "rimless": 1, "browline": 0,
                   "oversized": 0, "wayfarer": -1, "geometric": -2, "rectangle": -2, "square": -2},
        "tips": ["Préférer les montures fines ou semi-cerclées", "Monture légèrement plus large que les pommettes",
                 "Éviter les formes très anguleuses qui durcissent les traits"],
    },
    "Oval": {
        "fr": "Ovale",
        "description": "Visage plus long que large, pommettes légèrement saillantes, menton arrondi.",
        "goal": "Conserver l'équilibre naturel : presque toutes les formes conviennent.",
        "scores": {"rectangle": 2, "square": 2, "wayfarer": 2, "aviator": 2, "geometric": 1, "cat_eye": 1,
                   "browline": 1, "round": 1, "oval": 1, "rimless": 1, "oversized": 0},
        "tips": ["Choisir une monture aussi large que la partie la plus large du visage",
                 "Éviter les montures trop grandes qui cassent les proportions"],
    },
    "Heart": {
        "fr": "Cœur",
        "description": "Front et pommettes larges, menton fin et pointu.",
        "goal": "Réduire la largeur du haut du visage et équilibrer le bas.",
        "scores": {"aviator": 2, "round": 2, "oval": 2, "rimless": 2, "wayfarer": 1, "rectangle": 1,
                   "square": 0, "oversized": -1, "geometric": -1, "browline": -2, "cat_eye": -2},
        "tips": ["Montures plus larges en bas qu'en haut", "Couleurs claires ou montures fines",
                 "Éviter les montures chargées en haut (browline, cat-eye, décorations)"],
    },
    "Oblong": {
        "fr": "Allongé",
        "description": "Visage nettement plus long que large, front, pommettes et mâchoire de largeurs proches.",
        "goal": "Raccourcir visuellement le visage et ajouter de la largeur.",
        "scores": {"oversized": 2, "square": 2, "browline": 2, "aviator": 1, "wayfarer": 1, "round": 1,
                   "geometric": 1, "rectangle": 0, "cat_eye": 0, "oval": -1, "rimless": -2},
        "tips": ["Montures hautes (verres profonds) et larges", "Branches épaisses ou décorées pour élargir",
                 "Éviter les petites montures étroites et le sans-monture"],
    },
}


def frame_scores(probs: dict[str, float]) -> dict[str, float]:
    """Score de chaque forme de monture, pondéré par les probabilités du modèle."""
    total = sum(probs.get(s, 0.0) for s in FACE_SHAPES) or 1.0
    return {f: round(sum(probs.get(s, 0.0) / total * RULES[s]["scores"].get(f, 0) for s in FACE_SHAPES), 3)
            for f in FRAME_SHAPES}


def recommend_from_probs(probs: dict[str, float], catalog: list[dict] | None = None,
                         top_k: int = 10, min_confidence: float = 0.45) -> dict:
    """
    probs   : {"Heart": 0.1, "Oblong": 0.05, ...} — sortie softmax du modèle
    catalog : liste de montures, ex. {"id": 12, "name": "...", "shape": "round", "boutique_id": 3, ...}
    Retour  : forme principale (+ secondaire si incertaine), formes de montures conseillées/à éviter,
              montures du catalogue triées.
    """
    ranked = sorted(probs.items(), key=lambda kv: kv[1], reverse=True)
    (main, p1), (second, p2) = ranked[0], ranked[1]
    mixed = p1 < min_confidence or (p1 - p2) < 0.15

    scores = frame_scores(probs)
    ordered = sorted(scores.items(), key=lambda kv: kv[1], reverse=True)
    recommended = [f for f, s in ordered if s >= 1.0] or [f for f, _ in ordered[:3]]
    avoid = [f for f, s in ordered if s <= -0.75]

    adj = {"Round": "ronde", "Square": "carrée", "Oval": "ovale", "Heart": "en cœur", "Oblong": "allongée"}
    if mixed:
        summary = (f"Votre visage est entre {RULES[main]['fr'].lower()} ({p1:.0%}) et "
                   f"{RULES[second]['fr'].lower()} ({p2:.0%}).")
    else:
        summary = f"Votre visage est de forme {adj[main]} ({p1:.0%})."

    result = {
        "face_shape": main, "face_shape_fr": RULES[main]["fr"], "confidence": round(p1, 3),
        "secondary_shape": second if mixed else None,
        "is_mixed": mixed, "summary": summary,
        "description": RULES[main]["description"], "goal": RULES[main]["goal"],
        "tips": RULES[main]["tips"],
        "recommended_shapes": recommended, "avoid_shapes": avoid, "frame_scores": scores,
    }

    if catalog is not None:
        scored = []
        for frame in catalog:
            s = scores.get(str(frame.get("shape", "")).lower())
            if s is None:
                continue
            scored.append({**frame, "match_score": s,
                           "match_label": "Idéal" if s >= 1.5 else "Recommandé" if s >= 1 else
                                          "Possible" if s >= 0 else "Déconseillé"})
        scored.sort(key=lambda fr: fr["match_score"], reverse=True)
        result["frames"] = [f for f in scored if f["match_score"] >= 0][:top_k]
    return result


def export_rules_json(path: str = "face_shape_rules.json") -> None:
    """Exporte les règles pour les utiliser directement dans l'app (Dart/Kotlin/JS)."""
    with open(path, "w", encoding="utf-8") as f:
        json.dump({"face_shapes": FACE_SHAPES, "frame_shapes": FRAME_SHAPES, "rules": RULES},
                  f, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    catalog = [
        {"id": 1, "name": "Wayfarer acétate noir", "shape": "wayfarer"},
        {"id": 2, "name": "Monture ronde dorée", "shape": "round"},
        {"id": 3, "name": "Rectangle acétate écaille", "shape": "rectangle"},
        {"id": 4, "name": "Aviateur métal", "shape": "aviator"},
        {"id": 5, "name": "Cat-eye rouge", "shape": "cat_eye"},
        {"id": 6, "name": "Sans monture titane", "shape": "rimless"},
    ]
    for probs in [{"Heart": .03, "Oblong": .02, "Oval": .10, "Round": .80, "Square": .05},
                  {"Heart": .05, "Oblong": .05, "Oval": .42, "Round": .38, "Square": .10}]:
        r = recommend_from_probs(probs, catalog)
        print(r["summary"], "| conseillé:", r["recommended_shapes"], "| éviter:", r["avoid_shapes"])
        for fr in r["frames"]:
            print(f"   {fr['match_score']:+.2f}  {fr['match_label']:11s} {fr['name']}")
    export_rules_json()