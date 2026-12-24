package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.AppTab

/**
 * Applies a crash-safe, zero-per-frame-allocation liquid glass effect using [drawWithCache]
 * with finite gradient coordinates (never Float.POSITIVE_INFINITY) and bounded shadow cost.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    isAccent: Boolean = false,
    elevation: Dp = 0.dp,
    tintColor: Color? = null,
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f

    val baseColor = tintColor ?: if (isAccent) scheme.primaryContainer else scheme.surface
    val topHighlightAlpha = if (isDark) {
        if (isAccent) 0.28f else 0.18f
    } else {
        if (isAccent) 0.78f else 0.76f
    }
    val midFillAlpha = if (isDark) {
        if (isAccent) 0.62f else 0.56f
    } else {
        if (isAccent) 0.68f else 0.62f
    }
    val bottomFillAlpha = if (isDark) {
        if (isAccent) 0.48f else 0.42f
    } else {
        if (isAccent) 0.56f else 0.48f
    }

    val topSheenColor = Color.White.copy(alpha = if (isDark) 0.16f else 0.64f)
    val midColor = baseColor.copy(alpha = midFillAlpha)
    val bottomColor = baseColor.copy(alpha = bottomFillAlpha)
    val specTopColor = Color.White.copy(alpha = topHighlightAlpha * 0.62f)
    val bounceColor = (if (isAccent) scheme.primary else Color.White).copy(
        alpha = if (isDark) 0.12f else 0.26f,
    )
    val rimStart = Color.White.copy(alpha = if (isDark) 0.40f else 0.88f)
    val rimMid = (if (isAccent) scheme.primary else scheme.outlineVariant).copy(
        alpha = if (isDark) 0.28f else 0.36f,
    )
    val rimEnd = Color.White.copy(alpha = if (isDark) 0.16f else 0.50f)

    val safeElevation = elevation.coerceIn(0.dp, 6.dp)
    val shadowMod = if (safeElevation > 0.dp) {
        val shadowSpot = if (isAccent) scheme.primary.copy(alpha = 0.24f) else Color.Black.copy(alpha = if (isDark) 0.40f else 0.16f)
        val shadowAmbient = Color.Black.copy(alpha = if (isDark) 0.30f else 0.10f)
        Modifier.shadow(
            elevation = safeElevation,
            shape = shape,
            clip = false,
            ambientColor = shadowAmbient,
            spotColor = shadowSpot,
        )
    } else {
        Modifier
    }

    val rimBrush = remember(rimStart, rimMid, rimEnd) {
        Brush.verticalGradient(colors = listOf(rimStart, rimMid, rimEnd))
    }

    return this
        .then(shadowMod)
        .clip(shape)
        .drawWithCache {
            val w = size.width.coerceAtLeast(1f)
            val h = size.height.coerceAtLeast(1f)
            val fillBrush = Brush.linearGradient(
                colors = listOf(topSheenColor, midColor, bottomColor),
                start = Offset.Zero,
                end = Offset(w, h),
            )
            val specBrush = Brush.verticalGradient(
                colors = listOf(specTopColor, Color.Transparent),
                startY = 0f,
                endY = h * 0.52f,
            )
            val bounceBrush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, bounceColor),
                startY = h * 0.62f,
                endY = h,
            )
            val specTopLeft = Offset(w * 0.06f, h * 0.05f)
            val specSize = Size(w * 0.88f, h * 0.42f)
            val specRadius = CornerRadius(h * 0.45f, h * 0.45f)
            val bounceTopLeft = Offset(w * 0.12f, h * 0.60f)
            val bounceSize = Size(w * 0.76f, h * 0.34f)
            val bounceRadius = CornerRadius(h * 0.35f, h * 0.35f)

            onDrawWithContent {
                drawRect(brush = fillBrush)
                drawRoundRect(
                    brush = specBrush,
                    topLeft = specTopLeft,
                    size = specSize,
                    cornerRadius = specRadius,
                )
                drawRoundRect(
                    brush = bounceBrush,
                    topLeft = bounceTopLeft,
                    size = bounceSize,
                    cornerRadius = bounceRadius,
                )
                drawContent()
            }
        }
        .border(BorderStroke(1.2.dp, rimBrush), shape)
}

/**
 * Circular or rounded liquid glass container for icons (badges, empty states, section icons).
 * Defaults to zero elevation shadow to avoid expensive offscreen RenderNode allocations in lists.
 */
@Composable
fun LiquidGlassIconBox(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape = CircleShape,
    isAccent: Boolean = true,
    tintColor: Color? = null,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .liquidGlass(
                shape = shape,
                isAccent = isAccent,
                elevation = elevation,
                tintColor = tintColor,
            ),
        content = content,
    )
}

/**
 * Interactive liquid glass circular icon button (>= 48.dp touch target) with spring press scale.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    isAccent: Boolean = false,
    tintColor: Color? = null,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "glassButtonScale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                val safeScale = scale.coerceAtLeast(0.5f)
                scaleX = safeScale
                scaleY = safeScale
            }
            .size(size.coerceAtLeast(48.dp))
            .liquidGlass(
                shape = CircleShape,
                isAccent = isAccent,
                elevation = if (pressed) 0.dp else elevation,
                tintColor = tintColor,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        content = content,
    )
}

/**
 * Floating row of individual detached liquid-glass navigation orbs (no connecting bar).
 * Selected tab fluidly expands into a translucent glass capsule displaying its label.
 */
@Composable
fun FloatingLiquidGlassNavBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppTab.entries.forEach { tab ->
            val isSelected = currentTab == tab
            LiquidGlassNavOrb(
                tab = tab,
                isSelected = isSelected,
                onClick = { onSelectTab(tab) },
            )
        }
    }
}

@Composable
private fun LiquidGlassNavOrb(
    tab: AppTab,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.91f
            isSelected -> 1.03f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "navOrbScale",
    )
    val horizontalPad by animateDpAsState(
        targetValue = if (isSelected) 18.dp else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "navOrbPad",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) scheme.primary else scheme.onSurface,
        label = "navOrbTint",
    )

    val shape = RoundedCornerShape(28.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                val safeScale = scale.coerceAtLeast(0.5f)
                scaleX = safeScale
                scaleY = safeScale
            }
            .height(56.dp)
            .widthIn(min = 56.dp)
            .liquidGlass(
                shape = shape,
                isAccent = isSelected,
                elevation = if (isSelected) 6.dp else 4.dp,
            )
            .clickable(
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick,
            )
            .semantics {
                selected = isSelected
                contentDescription = tab.label
            }
            .testTag("nav_${tab.name.lowercase()}")
            .padding(horizontal = horizontalPad.coerceAtLeast(0.dp)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp),
            )
            AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn() + expandHorizontally(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                ),
                exit = fadeOut() + shrinkHorizontally(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                ),
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
