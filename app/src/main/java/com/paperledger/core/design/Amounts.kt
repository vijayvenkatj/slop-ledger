package com.paperledger.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.paperledger.core.money.Money
import kotlin.math.roundToInt

/**
 * Serif amount with a smaller muted rupee glyph raised above the baseline, as in the boards:
 *   ₹ 12,400  (rupee at ~53% of digit size, lifted so its top sits level with the digit tops).
 * Digits use proportional lining figures (`pnum`): "1" is narrower than "0", so ₹12,400 reads
 * evenly instead of gappy — tabular figures stay for columns (see [RowAmount]).
 */
@Composable
fun BigAmount(
    text: String,
    digitSize: Int,
    rupeeSize: Int,
    modifier: Modifier = Modifier,
    color: Color = Ledger.Ink,
    rupeeColor: Color = Ledger.Muted,
    fontWeight: FontWeight = FontWeight.Medium,
    rupeeWeight: FontWeight = FontWeight.Normal,
    letterSpacing: TextUnit = (-2.2).sp,
    prefix: String = "",
    raise: Dp? = null,
    family: FontFamily = SerifDisplayFamily,
) {
    // Seat the smaller rupee glyph so its top sits level with the digit tops (as in the boards).
    val lift: Dp = raise ?: ((digitSize - rupeeSize) * 0.67f - 0.5f).coerceAtLeast(0f).dp
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = "$prefix₹",
            style = TextStyle(
                fontFamily = family,
                fontWeight = rupeeWeight,
                fontSize = rupeeSize.sp,
                letterSpacing = 0.sp,
                lineHeight = (rupeeSize + 4).sp,
                color = rupeeColor,
            ),
            modifier = Modifier
                .alignByBaseline()
                .offset(y = -lift),
        )
        Spacer(Modifier.width(if (digitSize >= 40) 4.dp else 3.dp))
        Text(
            text = text,
            style = TextStyle(
                fontFamily = family,
                fontWeight = fontWeight,
                fontSize = digitSize.sp,
                letterSpacing = letterSpacing,
                lineHeight = (digitSize + 4).sp,
                color = color,
                fontFeatureSettings = "pnum",
            ),
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/**
 * Serif row amount: ₹1,299 (with optional leading + for income). The rupee glyph is a quiet
 * muted 11.5sp at ~64% of the 18sp digits; digits are tabular so amounts align down the column.
 */
@Composable
fun RowAmount(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Ledger.Ink,
    prefix: String = "",
) {
    val muted = color == Ledger.Ink
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.End) {
        Text(
            text = "$prefix₹",
            style = TextStyle(
                fontFamily = SerifFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = if (muted) Ledger.Muted else color.copy(alpha = 0.78f),
            ),
            modifier = Modifier.alignByBaseline().offset(y = (-1).dp),
        )
        Spacer(Modifier.width(1.5.dp))
        Text(
            text = text,
            style = Type.rowAmount.copy(color = color),
            modifier = Modifier.alignByBaseline(),
            maxLines = 1,
        )
    }
}

/**
 * [BigAmount] with a restrained count: when [amountPaise] changes while the figure is on screen
 * (a payment saved, a plan added, paused or deleted elsewhere), it counts from whatever is
 * currently shown to the new total over 400ms with a decelerating curve; a change mid-count
 * simply retargets from the current value. It never counts on first composition, so opening a
 * tab, returning to Home or the first snapshot load all land on the final figure immediately.
 * Screen readers always hear the final amount, never an intermediate frame.
 */
@Composable
fun AnimatedBigAmount(
    amountPaise: Long,
    digitSize: Int,
    rupeeSize: Int,
    modifier: Modifier = Modifier,
    letterSpacing: TextUnit = (-1.9).sp,
    prefix: String = "",
    durationMs: Int = PaperMotion.COUNT_MS,
) {
    val anim = remember { Animatable(amountPaise.toFloat()) }
    var atRest by remember { mutableStateOf(true) }
    LaunchedEffect(amountPaise) {
        if (anim.value == amountPaise.toFloat()) {
            atRest = true
            return@LaunchedEffect
        }
        atRest = false
        anim.animateTo(amountPaise.toFloat(), tween(durationMs, easing = FastOutSlowInEasing))
        atRest = true
    }
    // During the count, round to whole rupees so the digits don't flicker through paise;
    // at rest return the exact target (so sub-rupee amounts still show their paise).
    val shown = if (atRest) amountPaise else (anim.value / 100f).roundToInt().toLong() * 100L
    Box(modifier.clearAndSetSemantics { contentDescription = "$prefix₹${Money.formatAmount(amountPaise)}" }) {
        BigAmount(
            text = Money.formatAmount(shown),
            digitSize = digitSize,
            rupeeSize = rupeeSize,
            letterSpacing = letterSpacing,
            prefix = prefix,
        )
    }
}
