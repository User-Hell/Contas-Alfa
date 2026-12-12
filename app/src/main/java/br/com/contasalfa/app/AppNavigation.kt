package br.com.contasalfa.app

import androidx.compose.foundation.BorderStroke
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
    HOME("home", "Início", Icons.Outlined.Home),
    EXTRACT("transactions", "Extrato", Icons.Outlined.List),
    SHOPPING("lists", "Listas", Icons.Outlined.ShoppingCart),
    PLANNING("planning", "Planejar", Icons.Outlined.DateRange),
    ANALYSIS(OVERVIEW_ROUTE, "Análises", Icons.Outlined.List);

    companion object {
        fun fromRoute(route: String?): AppTab = when (route) {
            OVERVIEW_ROUTE, HISTORY_ROUTE, CALENDAR_ROUTE, EXTRACT_DETAIL_ROUTE, GENERAL_SIMULATOR_ROUTE -> EXTRACT
            PLAN_EDITOR_ROUTE, PLAN_LIMITS_ROUTE, PLAN_RECORDS_ROUTE, "financial-goals", "emergency-reserve", "goal-details/{id}", "fixed-center" -> PLANNING
            else -> entries.firstOrNull { it.route == route } ?: HOME
        }
    }
}

internal const val OVERVIEW_ROUTE = "monthly-overview"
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
    Surface(
        modifier = Modifier.fillMaxWidth().then(if (preview) Modifier else Modifier.navigationBarsPadding())
            .padding(horizontal = if (options.floating) AlfaTokens.ScreenPadding else 0.dp, vertical = if (options.floating) 6.dp else 0.dp),
        shape = RoundedCornerShape(if (options.floating) 22.dp else 0.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(.5.dp, colors.outlineVariant),
        shadowElevation = if (options.floating) 3.dp else 0.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.tabs.forEach { tab ->
                val selected = tab == active
                val tint = if (selected) colors.primary else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .then(if (preview) Modifier else Modifier.testTag("tab-${tab.route}"))
                        .semantics { contentDescription = tab.label }
                        .selectable(selected, enabled = !preview, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(horizontal = 1.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (tab == AppTab.ANALYSIS) {
                        Canvas(Modifier.size(26.dp)) {
                            listOf(.38f, .64f, .49f).forEachIndexed { index, height ->
                                val x = size.width * (.23f + .27f * index)
                                val bottom = size.height * .78f
                                drawLine(tint, Offset(x, bottom), Offset(x, bottom - size.height * height),
                                    strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            }
                        }
                    } else {
                        Icon(tab.icon, null, Modifier.size(26.dp), tint = tint)
                    }
                    if (options.labels) Text(tab.label, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall, color = tint,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        letterSpacing = 0.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal)
                }
            }
        }
    }
}

internal const val GENERAL_SIMULATOR_ROUTE = "general-simulator"
