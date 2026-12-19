package com.paperledger.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.designsystem.R

object Ledger {
    val Linen = Color(0xFFF8EFE5)
    val Paper = Color(0xFFFFFDFA)
    val Wash = Color(0xFFF2E7DB)
    val Ink = Color(0xFF0C0C0D)
    val InkSoft = Color(0xFF3E3A35)
    val Muted = Color(0xFF6A645C)
    val Faint = Color(0xFF958D83)
    val Line = Color(0xFFE9DED0)
    val LineStrong = Color(0xFFD8CAB9)
    val Track = Color(0xFFEDE2D5)
    val Clay = Color(0xFFB14E2C)
    val ClayInk = Color(0xFF963D20)
    val ClaySoft = Color(0xFFF3DDD2)
    val BarZero = Color(0xFFD9CCBC)
    val BarFuture = Color(0xFFEBE1D6)
    val AvgLine = Color(0xFFB7AA9B)
    val Graphite = Color(0xFF4B4742)
    val Sand = Color(0xFFD3A57C)
    val Taupe = Color(0xFF91806F)
    val Oat = Color(0xFFC9B9A8)
    val CalendarWarm = Color(0xFFD69470)
    val Scrim = Color(0x750C0C0C)
    val OnInkAction = Color(0xFFF2C9B8)
    val CardEdge = Color(0x0B0C0C0D)

    val Series = listOf(Ink, Clay, Graphite, Sand, Taupe, Oat)

    fun series(rank: Int): Color = Series[rank.coerceIn(0, Series.lastIndex)]

    val Bg = Linen
    val Accent = Clay
    val AccentSoft = ClaySoft
    val MonoBg = Wash
    val ChipBorder = Line
    val MonoBorder = LineStrong
    val Handle = LineStrong
    val AccentLine = ClaySoft
    val ToggleOff = LineStrong
    val SaveDisabled = Track
    val AmountZero = Faint
    val SegBg = Wash
    val LinkDot = LineStrong
    val Error = ClayInk
}

object Radius {
    val pill = RoundedCornerShape(percent = 50)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val ticket = RoundedCornerShape(24.dp)
    val card = RoundedCornerShape(22.dp)
    val rail = RoundedCornerShape(20.dp)
    val tile = RoundedCornerShape(18.dp)
    val button = RoundedCornerShape(16.dp)
    val field = RoundedCornerShape(14.dp)
    val small = RoundedCornerShape(12.dp)
    val thumb = RoundedCornerShape(10.dp)
    val mark = RoundedCornerShape(8.dp)
}

val SansFamily = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
)

val MonoFamily = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
)

val SerifFamily = SansFamily
val SerifDisplayFamily = SansFamily

private val TrimmedLines = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun sans(weight: FontWeight, size: Float, line: Float, tracking: TextUnit = 0.em) = TextStyle(
    fontFamily = SansFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking,
    color = Ledger.Ink,
    lineHeightStyle = TrimmedLines,
)

private fun mono(weight: FontWeight, size: Float, line: Float, tracking: TextUnit = 0.em) = TextStyle(
    fontFamily = MonoFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking,
    color = Ledger.Ink,
    lineHeightStyle = TrimmedLines,
)

object Type {
    val heroAmount = sans(FontWeight.SemiBold, 52f, 54f, (-0.045).em)
    val overviewAmount = sans(FontWeight.SemiBold, 44f, 46f, (-0.045).em)
    val sheetAmount = sans(FontWeight.SemiBold, 46f, 48f, (-0.04).em)
    val receiptAmount = sheetAmount
    val pageTitle = sans(FontWeight.SemiBold, 30f, 36f, (-0.03).em)
    val pushedTitle = sans(FontWeight.SemiBold, 22f, 28f, (-0.02).em)
    val sheetTitle = sans(FontWeight.SemiBold, 20f, 26f, (-0.02).em)
    val sectionTitle = sans(FontWeight.SemiBold, 17f, 22f, (-0.015).em)
    val cardTitle = sans(FontWeight.SemiBold, 15f, 20f, (-0.01).em)
    val rowTitle = sans(FontWeight.Medium, 15f, 20f, (-0.005).em)
    val body = sans(FontWeight.Normal, 14.5f, 21f)
    val bodyStrong = sans(FontWeight.Medium, 14.5f, 21f)
    val meta = sans(FontWeight.Normal, 12.5f, 17f).copy(color = Ledger.Muted)
    val metaStrong = sans(FontWeight.Medium, 12.5f, 17f)
    val caption = sans(FontWeight.Normal, 11.5f, 15f).copy(color = Ledger.Muted)
    val label = sans(FontWeight.SemiBold, 11f, 14f, 0.085.em).copy(color = Ledger.Muted)
    val labelSmall = sans(FontWeight.SemiBold, 10f, 13f, 0.08.em).copy(color = Ledger.Muted)
    val fieldLabel = mono(FontWeight.Medium, 8.5f, 11f, 0.08.em).copy(color = Ledger.Muted)
    val mono = mono(FontWeight.Medium, 10.5f, 14f, 0.02.em).copy(color = Ledger.Muted)
    val monoSmall = mono(FontWeight.Medium, 9.5f, 12f, 0.015.em).copy(color = Ledger.Muted)
    val link = sans(FontWeight.SemiBold, 13.5f, 18f)
    val button = sans(FontWeight.SemiBold, 15f, 20f, (-0.005).em)
    val buttonSmall = sans(FontWeight.SemiBold, 13f, 17f)
    val pillLabel = sans(FontWeight.SemiBold, 12f, 14f)
    val pillLabelSmall = sans(FontWeight.SemiBold, 11f, 13f)
    val badgeLabel = sans(FontWeight.SemiBold, 10.5f, 13f, 0.04.em)
    val chipLabel = sans(FontWeight.Medium, 13f, 17f)
    val chipLabelSmall = sans(FontWeight.Medium, 12.5f, 16f)
    val segLabel = sans(FontWeight.Medium, 13f, 17f)
    val segLabelSmall = sans(FontWeight.Medium, 11.5f, 15f)
    val tabLabel = sans(FontWeight.Medium, 10.5f, 13f)
    val keypadDigit = sans(FontWeight.Medium, 24f, 28f)
    val amountRow = sans(FontWeight.SemiBold, 15.5f, 20f, (-0.01).em)
    val statValue = sans(FontWeight.SemiBold, 22f, 27f, (-0.025).em)
    val amountDisplay = sans(FontWeight.SemiBold, 16f, 21f, (-0.025).em)
    val delta = sans(FontWeight.SemiBold, 13f, 17f)
    val wordmark = sans(FontWeight.SemiBold, 19f, 24f, (-0.02).em)
    val brandInitial = sans(FontWeight.SemiBold, 15f, 15f, (-0.02).em)

    val tiny = meta
    val tinyTight = caption
    val bodyRegular = body
    val rowName = rowTitle
    val ledeBold = bodyStrong
    val value = bodyStrong
    val micro = labelSmall
    val statKicker = labelSmall
    val kvKey = labelSmall
    val chip = chipLabel
    val chipSmall = chipLabelSmall
    val navTab = tabLabel
    val key = keypadDigit
    val seg = segLabel
    val kvValue = body
    val kvLink = link
    val captionLarge = body.copy(color = Ledger.Muted)
    val dateline = mono
    val italic = meta
    val total = heroAmount
    val rowAmount = amountRow
    val serifTitleSheet = sheetTitle
    val zeroTitle = sectionTitle
    val zeroLine = body.copy(color = Ledger.Muted)
}

@Composable
fun LedgerTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContentColor provides Ledger.Ink,
        LocalTextStyle provides Type.body,
        content = content,
    )
}
