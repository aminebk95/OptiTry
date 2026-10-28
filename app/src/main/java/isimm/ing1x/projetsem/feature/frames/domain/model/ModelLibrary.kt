package isimm.ing1x.projetsem.feature.frames.domain.model

/** Modèle 3D prêt à l'emploi de la bibliothèque du module tryon. */
data class LibraryModel(
    val id: String,
    val label: String,
    val shape: FrameShape,
    /** true : fichier .glb ; false : monture générée en Three.js (procédurale). */
    val isGlb: Boolean,
)

/**
 * Bibliothèque de modèles 3D : reflet de tryon/public/demo/catalog.json.
 * Les ids doivent rester identiques à ceux du catalogue (le try-on les
 * charge par cet id). Les montures procédurales se recolorent ; les .glb
 * gardent leurs couleurs d'origine.
 */
object ModelLibrary {
    val models = listOf(
        LibraryModel("wayfarer-demo", "Wayfarer classique", FrameShape.WAYFARER, isGlb = false),
        LibraryModel("round-demo", "Ronde vintage", FrameShape.RONDE, isGlb = false),
        LibraryModel("aviator-demo", "Aviateur", FrameShape.AVIATEUR, isGlb = false),
        LibraryModel("aviator-glb", "Aviateur métal (3D réaliste)", FrameShape.AVIATEUR, isGlb = true),
        LibraryModel("titanium-glb", "Titane ronde (3D réaliste)", FrameShape.RONDE, isGlb = true),
        LibraryModel("black-glb", "Noire épaisse (3D réaliste)", FrameShape.WAYFARER, isGlb = true),
    )

    fun find(id: String?): LibraryModel? = models.firstOrNull { it.id == id }

    /** Modèle le plus proche d'une forme (proposé en premier). */
    fun suggestedFor(shape: FrameShape?): LibraryModel? = when (shape) {
        FrameShape.RONDE, FrameShape.OVALE -> find("round-demo")
        FrameShape.AVIATEUR -> find("aviator-demo")
        null -> null
        else -> find("wayfarer-demo")
    }
}
