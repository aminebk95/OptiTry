package isimm.ing1x.projetsem.feature.faceshape.domain.model

/**
 * Conseil d'opticien affiché avec le résultat de l'analyse (même logique que
 * la table face_frame_match : contraster la monture avec le visage).
 */
object FaceShapeAdvice {
    fun of(shape: FaceShape): String = when (shape) {
        FaceShape.OVALE ->
            "Proportions équilibrées : la plupart des montures vous vont. Évitez seulement les montures trop larges pour votre visage."
        FaceShape.RONDE ->
            "Des montures anguleuses (rectangulaires, carrées, wayfarer) structurent et affinent le visage."
        FaceShape.CARREE ->
            "Des montures arrondies (rondes, ovales, aviateur) adoucissent une mâchoire marquée."
        FaceShape.RECTANGULAIRE ->
            "Des montures hautes (aviateur, rondes, wayfarer) raccourcissent visuellement un visage long."
        FaceShape.COEUR ->
            "Des montures légères en haut et arrondies en bas (ovales, rondes, aviateur) équilibrent un front large."
        FaceShape.DIAMANT ->
            "Des montures papillon ou ovales mettent les yeux en valeur et adoucissent des pommettes larges."
    }
}
