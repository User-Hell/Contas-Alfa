package br.com.contasalfa.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.contasalfa.feature.PLAN_EDITOR_ROUTE
import br.com.contasalfa.feature.PLAN_LIMITS_ROUTE

internal enum class AppTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Início", Icons.Outlined.Home),
    EXTRACT("transactions", "Extrato", Icons.Outlined.List),
    SHOPPING("lists", "Listas", Icons.Outlined.ShoppingCart),
    PLANNING("planning", "Planejar", Icons.Outlined.DateRange),
    ANALYSIS(OVERVIEW_ROUTE, "Análises", Icons.Outlined.List);

    companion object {
        fun fromRoute(route: String?): AppTab = when (route) {
            OVERVIEW_ROUTE, HISTORY_ROUTE, CALENDAR_ROUTE, EXTRACT_DETAIL_ROUTE, GENERAL_SIMULATOR_ROUTE -> EXTRACT
            PLAN_EDITOR_ROUTE, PLAN_LIMITS_ROUTE, "financial-goals", "emergency-reserve", "goal-details/{id}", "fixed-center" -> PLANNING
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
    val tabs: List<AppTab> = listOf(AppTab.HOME, AppTab.EXTRACT, AppTab.SHOPPING, AppTab.PLANNING),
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
            .padding(horizontal = if (options.floating) 12.dp else 0.dp, vertical = if (options.floating) 6.dp else 0.dp),
        shape = RoundedCornerShape(if (options.floating) 27.dp else 0.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 6.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.tabs.forEach { tab ->
                NavigationBarItem(
                    selected = tab == active,
                    onClick = { onSelect(tab) },
                    enabled = !preview,
                    modifier = if (preview) Modifier else Modifier.testTag("tab-${tab.route}"),
                    icon = { Icon(tab.icon, if (options.labels) null else tab.label, Modifier.size(21.dp)) },
                    label = if (options.labels) ({
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontWeight = if (tab == active) FontWeight.Bold else FontWeight.Medium)
                    }) else null,
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = colors.primaryContainer,
                        selectedIconColor = colors.onPrimaryContainer,
                        selectedTextColor = colors.onSurface,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

internal const val GENERAL_SIMULATOR_ROUTE = "general-simulator"
