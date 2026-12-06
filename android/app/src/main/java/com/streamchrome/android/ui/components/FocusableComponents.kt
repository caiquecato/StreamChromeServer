package com.streamchrome.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streamchrome.android.ui.theme.AppColors

@Composable
fun FocusableCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 12.dp,
    containerColor: Color = AppColors.Surface,
    focusedColor: Color = AppColors.CardFocused,
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(
        targetValue = if (focused && enabled) 1.04f else 1f,
        label = "cardFocusScale",
    )

    val border = when {
        focused && enabled -> BorderStroke(3.dp, AppColors.FocusBorder)
        selected -> BorderStroke(1.5.dp, AppColors.Accent)
        else -> BorderStroke(1.dp, AppColors.BorderSubtle)
    }

    val bg = when {
        focused && enabled -> focusedColor
        selected -> AppColors.CardElevated
        else -> containerColor
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = AppColors.FocusBorder),
                onClick = onClick,
            ),
        shape = RoundedCornerShape(cornerRadius),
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
) {
    FocusableCard(
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 999.dp,
        containerColor = if (selected) AppColors.Accent else AppColors.CardElevated,
        focusedColor = if (selected) AppColors.Accent else AppColors.CardFocused,
        selected = selected,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else AppColors.TextPrimary,
            fontSize = fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(contentPadding),
        )
    }
}

@Composable
fun BadgePill(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = AppColors.CardElevated,
    textColor: Color = AppColors.TextPrimary,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
