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

internal enum class AppTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Início", Icons.Outlined.Home),
    EXTRACT("transactions", "Extrato", Icons.Outlined.List),
    SHOPPING("lists", "Listas", Icons.Outlined.ShoppingCart),
    PLANNING("planning", "Planejar", Icons.Outlined.DateRange);

    companion object {
        fun fromRoute(route: String?): AppTab = when (route) {
            OVERVIEW_ROUTE, HISTORY_ROUTE, CALENDAR_ROUTE, EXTRACT_DETAIL_ROUTE, GENERAL_SIMULATOR_ROUTE -> EXTRACT
            "financial-goals", "emergency-reserve" -> PLANNING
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

@Composable
internal fun AppBottomBar(active: AppTab, onSelect: (AppTab) -> Unit, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(27.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 6.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                if (tab == AppTab.SHOPPING) {
                    Box(Modifier.weight(.88f), contentAlignment = Alignment.Center) {
                        FilledIconButton(
                            onClick = onAdd,
                            modifier = Modifier.size(48.dp).testTag("add-transaction"),
                            shape = RoundedCornerShape(17.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = colors.primary, contentColor = colors.onPrimary,
                            ),
                        ) {
                            Icon(Icons.Filled.Add, "Novo lançamento", Modifier.size(25.dp))
                        }
                    }
                }
                NavigationBarItem(
                    selected = tab == active,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.testTag("tab-${tab.route}"),
                    icon = { Icon(tab.icon, null, Modifier.size(21.dp)) },
                    label = {
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                            fontWeight = if (tab == active) FontWeight.Bold else FontWeight.Medium)
                    },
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
