package br.com.contasalfa.data

internal enum class HomeModule(val label: String) {
    OVERVIEW("Visão do mês"), INVOICE("Fatura e indicadores"), LIMITS("Limites do mês"),
    DUE("Próximos vencimentos"), AGENDA("Agenda"), METRICS("Indicadores da agenda"), RECENT("Recentes"),
}

internal val HomeLayout.originalModules: List<HomeModule> get() = when (this) {
    HomeLayout.ESSENTIAL -> listOf(HomeModule.OVERVIEW, HomeModule.DUE)
    HomeLayout.BENTO -> listOf(HomeModule.INVOICE, HomeModule.LIMITS, HomeModule.DUE)
    HomeLayout.AGENDA -> listOf(HomeModule.AGENDA, HomeModule.METRICS)
    HomeLayout.ANALYTICAL -> listOf(HomeModule.INVOICE, HomeModule.LIMITS, HomeModule.AGENDA, HomeModule.RECENT)
}

internal val HomeLayout.modulesKey get() = "home_modules_" + name.lowercase()

internal fun decodeHomeModules(raw: String): List<HomeModule>? {
    if (raw.isEmpty()) return emptyList()
    val modules = raw.split(',').map { id -> HomeModule.entries.firstOrNull { it.name == id } ?: return null }
    return modules.takeIf { it.distinct().size == it.size }
}

internal enum class HomeDensity(val label: String) { COMPACT("Compacta"), BALANCED("Equilibrada"), SPACIOUS("Espaçosa") }
internal enum class HomeLimitStyle(val label: String) { RINGS("Anéis"), BARS("Barras"), SEGMENTS("Segmentado"), COMPACT("Compacto") }
internal val HomeModule.canUseHalfWidth get() = this == HomeModule.DUE || this == HomeModule.RECENT

internal data class HomeDisplay(
    val density: HomeDensity = HomeDensity.BALANCED,
    val limits: HomeLimitStyle = HomeLimitStyle.RINGS,
    val halfWidth: Set<HomeModule> = emptySet(),
) {
    fun encode() = "${density.name}|${limits.name}|" + HomeModule.entries.filter { it in halfWidth }.joinToString(",") { it.name }
}

internal val HomeLayout.displayKey get() = "home_display_" + name.lowercase()

internal val HomeLayout.originalDisplay get() = HomeDisplay(limits = when (this) {
    HomeLayout.ANALYTICAL -> HomeLimitStyle.BARS
    HomeLayout.AGENDA -> HomeLimitStyle.COMPACT
    else -> HomeLimitStyle.RINGS
})

internal fun decodeHomeDisplay(raw: String): HomeDisplay? = runCatching {
    val parts = raw.split('|')
    require(parts.size == 3)
    val half = requireNotNull(decodeHomeModules(parts[2]))
    require(half.all { it.canUseHalfWidth })
    HomeDisplay(HomeDensity.valueOf(parts[0]), HomeLimitStyle.valueOf(parts[1]), half.toSet())
}.getOrNull()
