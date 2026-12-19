package com.paperledger.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.money.Money

@Composable
fun BudgetMeter(
    spentPaise: Long,
    budgetPaise: Long,
    modifier: Modifier = Modifier,
) {
    if (budgetPaise <= 0L) return
    val over = spentPaise > budgetPaise
    val left = budgetPaise - spentPaise
    val text = when {
        spentPaise == 0L -> "${Money.formatRupees(budgetPaise)} budget for the month"
        left >= 0L -> "${Money.formatRupees(left)} left of ${Money.formatRupees(budgetPaise)}"
        else -> "${Money.formatRupees(-left)} over the ${Money.formatRupees(budgetPaise)} budget"
    }
    val fraction = (spentPaise.toFloat() / budgetPaise.toFloat()).coerceIn(0f, 1f)
    val growth = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        growth.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
    }
    Column(modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = Type.meta.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            color = if (over) Ledger.ClayInk else Ledger.Muted,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ledger.Track),
        ) {
            if (fraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .graphicsLayer {
                            scaleX = growth.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (over) Ledger.ClayInk else Ledger.Ink.copy(alpha = 0.78f)),
                )
            }
        }
    }
}
