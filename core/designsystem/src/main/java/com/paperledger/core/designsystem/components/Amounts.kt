package com.paperledger.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money
import kotlin.math.roundToInt

@Composable
fun HeroAmount(
    paise: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = Type.heroAmount,
    color: Color = Ledger.Ink,
) {
    HeroAmountText(
        text = Money.formatRupees(paise),
        modifier = modifier,
        style = style,
        color = color,
    )
}

@Composable
private fun HeroAmountText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Type.heroAmount,
    color: Color = Ledger.Ink,
) {
    val annotated = remember(text, color) {
        val rupee = SpanStyle(
            fontSize = 0.6.em,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.02).em,
            color = color.copy(alpha = 0.72f),
        )
        buildAnnotatedString {
            val index = text.indexOf('₹')
            if (index < 0) {
                append(text)
            } else {
                append(text.substring(0, index))
                withStyle(rupee) { append('₹') }
                append(text.substring(index + 1))
            }
        }
    }
    val maxFont = if (style.fontSize.isSp) style.fontSize else 52.sp
    val autoSize = remember(maxFont) {
        TextAutoSize.StepBased(
            minFontSize = (maxFont.value * 0.72f).sp,
            maxFontSize = maxFont,
            stepSize = 1.sp,
        )
    }
    Text(
        text = annotated,
        modifier = modifier,
        color = color,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = autoSize,
        textAlign = TextAlign.Start,
    )
}

@Composable
fun AnimatedHeroAmount(
    paise: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = Type.heroAmount,
    color: Color = Ledger.Ink,
) {
    val anim = remember { Animatable(paise.toFloat()) }
    var atRest by remember { mutableStateOf(true) }
    LaunchedEffect(paise) {
        if (anim.value == paise.toFloat()) {
            atRest = true
            return@LaunchedEffect
        }
        atRest = false
        anim.animateTo(paise.toFloat(), tween(PaperMotion.COUNT_MS, easing = FastOutSlowInEasing))
        anim.snapTo(paise.toFloat())
        atRest = true
    }
    AnimatedHeroLeaf(
        anim = anim,
        target = paise,
        atRest = atRest,
        modifier = modifier,
        style = style,
        color = color,
    )
}

@Composable
private fun AnimatedHeroLeaf(
    anim: Animatable<Float, AnimationVector1D>,
    target: Long,
    atRest: Boolean,
    modifier: Modifier,
    style: TextStyle,
    color: Color,
) {
    val shown = if (atRest) target else (anim.value / 100f).roundToInt().toLong() * 100L
    Box(modifier.clearAndSetSemantics { contentDescription = Money.formatRupees(target) }) {
        HeroAmountText(
            text = Money.formatRupees(shown),
            style = style,
            color = color,
        )
    }
}

@Composable
fun RowAmount(
    paise: Long,
    modifier: Modifier = Modifier,
    income: Boolean = false,
    style: TextStyle = Type.amountRow,
    color: Color = Ledger.Ink,
) {
    AmountText(
        text = Money.formatRupees(paise, plus = income),
        style = style,
        modifier = modifier,
        color = color,
        textAlign = TextAlign.End,
    )
}

@Composable
fun AmountText(
    text: String,
    style: TextStyle = Type.amountRow,
    modifier: Modifier = Modifier,
    minScale: Float = 0.72f,
    color: Color = Ledger.Ink,
    textAlign: TextAlign = TextAlign.Start,
) {
    val maxFont = if (style.fontSize.isSp) style.fontSize else 16.sp
    val autoSize = remember(maxFont, minScale) {
        TextAutoSize.StepBased(
            minFontSize = (maxFont.value * minScale).sp,
            maxFontSize = maxFont,
            stepSize = 1.sp,
        )
    }
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = autoSize,
        textAlign = textAlign,
    )
}
