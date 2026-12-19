package com.paperledger.core.designsystem.icons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.PaperMotion

object LedgerMarks {
    val Quiet: ImageVector = quietMark()
    val Locked: ImageVector = lockedMark()
    val Saved: ImageVector = savedMark()
}

private class MarkBuilder(
    private val name: String,
    private val width: Float,
    private val height: Float,
) {
    private val builder = ImageVector.Builder(
        name = name,
        defaultWidth = width.dp,
        defaultHeight = height.dp,
        viewportWidth = width,
        viewportHeight = height,
    )

    fun fillStroke(
        path: String,
        fill: Color,
        stroke: Color,
        strokeWidth: Float = 1.9f,
    ): MarkBuilder {
        builder.addPath(
            pathData = addPathNodes(path),
            fill = SolidColor(fill),
            stroke = SolidColor(stroke),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        return this
    }

    fun fill(path: String, color: Color): MarkBuilder {
        builder.addPath(
            pathData = addPathNodes(path),
            fill = SolidColor(color),
        )
        return this
    }

    fun stroke(
        path: String,
        color: Color,
        strokeWidth: Float = 1.9f,
    ): MarkBuilder {
        builder.addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(color),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        return this
    }

    fun build(): ImageVector = builder.build()
}

private fun quietMark(): ImageVector = MarkBuilder("Quiet", 126f, 78f)
    .stroke("M14 69 H112", Ledger.LineStrong, 1.5f)
    .fillStroke(
        "M56 33 C48 29 34 28 24 31 L24 59 C34 56 48 57 56 61 Z",
        Ledger.Paper,
        Ledger.Ink,
    )
    .fillStroke(
        "M56 33 C64 29 78 28 88 31 L88 59 C78 56 64 57 56 61 Z",
        Ledger.Paper,
        Ledger.Ink,
    )
    .stroke("M30 39 C37 37.4 44 37.4 50 39", Ledger.Oat, 1.7f)
    .stroke("M30 45 C37 43.4 44 43.4 50 45", Ledger.Oat, 1.7f)
    .stroke("M30 51 C37 49.4 44 49.4 50 51", Ledger.Oat, 1.7f)
    .stroke("M62 39 C68 37.4 75 37.4 82 39", Ledger.Oat, 1.7f)
    .stroke("M62 45 C68 43.4 75 43.4 82 45", Ledger.Oat, 1.7f)
    .stroke("M62 51 C68 49.4 75 49.4 82 51", Ledger.Oat, 1.7f)
    .fill("M54 34 L59 34 L59 67 L56.5 64 L54 67 Z", Ledger.Clay)
    .fillStroke(
        "M94 61 C94 58.79 98.03 57 103 57 C107.97 57 112 58.79 112 61 C112 63.21 107.97 65 103 65 C98.03 65 94 63.21 94 61 Z",
        Ledger.Paper,
        Ledger.Ink,
    )
    .fillStroke(
        "M91 55.5 C91 53.29 95.03 51.5 100 51.5 C104.97 51.5 109 53.29 109 55.5 C109 57.71 104.97 59.5 100 59.5 C95.03 59.5 91 57.71 91 55.5 Z",
        Ledger.Paper,
        Ledger.Ink,
    )
    .stroke("M93 17 V27", Ledger.Clay)
    .stroke("M88 22 H98", Ledger.Clay)
    .fill(
        "M103.2 20 C103.2 19.01 104.01 18.2 105 18.2 C105.99 18.2 106.8 19.01 106.8 20 C106.8 20.99 105.99 21.8 105 21.8 C104.01 21.8 103.2 20.99 103.2 20 Z",
        Ledger.Ink,
    )
    .build()

private fun lockedMark(): ImageVector = MarkBuilder("Locked", 128f, 84f)
    .stroke("M16 74 H112", Ledger.LineStrong, 1.5f)
    .fillStroke(
        "M79 36 H106 Q109 36 109 39 V71 Q109 74 106 74 H79 Q76 74 76 71 V39 Q76 36 79 36 Z",
        Ledger.Paper,
        Ledger.Ink,
    )
    .stroke("M85 48 H96", Ledger.Oat, 1.7f)
    .stroke("M85 56 H96", Ledger.Oat, 1.7f)
    .stroke("M85 64 H92", Ledger.Oat, 1.7f)
    .fill("M99 24 H108 V48 L103.5 44 L99 48 Z", Ledger.Clay)
    .stroke("M47 42 V30 C47 20.5 52.5 16 59 16 C65.5 16 71 20.5 71 30 V42", Ledger.Ink)
    .fillStroke(
        "M41 40 H77 Q85 40 85 48 V66 Q85 74 77 74 H41 Q33 74 33 66 V48 Q33 40 41 40 Z",
        Ledger.Paper,
        Ledger.Ink,
    )
    .stroke("M59 57 V63", Ledger.Ink)
    .fill(
        "M56.1 54 C56.1 52.39 57.39 51.1 59 51.1 C60.61 51.1 61.9 52.39 61.9 54 C61.9 55.61 60.61 56.9 59 56.9 C57.39 56.9 56.1 55.61 56.1 54 Z",
        Ledger.Ink,
    )
    .build()

private fun savedMark(): ImageVector = MarkBuilder("Saved", 96f, 72f)
    .stroke("M12 64 H84", Ledger.LineStrong, 1.5f)
    .fillStroke(
        "M24 12 Q24 10 26 10 H58 Q60 10 60 12 V60 L55.25 55.5 L50.5 60 L45.75 55.5 L41 60 L36.25 55.5 L31.5 60 L26.75 55.5 L22 60 V12 Q22 10 24 10 Z",
        Ledger.Paper,
        Ledger.Ink,
    )
    .stroke("M29 25 H53", Ledger.Oat, 1.7f)
    .stroke("M29 34 H53", Ledger.Oat, 1.7f)
    .fillStroke(
        "M53 27 C53 19.82 58.82 14 66 14 C73.18 14 79 19.82 79 27 C79 34.18 73.18 40 66 40 C58.82 40 53 34.18 53 27 Z",
        Ledger.Paper,
        Ledger.Clay,
    )
    .stroke("M60.2 27.2 L64.4 31.4 L72.8 22.8", Ledger.Clay, 2.1f)
    .build()

@Composable
fun LedgerMark(
    mark: ImageVector,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(mark) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(PaperMotion.MARK_MS, easing = FastOutSlowInEasing))
    }
    Image(
        painter = rememberVectorPainter(mark),
        contentDescription = contentDescription,
        modifier = modifier.graphicsLayer {
            alpha = reveal.value
            translationY = (1f - reveal.value) * 6.dp.toPx()
        },
    )
}
