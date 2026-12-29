package com.strider.browser.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.strider.browser.model.CornerStyle
import com.strider.browser.model.Notice
import com.strider.browser.ui.theme.LocalIsDarkTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical

val LocalPageBackdrop = compositionLocalOf<LayerBackdrop?> { null }
val LocalCornerStyle = compositionLocalOf { CornerStyle.SQUIRCLE }

@Composable
fun striderCornerRadius(squircleRadius: Dp): Dp = when (LocalCornerStyle.current) {
    CornerStyle.SQUIRCLE -> squircleRadius
    CornerStyle.RECTANGLE -> (squircleRadius * 0.25f).coerceIn(2.dp, 6.dp)
}

@Composable
fun striderShape(squircleRadius: Dp): Shape = when (LocalCornerStyle.current) {
    CornerStyle.SQUIRCLE -> RoundedRectangle(squircleRadius)
    CornerStyle.RECTANGLE -> RoundedCornerShape((squircleRadius * 0.25f).coerceIn(2.dp, 6.dp))
}

/** Native Miuix 0.9.5-rc06 blur backdrop matching KernelSU v3.3.2 BlurExt.kt. */
@Composable
fun rememberMiuixBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = colorScheme.surface)
}

/** Propagates vertical overscroll distance into MiuixScrollBehavior for GlassTopAppBar stretch. */
@Composable
fun Modifier.overScrollTopAppBar(scrollBehavior: ScrollBehavior): Modifier {
    val state = scrollBehavior.state
    val onOffsetChanged: (Float) -> Unit = remember(state) { { state.overscrollOffset = it } }
    return overScrollVertical(onOffsetChanged = onOffsetChanged)
}

/** Exact KernelSU v3.3.2 StatusTagMiuix pill badge. */
@Composable
fun StatusTagMiuix(
    label: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = modifier.background(
            color = backgroundColor,
            shape = striderShape(6.dp),
        ),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            text = label,
            color = contentColor,
            fontSize = 9.sp,
            fontWeight = FontWeight(750),
            maxLines = 1,
            softWrap = false,
        )
    }
}

enum class HeroTone {
    GREEN,
    BLUE,
    PURPLE,
    NEUTRAL,
}

/** Exact KernelSU v3.3.2 KernelHeroCard styled for Strider. */
@Composable
fun StriderHeroCard(
    title: String,
    subtitle: String,
    tag: String?,
    footer: String,
    icon: ImageVector,
    tone: HeroTone,
    onClick: (() -> Unit)? = null,
    footerContent: (@Composable () -> Unit)? = null,
) {
    val isDark = LocalIsDarkTheme.current
    val cardColor = when (tone) {
        HeroTone.GREEN -> when {
            isDynamicColor -> colorScheme.secondaryContainerVariant
            isDark -> Color(0xFF1A3825)
            else -> Color(0xFFDFFAE4)
        }
        HeroTone.BLUE -> when {
            isDynamicColor -> colorScheme.secondaryContainerVariant
            isDark -> Color(0xFF142A42)
            else -> Color(0xFFE3F0FF)
        }
        HeroTone.PURPLE -> when {
            isDynamicColor -> colorScheme.tertiaryContainer
            isDark -> Color(0xFF2B1E3E)
            else -> Color(0xFFF0E6FF)
        }
        HeroTone.NEUTRAL -> colorScheme.surfaceContainer
    }
    val contentColor = if (isDynamicColor && tone != HeroTone.NEUTRAL && tone != HeroTone.PURPLE) {
        colorScheme.onSecondaryContainerVariant
    } else if (isDynamicColor && tone == HeroTone.PURPLE) {
        colorScheme.onTertiaryContainer
    } else {
        colorScheme.onSurfaceContainer
    }
    val iconTint = when (tone) {
        HeroTone.GREEN -> if (isDynamicColor) colorScheme.primary.copy(alpha = 0.8f) else Color(0xFF36D167)
        HeroTone.BLUE -> if (isDynamicColor) colorScheme.primary.copy(alpha = 0.8f) else Color(0xFF3B8DF6)
        HeroTone.PURPLE -> if (isDynamicColor) colorScheme.onTertiaryContainer.copy(alpha = 0.8f) else Color(0xFFA78BFA)
        HeroTone.NEUTRAL -> colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f)
    }
    val tagBg = when (tone) {
        HeroTone.GREEN -> when {
            isDynamicColor -> colorScheme.tertiaryContainer
            isDark -> Color(0xFF315D3E)
            else -> Color(0xFFB8E8C5)
        }
        HeroTone.BLUE -> when {
            isDynamicColor -> colorScheme.tertiaryContainer
            isDark -> Color(0xFF23456B)
            else -> Color(0xFFC2DCFC)
        }
        HeroTone.PURPLE -> when {
            isDynamicColor -> colorScheme.secondaryContainerVariant
            isDark -> Color(0xFF443061)
            else -> Color(0xFFDDD0FA)
        }
        HeroTone.NEUTRAL -> colorScheme.surfaceVariant
    }
    val tagText = when (tone) {
        HeroTone.GREEN -> when {
            isDynamicColor -> colorScheme.onTertiaryContainer
            isDark -> Color(0xFFB8E8C5)
            else -> Color(0xFF164A29)
        }
        HeroTone.BLUE -> when {
            isDynamicColor -> colorScheme.onTertiaryContainer
            isDark -> Color(0xFFBEDBFF)
            else -> Color(0xFF163D6B)
        }
        HeroTone.PURPLE -> when {
            isDynamicColor -> colorScheme.onSecondaryContainerVariant
            isDark -> Color(0xFFE3D5FF)
            else -> Color(0xFF3B1F6B)
        }
        HeroTone.NEUTRAL -> colorScheme.onSurfaceVariantSummary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = striderCornerRadius(16.dp),
        colors = CardDefaults.defaultColors(
            color = cardColor,
            contentColor = contentColor,
        ),
        onClick = { onClick?.invoke() },
        showIndication = onClick != null,
        pressFeedbackType = PressFeedbackType.Tilt,
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(126.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(27.dp, 31.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Icon(
                    modifier = Modifier.size(110.dp),
                    imageVector = icon,
                    tint = iconTint,
                    contentDescription = null,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                Column {
                    Text(
                        text = title,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = subtitle,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (!tag.isNullOrBlank()) {
                            Spacer(Modifier.width(8.dp))
                            StatusTagMiuix(
                                label = tag,
                                backgroundColor = tagBg,
                                contentColor = tagText,
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                if (footerContent != null) {
                    footerContent()
                } else {
                    Text(
                        text = footer,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
fun BlurredTopBarContainer(
    backdrop: Backdrop?,
    blurEnabled: Boolean,
    blurDp: Int = 4,
    content: @Composable () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val surfaceColor = colorScheme.surface
    Box(
        modifier = if (backdrop != null && blurEnabled) {
            Modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    vibrancy()
                    blur(blurDp.dp.toPx())
                },
                highlight = { Highlight.Default.copy(alpha = 0f) },
                onDrawSurface = {
                    drawRect(surfaceColor.copy(alpha = if (isDark) 0.72f else 0.78f))
                },
            )
        } else {
            Modifier
        },
    ) {
        content()
    }
}

/** Floating reflective Liquid Glass capsule matching TrueColorOS's bottom bar aesthetic. */
@Composable
fun LiquidGlassPill(
    backdrop: Backdrop?,
    isDark: Boolean,
    blurEnabled: Boolean,
    blurIntensity: Int,
    liquidGlassEnabled: Boolean,
    height: Dp = 50.dp,
    tintOverride: Color? = null,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val isLightTheme = !isDark
    val blurRadius = (blurIntensity * 5f / 9f).coerceAtLeast(1f)
    val containerColor = tintOverride ?: when {
        backdrop == null -> if (isLightTheme) Color(0xFFF6F6F8).copy(alpha = 0.88f) else Color(0xFF1A1A1E).copy(alpha = 0.88f)
        !blurEnabled -> if (isLightTheme) Color(0xFFFFFFFF) else Color(0xFF1C1C1E)
        isLightTheme -> Color(0xFFFAFAFA).copy(alpha = 0.62f)
        else -> Color(0xFF141416).copy(alpha = 0.64f)
    }

    val surfaceModifier = if (backdrop != null) {
        modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { Capsule() },
            effects = {
                if (blurEnabled) {
                    vibrancy()
                    blur(blurRadius.dp.toPx())
                }
                if (liquidGlassEnabled) {
                    lens(16f.dp.toPx(), 20f.dp.toPx())
                }
            },
            highlight = {
                if (liquidGlassEnabled) Highlight.Default.copy(alpha = 0.85f)
                else Highlight.Default.copy(alpha = 0.22f)
            },
            shadow = {
                Shadow(
                    radius = 16.dp,
                    color = Color.Black.copy(alpha = if (isLightTheme) 0.12f else 0.38f),
                )
            },
            onDrawSurface = { drawRect(containerColor) },
        )
    } else {
        val rimBrush = Brush.verticalGradient(
            colors = if (isLightTheme) {
                listOf(Color.White.copy(alpha = 0.90f), Color.Black.copy(alpha = 0.10f))
            } else {
                listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f))
            },
        )
        modifier
            .shadow(
                elevation = 10.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f),
            )
            .clip(CircleShape)
            .background(containerColor)
            .border(0.75.dp, rimBrush, CircleShape)
    }

    Row(
        modifier = surfaceModifier
            .height(height)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Styled after KernelSU v3.3.2 WarningCard.kt (Error & Notice tones with Sink feedback). */
@Composable
fun NoticeCard(
    notice: Notice,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val bg = when {
        isDynamicColor && notice.isError -> colorScheme.errorContainer
        isDynamicColor -> colorScheme.tertiaryContainer
        isDark && notice.isError -> Color(0xFF310808)
        isDark -> Color(0xFF3E2F1B)
        notice.isError -> Color(0xFFF8E2E2)
        else -> Color(0xFFFFF0DB)
    }
    val fg = when {
        isDynamicColor && notice.isError -> colorScheme.onErrorContainer
        isDynamicColor -> colorScheme.onTertiaryContainer
        notice.isError -> Color(0xFFF72727)
        else -> Color(0xFFF5A623)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = striderCornerRadius(16.dp),
        colors = CardDefaults.defaultColors(color = bg, contentColor = fg),
        onClick = onDismiss,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = notice.text,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Dismiss",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = fg,
            )
        }
    }
}

class AppHaptics(private val view: View) {
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun tap() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun confirm() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(code)
    }
}

@Composable
fun rememberAppHaptics(): AppHaptics {
    val view = LocalView.current
    return remember(view) { AppHaptics(view) }
}

/**
 * Glass dialog matching BrowserMenuSheet's frosted Miuix blur, with smooth
 * slide-up / slide-down animations and reliable Back gesture dismissal.
 * Keep this composable mounted and toggle [show] so the closing animation always plays.
 */
@Composable
fun StriderGlassDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    backdrop: LayerBackdrop? = null,
    bottomPadding: Dp = 14.dp,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }

    LaunchedEffect(show) {
        if (show) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            )
        } else if (progress.value > 0f) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            )
        }
    }

    // Intercept system back button / back gesture cleanly while dialog is open.
    BackHandler(enabled = show) {
        onDismissRequest()
    }

    val p = progress.value
    if (!show && p <= 0.001f) return

    val dialogShape = striderShape(28.dp)
    val blurPx = with(density) { 24.dp.toPx() }
    val fillColor = if (backdrop != null) {
        colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.72f else 0.80f)
    } else {
        colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.96f else 0.98f)
    }
    val scrimAlpha = (if (isDark) 0.44f else 0.24f) * p.coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Dim scrim behind dialog
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    enabled = show,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                ),
        )
        // Bottom-anchored blurred dialog card that slides up on open and down on close
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = bottomPadding),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val travel = size.height + 64.dp.toPx()
                        translationY = travel * (1f - p.coerceIn(0f, 1f))
                    }
                    .then(
                        if (backdrop != null) {
                            Modifier.textureBlur(
                                backdrop = backdrop,
                                shape = dialogShape,
                                blurRadius = blurPx,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clip(dialogShape)
                    .background(fillColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    if (!summary.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = summary,
                            fontSize = 13.5.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    content()
                }
            }
        }
    }
}
