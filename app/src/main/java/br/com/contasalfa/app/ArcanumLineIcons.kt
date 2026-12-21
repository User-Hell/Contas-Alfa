package br.com.contasalfa.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal object ArcanumLineIcons {
    val Mark = icon("Arcanum", "M12 3l2.5 6.5L21 12l-6.5 2.5L12 21l-2.5-6.5L3 12l6.5-2.5z")
    val Home = icon("Home", "M4 11l8-7 8 7M6 9.500V19a1 1 0 0 0 1 1h10a1 1 0 0 0 1 -1V9.500M10 20v-5h4v5")
    val List = icon("List", "M8 7h12M8 12h12M8 17h12M4 7h.01M4 12h.01M4 17h.01")
    val Target = icon("Target", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0 -18zM12 7a5 5 0 1 0 0 10 5 5 0 0 0 0 -10zM12 11.200a.8 .8 0 1 0 0 1.600 .8 .8 0 0 0 0 -1.600z")
    val Cart = icon("Cart", "M3 4h2.500l2.200 11h10.600L20.500 7H6.500M9.500 18.800a1.200 1.200 0 1 0 0 2.400 1.200 1.200 0 0 0 0 -2.400zM17 18.800a1.200 1.200 0 1 0 0 2.400 1.200 1.200 0 0 0 0 -2.400z")
    val Card = icon("Card", "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2H5a2 2 0 0 1 -2 -2V7a2 2 0 0 1 2 -2zM3 10h18M7 15h3")
    val Repeat = icon("Repeat", "M17 3l3 3-3 3M4 11v-1a4 4 0 0 1 4 -4h12M7 21l-3-3 3-3M20 13v1a4 4 0 0 1 -4 4H4")
    val Gauge = icon("Gauge", "M4 17a8 8 0 1 1 16 0M12 17l3.500-4.500M4 17h2M18 17h2")
    val Shield = icon("Shield", "M12 3l7 3v5.500c0 4.200-3 7.200-7 8.500-4-1.300-7-4.300-7-8.500V6zM9 12l2 2 4-4")
    val Chart = icon("Chart", "M4 13h3v7H4zM10.500 5h3v15h-3zM17 9h3v11h-3z")
    val Calendar = icon("Calendar", "M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2H6a2 2 0 0 1 -2 -2V6a2 2 0 0 1 2 -2zM4 9h16M8 2.500v3M16 2.500v3")
    val Trend = icon("Trend", "M3 17l6-6 4 4 7-8M15 7h5v5")
    val Swap = icon("Swap", "M4 8h15m-4-4 4 4-4 4M20 16H5m4-4-4 4 4 4")
    val Sliders = icon("Sliders", "M4 7h8.500M17.500 7H20M4 17h2.500M11.500 17H20M15 4.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0 -5zM9 14.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0 -5z")
    val Diagnostic = icon("Diagnostic", "M3 12h4l2.500-6 4 12 2.500-6H21")
    val Settings = icon("Settings", "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0 -6zM12 3l1.200 2.200 2.500.600 2.100-1.400 1.800 1.800-1.400 2.100.600 2.500L21 12l-2.200 1.200-.600 2.500 1.400 2.100-1.800 1.800-2.100-1.400-2.500.600L12 21l-1.200-2.200-2.500-.600-2.100 1.400-1.800-1.800 1.400-2.100-.600-2.500L3 12l2.200-1.200.600-2.500-1.400-2.100 1.800-1.800 2.100 1.400 2.500-.600z")
    val Edit = icon("Edit", "M14 6l4 4M4 20l5-1L21 7l-4-4L5 15l-1 5z")
    val Trash = icon("Trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6")
    val Plus = icon("Plus", "M12 5v14M5 12h14")
    val Minus = icon("Minus", "M5 12h14")
    val Check = icon("Check", "M5 12.500l4.500 4.500L19 7.500")
    val Close = icon("Close", "M6 6l12 12M18 6L6 18")
    val Back = icon("Back", "M19 12H5M11 6l-6 6 6 6")
    val ChevronRight = icon("ChevronRight", "M9 5l7 7-7 7")
    val Erase = icon("Erase", "M10 5h11v14H10l-7-7zM12 9l6 6m0-6-6 6")
    val Menu = icon("Menu", "M4 7h16M4 12h16M4 17h10")
    val Cash = icon("Cash", "M3 7h18v10H3zM12 9.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0 -5zM6.500 12h.01M17.500 12h.01")

    private val food = icon("Food", "M6 3v6a2 2 0 0 0 4 0V3M8 11v10M17 21V3c-2.500 1.500-3.500 4-3.500 7H17")
    private val bus = icon("Bus", "M7 4h10a2 2 0 0 1 2 2v10a1 1 0 0 1 -1 1H6a1 1 0 0 1 -1 -1V6a2 2 0 0 1 2 -2zM5 11h14M7 17v3M17 17v3M8.500 14h.01M15.500 14h.01")
    private val heart = icon("Heart", "M12 20s-7.500-4.500-7.500-10.200A4.300 4.300 0 0 1 12 7.500a4.300 4.300 0 0 1 7.500 2.300C19.500 15.500 12 20 12 20z")
    private val game = icon("Game", "M7 8h10a4 4 0 0 1 4 4v2.500a2.500 2.500 0 0 1 -4.300 1.700L15 15H9l-1.700 1.200A2.500 2.500 0 0 1 3 14.500V12a4 4 0 0 1 4 -4zM8 10.500v3M6.500 12h3M16 11.500h.01M18 13.500h.01")

    fun category(symbol: br.com.contasalfa.data.LimitIcon) = when (symbol) {
        br.com.contasalfa.data.LimitIcon.GENERAL -> List
        br.com.contasalfa.data.LimitIcon.GROCERIES -> food
        br.com.contasalfa.data.LimitIcon.DELIVERY -> Repeat
        br.com.contasalfa.data.LimitIcon.TRANSPORT -> bus
        br.com.contasalfa.data.LimitIcon.LEISURE -> game
        br.com.contasalfa.data.LimitIcon.HEALTH -> heart
    }

    private fun icon(name: String, svg: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = PathParser().parsePathString(svg).toNodes(),
            stroke = Brush.verticalGradient(listOf(Color(0xFFF5F5F8), Color(0xFFC2C5D0)), startY = 3f, endY = 21f),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
