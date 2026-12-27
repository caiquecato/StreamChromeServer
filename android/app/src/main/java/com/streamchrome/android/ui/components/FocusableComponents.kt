package com.streamchrome.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streamchrome.android.ui.theme.LocalAppPalette

@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp? = null,
    containerColor: Color? = null,
    focusedColor: Color? = null,
    selected: Boolean = false,
    showRestBorder: Boolean = false,
    focusScale: Float = 1.03f,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalAppPalette.current
    val resolvedRadius = cornerRadius ?: palette.cardCornerDp.dp
    val resolvedContainer = containerColor ?: palette.surface
    val resolvedFocused = focusedColor ?: palette.cardFocused

    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused && enabled) focusScale else 1f,
        label = "cardFocusScale",
    )

    val border = when {
        focused && enabled -> BorderStroke(2.5.dp, palette.focusBorder)
        selected -> BorderStroke(1.5.dp, palette.accent)
        showRestBorder -> BorderStroke(0.75.dp, palette.border)
        else -> null
    }

    val bg = when {
        focused && enabled -> resolvedFocused
        selected -> containerColor ?: palette.card
        else -> resolvedContainer
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(resolvedRadius))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = palette.focusBorder),
                onClick = onClick,
            ),
        shape = RoundedCornerShape(resolvedRadius),
        color = bg,
        border = border,
    ) {
        Box(content = content)
    }
}

@Composable
fun FocusableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 13.sp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    leadingDotColor: Color? = null,
) {
    val palette = LocalAppPalette.current
    FocusableCard(
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 999.dp,
        containerColor = if (selected) palette.accent else palette.card,
        focusedColor = if (selected) palette.accent else palette.cardFocused,
        selected = selected,
        focusScale = 1.04f,
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (leadingDotColor != null) {
                val dotColor = if (selected && leadingDotColor == palette.accent) {
                    palette.onAccent
                } else {
                    leadingDotColor
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(dotColor)
                        .padding(5.dp)
                )
            }
            Text(
                text = label,
                color = if (selected) palette.onAccent else palette.textPrimary,
                fontSize = fontSize,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun <T> SegmentedToggle(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    val palette = LocalAppPalette.current
    val pillBg = if (palette.isDark) Color.White.copy(alpha = 0.08f) else palette.surface
    val pillActiveBg = if (palette.isDark) Color.White.copy(alpha = 0.18f) else palette.accent
    val pillActiveFg = if (palette.isDark) Color.White else palette.onAccent
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(pillBg)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for ((value, label) in options) {
            val isSelected = value == selected
            val interactionSource = remember(value) { MutableInteractionSource() }
            val focused by interactionSource.collectIsFocusedAsState()
            Box(
                modifier = (if (fillWidth) Modifier.weight(1f) else Modifier)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when {
                            isSelected -> pillActiveBg
                            focused -> palette.cardFocused
                            else -> Color.Transparent
                        }
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = palette.focusBorder),
                        onClick = { onSelect(value) },
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (isSelected) pillActiveFg else palette.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun BadgePill(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    textColor: Color? = null,
) {
    val palette = LocalAppPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor ?: palette.card)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = textColor ?: palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
