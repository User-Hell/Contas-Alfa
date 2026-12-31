package br.com.contasalfa.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.contasalfa.feature.PLAN_EDITOR_ROUTE
import br.com.contasalfa.feature.PLAN_LIMITS_ROUTE
import br.com.contasalfa.feature.PLAN_RECORDS_ROUTE

internal enum class AppTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Início", ArcanumLineIcons.Home),
    EXTRACT("transactions", "Extrato", ArcanumLineIcons.List),
    SHOPPING("lists", "Compras", ArcanumLineIcons.Cart),
    PLANNING("planning", "Planejar", ArcanumLineIcons.Target),
    ANALYSIS(OVERVIEW_ROUTE, "Análises", ArcanumLineIcons.Chart);

    companion object {
        fun fromRoute(route: String?): AppTab = when (route) {
            SPENDING_ANALYSIS_ROUTE -> ANALYSIS
            br.com.contasalfa.feature.SUBSCRIPTIONS_ROUTE, br.com.contasalfa.feature.FIXED_HISTORY_ROUTE -> PLANNING
            "acquisition-history" -> SHOPPING
            OVERVIEW_ROUTE, DIAGNOSTICS_ROUTE, HISTORY_ROUTE, CALENDAR_ROUTE, EXTRACT_DETAIL_ROUTE, GENERAL_SIMULATOR_ROUTE -> EXTRACT
            PLAN_EDITOR_ROUTE, PLAN_LIMITS_ROUTE, PLAN_RECORDS_ROUTE, "financial-goals", "emergency-reserve", "goal-details/{id}", "fixed-center" -> PLANNING
            else -> entries.firstOrNull { it.route == route } ?: HOME
        }
    }
}

internal const val SPENDING_ANALYSIS_ROUTE = "spending-analysis"
internal const val OVERVIEW_ROUTE = "monthly-overview"
internal const val DIAGNOSTICS_ROUTE = "monthly-diagnostics"
internal const val EXTRACT_DETAIL_ROUTE = "transaction-detail-list"
internal const val HISTORY_ROUTE = "history"
internal const val CALENDAR_ROUTE = "calendar"
internal const val CARDS_ROUTE = "cards"
internal const val SETTINGS_ROUTE = "settings"

internal data class NavigationOptions(
    val tabs: List<AppTab> = AppTab.entries.toList(),
    val floating: Boolean = true,
    val labels: Boolean = true,
) {
    init { require(tabs.size in 3..5 && AppTab.HOME in tabs && tabs.distinct().size == tabs.size) }

    fun encode() = listOf(floating.toString(), labels.toString(), tabs.joinToString(",") { it.name }).joinToString("|")
    companion object {
        fun decode(raw: String): NavigationOptions? = runCatching {
            val parts = raw.split('|')
            require(parts.size == 3)
            NavigationOptions(parts[2].split(',').map(AppTab::valueOf), parts[0].toBooleanStrict(), parts[1].toBooleanStrict())
        }.getOrNull()
    }
}

@Composable
internal fun AppBottomBar(active: AppTab, options: NavigationOptions, preview: Boolean = false, onSelect: (AppTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val swatch = LocalReferenceSwatch.current
    val day = swatch != null && !LocalAlfaDark.current
    val bar = if (day) colors.surface else swatch?.night ?: colors.background
    val activeFill = if (day) colors.primary else swatch?.signal ?: colors.primary
    // The shopping frame reserves its own bottom rail even in floating mode.
    val shopping = active == AppTab.SHOPPING && !preview
    val floating = options.floating && !shopping
    Surface(
        modifier = Modifier.fillMaxWidth().then(if (preview) Modifier else Modifier.navigationBarsPadding())
            .then(if (floating) Modifier.padding(start = 14.dp, end = 14.dp, bottom = 6.dp) else Modifier),
        shape = if (floating) RoundedCornerShape(18.dp) else RoundedCornerShape(0.dp),
        color = bar,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = if (day && floating) 6.dp else 0.dp,
    ) {
        val narrow=br.com.contasalfa.feature.compactTextSpace()
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (shopping) 62.dp else 66.dp)
                .then(when {
                    shopping -> Modifier.padding(horizontal = if (options.floating) 6.dp else 10.dp, vertical = 4.dp)
                    floating -> Modifier.padding(6.dp)
                    else -> Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 12.dp)
                }).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.tabs.forEach { tab ->
                val selected = tab == active
                val tint = if (selected) activeFill else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(18.dp))

                        .then(if (preview) Modifier else Modifier.testTag("tab-${tab.route}"))
                        .semantics { contentDescription = tab.label }
                        .selectable(selected, enabled = !preview, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(42.dp, 28.dp).background(
                            if (selected) activeFill else androidx.compose.ui.graphics.Color.Transparent,
                            RoundedCornerShape(12.dp)
                        ), contentAlignment = Alignment.Center
                    ) {
                        Icon(tab.icon, null, Modifier.size(20.dp),
                            tint = if (selected) readableOn(activeFill) else tint)
                    }
                    if (options.labels) Text(if (narrow) when (tab) {
                        AppTab.SHOPPING -> "Lista"
                        AppTab.PLANNING -> "Plano"
                        AppTab.ANALYSIS -> "Dados"
                        else -> tab.label
                    } else tab.label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall, color = tint,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontSize = 11.sp, letterSpacing = 0.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        fontWeight = FontWeight(if (selected) 600 else 500))
                }
            }
        }
    }
}

internal const val GENERAL_SIMULATOR_ROUTE = "general-simulator"


// Each nested destination owns its own token, including during navigation transitions.
internal val LocalHiddenTabs = androidx.compose.runtime.staticCompositionLocalOf<MutableList<Any>?> { null }

@Composable
internal fun HideTabsOnDetail(hidden: Boolean) {
    val owners = LocalHiddenTabs.current ?: return
    if (hidden) androidx.compose.runtime.DisposableEffect(owners) {
        val token = Any()
        owners.add(token)
        onDispose { owners.remove(token) }
    }
}
