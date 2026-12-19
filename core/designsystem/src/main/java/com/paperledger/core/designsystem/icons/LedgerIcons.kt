package com.paperledger.core.designsystem.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Ledger

object LedgerIcons {
    val Home = icon("Home", "M3.5 10.2 12 3.5l8.5 6.7", "M5.5 8.8V20h13V8.8", "M10 20v-5.5h4V20")
    val Activity = icon("Activity", "M6 3.5h12v17l-2.5-1.6-2.25 1.6L11 18.9l-2.25 1.6L6.5 18.9 6 19.2z", "M9 8h6", "M9 11.5h6", "M9 15h3.5")
    val Repeat = icon("Repeat", "M17 2.5 20.5 6 17 9.5", "M3.5 11V9.5A3.5 3.5 0 0 1 7 6h13.5", "M7 21.5 3.5 18 7 14.5", "M20.5 13v1.5A3.5 3.5 0 0 1 17 18H3.5")
    val Settings = icon("Settings", "M4 7h9", "M17 7h3", "M15 4.5v5", "M4 17h3", "M11 17h9", "M9 14.5v5")
    val Plus = icon("Plus", "M12 5v14", "M5 12h14")
    val Income = icon("Income", "M17.5 6.5 6.5 17.5", "M15.5 17.5h-9v-9")
    val TrendDown = icon("TrendDown", "M7 7l10 10", "M17 8v9H8")
    val TrendUp = icon("TrendUp", "M7 17 17 7", "M8 7h9v9")
    val Search = icon("Search", "M10.75 4a6.75 6.75 0 1 1 0 13.5a6.75 6.75 0 1 1 0-13.5z", "M20 20l-4.4-4.4")
    val ChevronLeft = icon("ChevronLeft", "M14.5 18 8.5 12l6-6")
    val ChevronRight = icon("ChevronRight", "M9.5 18l6-6-6-6")
    val ChevronDown = icon("ChevronDown", "M6 9.5l6 6 6-6")
    val Close = icon("Close", "M17.5 6.5l-11 11", "M6.5 6.5l11 11")
    val Check = icon("Check", "M19.5 6.5 9 17l-4.5-4.5")
    val Calendar = icon("Calendar", "M6 5h12a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M8 3v4", "M16 3v4", "M4 10h16")
    val Clock = icon("Clock", "M12 3.5a8.5 8.5 0 1 1 0 17a8.5 8.5 0 1 1 0-17z", "M12 7.5V12l3 2")
    val Edit = icon("Edit", "M4.5 19.5h3.8L19 8.8a2.7 2.7 0 0 0-3.8-3.8L4.5 15.7z", "M13.5 6.7l3.8 3.8")
    val Duplicate = icon("Duplicate", "M10 9h8.5a1.5 1.5 0 0 1 1.5 1.5V19a1.5 1.5 0 0 1-1.5 1.5H10A1.5 1.5 0 0 1 8.5 19v-8.5A1.5 1.5 0 0 1 10 9z", "M15.5 9V5.5A1.5 1.5 0 0 0 14 4H5.5A1.5 1.5 0 0 0 4 5.5V14a1.5 1.5 0 0 0 1.5 1.5h3")
    val Delete = icon("Delete", "M4 7h16", "M10 11v6", "M14 11v6", "M6 7l1 12.5A1.5 1.5 0 0 0 8.5 21h7a1.5 1.5 0 0 0 1.5-1.5L18 7", "M9 7V4.5A1 1 0 0 1 10 3.5h4a1 1 0 0 1 1 1V7")
    val Backspace = icon("Backspace", "M9 5h10.5A1.5 1.5 0 0 1 21 6.5v11a1.5 1.5 0 0 1-1.5 1.5H9l-6-7z", "M16.5 9.5l-5 5", "M11.5 9.5l5 5")
    val More = icon(
        "More",
        filled = listOf(
            "M5 10.6a1.4 1.4 0 1 1 0 2.8a1.4 1.4 0 1 1 0-2.8z",
            "M12 10.6a1.4 1.4 0 1 1 0 2.8a1.4 1.4 0 1 1 0-2.8z",
            "M19 10.6a1.4 1.4 0 1 1 0 2.8a1.4 1.4 0 1 1 0-2.8z",
        ),
    )
    val Lock = icon(
        "Lock",
        "M7 10.5h10a1.5 1.5 0 0 1 1.5 1.5v7A1.5 1.5 0 0 1 17 20.5H7A1.5 1.5 0 0 1 5.5 19v-7A1.5 1.5 0 0 1 7 10.5z",
        "M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5",
        filled = listOf("M12 14a1.25 1.25 0 1 1 0 2.5a1.25 1.25 0 1 1 0-2.5z"),
    )
    val Bell = icon("Bell", "M6.5 16.5V11a5.5 5.5 0 0 1 11 0v5.5l1.5 2H5z", "M10 21h4")
    val Play = icon("Play", "M8 5.5v13l10.5-6.5z")
    val Pause = icon("Pause", "M8.5 5.5v13", "M15.5 5.5v13")
    val Export = icon("Export", "M12 15V4", "M7.5 8.5 12 4l4.5 4.5", "M4.5 14.5v4A2 2 0 0 0 6.5 20.5h11a2 2 0 0 0 2-2v-4")
    val Import = icon("Import", "M12 4v11", "M7.5 10.5 12 15l4.5-4.5", "M4.5 14.5v4A2 2 0 0 0 6.5 20.5h11a2 2 0 0 0 2-2v-4")

    private fun icon(name: String, vararg stroked: String, filled: List<String> = emptyList()): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                stroked.forEach { data ->
                    addPath(
                        pathData = addPathNodes(data),
                        stroke = SolidColor(Color.Black),
                        strokeLineWidth = STROKE,
                        strokeLineCap = StrokeCap.Round,
                        strokeLineJoin = StrokeJoin.Round,
                    )
                }
                filled.forEach { data -> addPath(pathData = addPathNodes(data), fill = SolidColor(Color.Black)) }
            }
            .build()

    private const val STROKE = 1.75f
}

@Composable
fun LedgerIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = Ledger.Ink,
) {
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}
