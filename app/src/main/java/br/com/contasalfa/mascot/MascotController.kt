package br.com.contasalfa.mascot

enum class MascotExpression(val drawableName: String) {
    CONFIDENT("gojo_confiante"),
    SERIOUS("gojo_serio"),
    SIX_EYES("gojo_seis_olhos"),
    DISAPPOINTED("gojo_decepcionado"),
    HURT("gojo_machucado"),
}

data class MascotPresentation(val expression: MascotExpression, val message: String)
