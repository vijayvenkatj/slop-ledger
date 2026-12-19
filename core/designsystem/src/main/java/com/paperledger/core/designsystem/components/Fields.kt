package com.paperledger.core.designsystem.components

import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons

@Composable
fun LedgerTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val hasError = error != null
    val shape = Radius.field
    val fill by animateColorAsState(
        targetValue = if (focused || hasError) Ledger.Paper else Ledger.Wash,
        animationSpec = tween(120),
        label = "field-fill",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            hasError -> Ledger.Clay
            focused -> Ledger.Ink
            else -> Color.Transparent
        },
        animationSpec = tween(120),
        label = "field-border",
    )
    Column(modifier.fillMaxWidth()) {
        if (label != null) {
            Text(
                text = label.uppercase(),
                style = Type.label,
                color = Ledger.Muted,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(shape)
                .background(fill)
                .border(1.25.dp, borderColor, shape)
                .semantics { if (error != null) error(error) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                LedgerIcon(
                    icon = leadingIcon,
                    contentDescription = null,
                    size = 18.dp,
                    tint = Ledger.Muted,
                )
                Spacer(Modifier.width(8.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(1f)
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
                singleLine = singleLine,
                textStyle = Type.body.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = Ledger.Ink,
                ),
                cursorBrush = SolidColor(Ledger.Clay),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                interactionSource = interaction,
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                text = placeholder,
                                style = Type.body.copy(fontSize = 14.sp, lineHeight = 19.sp),
                                color = Ledger.Muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
        if (error != null) {
            Text(
                text = error,
                style = Type.caption.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = Ledger.ClayInk,
                modifier = Modifier.padding(start = 2.dp, top = 5.dp),
            )
        }
    }
}

@Composable
fun MetaField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    trailingIcon: ImageVector? = LedgerIcons.ChevronDown,
) {
    val haptics = LocalHaptics.current
    val hasValue = value.isNotEmpty()
    val described = if (hasValue) "$label, $value" else "$label, $placeholder"
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(Radius.field)
            .background(Ledger.Wash)
            .semantics(mergeDescendants = true) { contentDescription = described }
            .tap(role = Role.Button) {
                haptics.select()
                onClick()
            },
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {}
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label.uppercase(),
                style = Type.fieldLabel,
                color = Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (hasValue) value else placeholder,
                    style = Type.body.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = if (hasValue) Ledger.Ink else Ledger.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (trailingIcon != null) {
                    Spacer(Modifier.width(6.dp))
                    LedgerIcon(
                        icon = trailingIcon,
                        contentDescription = null,
                        size = 13.dp,
                        tint = Ledger.Muted,
                    )
                }
            }
        }
    }
}

@Composable
fun NoteChip(
    text: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    val hasNote = text.isNotEmpty()
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .tap(role = Role.Button) {
                haptics.select()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 314.dp)
                .heightIn(min = 38.dp)
                .clip(Radius.small)
                .background(Ledger.Wash)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            LedgerIcon(
                icon = if (hasNote) LedgerIcons.Edit else LedgerIcons.Plus,
                contentDescription = null,
                size = 14.dp,
                tint = Ledger.Muted,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = if (hasNote) text else placeholder,
                style = Type.body.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = if (hasNote) Ledger.Ink else Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AmountField(
    text: String,
    modifier: Modifier = Modifier,
    onTap: () -> Unit = {},
    showCaret: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val digits = text.removePrefix("₹")
    val zero = digits.isEmpty() || digits.toDoubleOrNull() == 0.0
    val shown = if (zero) "0" else digits
    val baseColor = if (zero) Ledger.Muted else Ledger.Ink
    val scale = if (shown.length > 7) 0.8f else 1f
    val baseSize = Type.sheetAmount.fontSize.value
    val style = Type.sheetAmount.copy(
        color = baseColor,
        fontSize = (baseSize * scale).sp,
        lineHeight = (Type.sheetAmount.lineHeight.value * scale).sp,
        letterSpacing = (Type.sheetAmount.letterSpacing.value * scale).sp,
    )
    val annotated = buildAnnotatedString {
        withStyle(
            SpanStyle(
                fontSize = (baseSize * 0.6f * scale).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.02f * baseSize * scale).sp,
                color = baseColor.copy(alpha = 0.72f),
            ),
        ) {
            append("₹")
        }
        append(shown)
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(Radius.small)
            .tap(role = Role.Button) {
                haptics.select()
                onTap()
            }
            .padding(horizontal = 14.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = annotated,
            style = style,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
        if (showCaret) {
            Spacer(Modifier.width(2.dp))
            AmountCaret()
        }
    }
}

@Composable
private fun AmountCaret() {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(530)
            visible = !visible
        }
    }
    Box(
        Modifier
            .width(2.dp)
            .height(36.dp)
            .graphicsLayer { alpha = if (visible) 1f else 0f }
            .clip(RoundedCornerShape(2.dp))
            .background(Ledger.Clay),
    )
}

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search payments",
    onClear: () -> Unit = {},
    focusRequester: FocusRequester? = null,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val fill by animateColorAsState(
        targetValue = if (focused) Ledger.Paper else Ledger.Wash,
        animationSpec = tween(120),
        label = "search-fill",
    )
    val borderColor by animateColorAsState(
        targetValue = if (focused) Ledger.Ink else Color.Transparent,
        animationSpec = tween(120),
        label = "search-border",
    )
    val requesterModifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(Radius.field)
                .background(fill)
                .border(1.25.dp, borderColor, Radius.field)
                .padding(start = 13.dp, end = if (query.isNotEmpty()) 40.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LedgerIcon(
                icon = LedgerIcons.Search,
                contentDescription = null,
                size = 18.dp,
                tint = Ledger.Muted,
            )
            Spacer(Modifier.width(9.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f).then(requesterModifier),
                singleLine = true,
                textStyle = Type.body.copy(
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = Ledger.Ink,
                ),
                cursorBrush = SolidColor(Ledger.Clay),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                interactionSource = interaction,
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = Type.body.copy(fontSize = 14.sp, lineHeight = 18.sp),
                                color = Ledger.Muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (query.isEmpty()) {
                Spacer(Modifier.width(13.dp))
            } else {
                Spacer(Modifier.width(6.dp))
            }
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(48.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Clear search" }
                    .tap(role = Role.Button) {
                        haptics.tick()
                        onClear()
                    },
                contentAlignment = Alignment.Center,
            ) {
                LedgerIcon(
                    icon = LedgerIcons.Close,
                    contentDescription = null,
                    size = 15.dp,
                    tint = Ledger.Muted,
                )
            }
        }
    }
}
