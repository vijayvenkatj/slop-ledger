package com.paperledger.core.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.paperledger.core.designsystem.R

/**
 * Paper Ledger v2 — "Editorial, clean".
 * Tokens mirror mockups/final.css and mockups/v2.css exactly (1 CSS px == 1 sp/dp at 390dp width).
 */
object Ledger {
    // Colour tokens
    val Bg = Color(0xFFF6F4EF)          // warm cream paper
    val Paper = Color(0xFFFCFAF6)       // sheets, raised surfaces
    val Ink = Color(0xFF1C1D1A)         // primary text, buttons, FAB
    val Muted = Color(0xFF6B6A61)       // labels, captions (AA on cream & paper; #7D7C73 was 3.8:1)
    val Line = Color(0xFFE3DFD5)        // hairlines
    val Accent = Color(0xFFA84C2E)      // terracotta — scarce, single accent
    val AccentSoft = Color(0xFFF0E3DB)  // tint for selected / pressed
    val MonoBg = Color(0xFFEFEBE2)      // transaction monogram fill
    val ChipBorder = Color(0xFFDAD4C7)
    val MonoBorder = Color(0xFFD6D0C3)
    val Handle = Color(0xFFD8D2C5)
    val AccentLine = Color(0xFFDCC0B1)  // underline under accent links
    val ToggleOff = Color(0xFFD9D4C9)
    val SaveDisabled = Color(0xFFDED9CE)
    val AmountZero = Color(0xFFB8B2A6)
    val SegBg = Color(0xFFEFEBE2)
    val BarZero = Color(0xFFD5CFC2)
    val BarFuture = Color(0xFFE3DED3)
    val AvgLine = Color(0xFFBDB6A7)
    val Track = Color(0xFFE7E3D8)
    val LinkDot = Color(0xFFBEB8AB)
    val Error = Color(0xFF9B2C1C)
    val Scrim = Color(0x751C1D1A)       // ink at 46%
}

val SerifFamily = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.newsreader_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.newsreader_italic_medium, FontWeight.Medium, FontStyle.Italic),
)

/** Optical-size 60 cut of Newsreader, for large display numbers and page titles. */
val SerifDisplayFamily = FontFamily(
    Font(R.font.newsreader_display_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.newsreader_display_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.newsreader_display_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.newsreader_display_medium, FontWeight.Medium, FontStyle.Italic),
)

val SansFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.inter_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.inter_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.inter_italic, FontWeight.Normal, FontStyle.Italic),
)

/**
 * Type scale. Two voices, strictly separated: Newsreader (serif) carries the voice and the
 * values — display amounts, page titles, italic captions and datelines; Inter (sans) carries
 * the chrome — labels, controls, row names, meta. Caps are Inter SemiBold at +0.09–0.14em
 * (where 12% is the practical ceiling), lowercase is never tracked, display serif tightens
 * in proportion to size, and numerals are lining: proportional (`pnum`) for the big hero
 * figures, tabular (`tnum`) wherever digits stack into columns.
 */
object Type {
    private const val CASE = "case"
    private const val TNUM = "tnum"
    private const val PNUM = "pnum"

    // ---- sans: chrome, controls, meta (Inter) ----

    /** Section heads, pushed-page top row: 10sp caps, +0.14em. */
    val label = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp,
        letterSpacing = 1.4.sp, lineHeight = 14.sp, color = Ledger.Muted,
        fontFeatureSettings = CASE,
    )
    val tiny = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
        letterSpacing = 0.sp, lineHeight = 16.sp, color = Ledger.Muted,
    )
    val tinyTight = tiny.copy(fontSize = 11.sp, lineHeight = 15.sp, fontFeatureSettings = TNUM)
    val body = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 14.5.sp,
        letterSpacing = (-0.09).sp, lineHeight = 19.sp, color = Ledger.Ink,
    )
    val bodyRegular = body.copy(
        fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp,
    )
    val rowName = body

    /** "↓ 8%" beside the comparison line: tabular so the figure sits on the baseline grid. */
    val ledeBold = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp,
        letterSpacing = 0.15.sp, lineHeight = 16.sp, color = Ledger.Ink, fontFeatureSettings = TNUM,
    )
    val value = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
        letterSpacing = 0.sp, lineHeight = 16.sp, color = Ledger.Muted, fontFeatureSettings = TNUM,
    )
    val button = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp,
        letterSpacing = 1.25.sp, lineHeight = 15.sp, color = Ledger.Bg, textAlign = TextAlign.Center,
        fontFeatureSettings = CASE,
    )

    /** Tiny caps: pills, status labels, kickers (+0.10em, never heavier than SemiBold). */
    val micro = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 9.sp,
        letterSpacing = 0.9.sp, lineHeight = 12.sp, color = Ledger.Ink, fontFeatureSettings = CASE,
    )
    val statKicker = micro.copy(letterSpacing = 1.1.sp)
    val kvKey = label.copy(fontSize = 9.5.sp, letterSpacing = 1.3.sp, lineHeight = 13.sp)
    val chip = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        letterSpacing = 0.sp, lineHeight = 17.sp, color = Ledger.Ink,
    )
    val chipSmall = chip.copy(fontSize = 12.5.sp)
    val navTab = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 9.sp,
        letterSpacing = 0.9.sp, lineHeight = 12.sp, color = Ledger.Muted, fontFeatureSettings = CASE,
    )
    val key = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Medium, fontSize = 26.sp,
        letterSpacing = 0.sp, lineHeight = 32.sp, color = Ledger.Ink, textAlign = TextAlign.Center,
    )
    val seg = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
        letterSpacing = 0.sp, lineHeight = 15.sp, color = Ledger.Muted, textAlign = TextAlign.Center,
    )
    val kvValue = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.Normal, fontSize = 13.5.sp,
        letterSpacing = 0.sp, lineHeight = 18.sp, color = Ledger.Ink, fontFeatureSettings = TNUM,
    )
    val kvLink = TextStyle(
        fontFamily = SansFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp,
        letterSpacing = 0.2.sp, lineHeight = 15.sp, color = Ledger.Accent,
    )

    // ---- serif: voice & values (Newsreader) ----
    val wordmark = TextStyle(
        fontFamily = SerifFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp,
        letterSpacing = (-0.18).sp, lineHeight = 22.sp, color = Ledger.Ink,
    )
    val caption = TextStyle(
        fontFamily = SerifFamily, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, letterSpacing = 0.sp, lineHeight = 18.sp, color = Ledger.Muted,
    )
    val captionLarge = caption.copy(fontSize = 15.sp, lineHeight = 22.sp)

    /** Datelines use the text cut of Newsreader — the display cut turns to dust below 20sp. */
    val dateline = TextStyle(
        fontFamily = SerifFamily, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, letterSpacing = 0.sp, lineHeight = 17.sp, color = Ledger.Muted,
    )
    val italic = TextStyle(
        fontFamily = SerifFamily, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp, letterSpacing = 0.sp, lineHeight = 18.sp, color = Ledger.Accent,
    )
    val pageTitle = TextStyle(
        fontFamily = SerifDisplayFamily, fontWeight = FontWeight.Medium, fontSize = 38.sp,
        letterSpacing = (-1.1).sp, lineHeight = 40.sp, color = Ledger.Ink,
    )
    val total = TextStyle(
        fontFamily = SerifDisplayFamily, fontWeight = FontWeight.Medium, fontSize = 46.sp,
        letterSpacing = (-1.4).sp, lineHeight = 46.sp, color = Ledger.Ink, fontFeatureSettings = PNUM,
    )

    /** Row amounts: tabular lining figures so ₹ columns align to the digit. */
    val rowAmount = TextStyle(
        fontFamily = SerifFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp,
        letterSpacing = (-0.27).sp, lineHeight = 22.sp, color = Ledger.Ink, fontFeatureSettings = TNUM,
    )
    val serifTitleSheet = TextStyle(
        fontFamily = SerifDisplayFamily, fontWeight = FontWeight.Medium, fontSize = 28.sp,
        letterSpacing = (-0.6).sp, lineHeight = 34.sp, color = Ledger.Ink,
    )
    val statValue = TextStyle(
        fontFamily = SerifFamily, fontWeight = FontWeight.Medium, fontSize = 22.sp,
        letterSpacing = (-0.4).sp, lineHeight = 26.sp, color = Ledger.Ink, fontFeatureSettings = TNUM,
    )
    val zeroTitle = TextStyle(
        fontFamily = SerifDisplayFamily, fontWeight = FontWeight.Medium, fontSize = 28.sp,
        letterSpacing = (-0.6).sp, lineHeight = 34.sp, color = Ledger.Ink, textAlign = TextAlign.Center,
    )
    val zeroLine = TextStyle(
        fontFamily = SerifFamily, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, letterSpacing = 0.sp, lineHeight = 22.sp, color = Ledger.Muted, textAlign = TextAlign.Center,
    )
}

/**
 * Minimal theme wrapper: no Material colour scheme is applied, so no default purple or
 * ripple leaks into screens. Everything is drawn with [Ledger] tokens.
 */
@Composable
fun LedgerTheme(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides Ledger.Ink,
        androidx.compose.material3.LocalTextStyle provides Type.body,
        content = content,
    )
}
