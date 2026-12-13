package br.com.contasalfa.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal object ArcanumLineIcons {
    val Home = icon("Home", "M4 11l8-7 8 7M6 10v10h12V10")
    val List = icon("List", "M8 6h12M8 12h12M8 18h12M4 6h.1M4 12h.1M4 18h.1")
    val Target = icon("Target", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10M12 12h.1")
    val Cart = icon("Cart", "M3 4h3l2 11h10l2-8H7M9 20h.1M17 20h.1")
    val Card = icon("Card", "M3 6h18v12H3zM3 10h18M6 15h4")
    val Repeat = icon("Repeat", "M4 8h15l-3-3M20 16H5l3 3")
    val Gauge = icon("Gauge", "M5 18a8 8 0 1 1 14 0M12 14l4-4")
    val Shield = icon("Shield", "M12 3l8 3v6c0 5-4 8-8 9-4-1-8-4-8-9V6z")
    val Chart = icon("Chart", "M4 20h16M7 16v-4M12 16V5M17 16V9")
    val Calendar = icon("Calendar", "M4 6h16v14H4zM4 10h16M8 3v5M16 3v5")
    val Trend = icon("Trend", "M4 17l6-6 4 4 6-8M15 7h5v5")
    val Swap = icon("Swap", "M4 8h15m-4-4 4 4-4 4M20 16H5m4-4-4 4 4 4")
    val Diagnostic = icon("Diagnostic", "M3 12h4l3-6 4 12 3-6h4")
    val Settings = icon("Settings", "M4 7h16M4 17h16M8 4v6M16 14v6")
    val Trash = icon("Trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 10v6M14 10v6")
    val Plus = icon("Plus", "M12 5v14M5 12h14")
    val Minus = icon("Minus", "M5 12h14")
    val Check = icon("Check", "M5 12l4 4L19 6")
    val Close = icon("Close", "M6 6l12 12M6 18L18 6")
    val Back = icon("Back", "M14 5l-7 7 7 7")
    val Menu = icon("Menu", "M4 6h16M4 12h16M4 18h16")
    val Cash = icon("Cash", "M3 7h18v10H3zM9 12a3 3 0 1 0 6 0 3 3 0 0 0-6 0")

    private fun icon(name: String, svg: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = PathParser().parsePathString(svg).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
