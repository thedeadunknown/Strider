package com.strider.browser.ui.components

import android.util.Log
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

/** Exact ColorOS/OxygenOS-style easing & durations ported from LastWave-Native (9f7a493). */
object StriderPageMotion {
    val PageSlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val PageSlideDurationMs = 390
    const val PageCommitDurationMs = 310
    const val ParallaxRatio = 0.25f

    fun pageSlideFloatSpec(durationMillis: Int = PageSlideDurationMs) = tween<Float>(
        durationMillis = durationMillis,
        easing = PageSlideEasing,
    )

    fun pageSlideCommitSpec() = tween<Float>(
        durationMillis = PageCommitDurationMs,
        easing = FastOutSlowInEasing,
    )
}

internal data class PredictiveBackTransform(
    val translationX: Float,
    val cornerRadius: Dp,
)

internal fun computePredictiveBackTransform(
    progress: Float,
    widthPx: Float,
): PredictiveBackTransform {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f) {
        return PredictiveBackTransform(
            translationX = 0f,
            cornerRadius = 0.dp,
        )
    }
    val cornerFraction = (p * 4f).coerceIn(0f, 1f)
    return PredictiveBackTransform(
        translationX = widthPx.coerceAtLeast(1f) * 0.85f * p,
        cornerRadius = lerp(0.dp, 28.dp, cornerFraction),
    )
}

/**
 * Port of LastWave-Native's working PredictiveBackScreen:
 * - When [predictiveEnabled] is true: uses [PredictiveBackHandler] to slide the full-height
 *   rounded card interactively left-to-right with elevation + underlying parallax + fading scrim.
 * - When [predictiveEnabled] is false: uses [BackHandler] so the screen stays still during
 *   the swipe and plays a classic smooth horizontal slide on release.
 */
@Composable
fun PredictiveBackScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    predictiveEnabled: Boolean = true,
    cardBackgroundColor: Color = Color.Transparent,
    resetKey: Any? = Unit,
    onProgress: ((Float) -> Unit)? = null,
    onPredictiveCommit: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val commitExit = remember { Animatable(0f) }
    val gestureScope = rememberCoroutineScope()
    var resetJob by remember { mutableStateOf<Job?>(null) }
    var committing by remember { mutableStateOf(false) }

    val latestOnBack by rememberUpdatedState(onBack)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnPredictiveCommit by rememberUpdatedState(onPredictiveCommit)
    val interactiveEnabled = enabled && predictiveEnabled

    val notifyProgress: (Float) -> Unit = { value ->
        latestOnProgress?.invoke(value)
    }

    LaunchedEffect(interactiveEnabled, resetKey) {
        if (!committing && (!interactiveEnabled || progress.value > 0f || commitExit.value > 0f)) {
            progress.snapTo(0f)
            commitExit.snapTo(0f)
            notifyProgress(0f)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (progress.value > 0f || commitExit.value > 0f || committing) {
                notifyProgress(0f)
            }
        }
    }

    BackHandler(enabled = enabled && !predictiveEnabled) {
        latestOnBack()
    }

    PredictiveBackHandler(enabled = interactiveEnabled) { backEvents ->
        resetJob?.cancelAndJoin()
        resetJob = null
        committing = false
        commitExit.snapTo(0f)
        var committed = false
        var hadDragProgress = false
        try {
            backEvents.collect { event: BackEventCompat ->
                if (event.progress > 0f) {
                    hadDragProgress = true
                }
                Log.d("StriderPB", "progress=${event.progress} edge=${event.swipeEdge} touchX=${event.touchX}")
                progress.snapTo(event.progress.coerceIn(0f, 1f))
                notifyProgress(event.progress.coerceIn(0f, 1f))
            }
            committed = true
            Log.d("StriderPB", "commit hadDragProgress=$hadDragProgress progress=${progress.value}")
            if (hadDragProgress) {
                // Smoothly slide the opaque rounded card all the way off-screen before popping.
                committing = true
                val startProgress = progress.value
                commitExit.animateTo(1f, StriderPageMotion.pageSlideCommitSpec()) {
                    notifyProgress(startProgress + (1f - startProgress) * value)
                }
                notifyProgress(1f)
                latestOnPredictiveCommit?.invoke()
                latestOnBack()
                gestureScope.launch {
                    withFrameNanos { }
                    withFrameNanos { }
                    progress.snapTo(0f)
                    commitExit.snapTo(0f)
                    notifyProgress(0f)
                    committing = false
                }
            } else {
                latestOnBack()
                progress.snapTo(0f)
                commitExit.snapTo(0f)
                notifyProgress(0f)
                committing = false
            }
        } finally {
            if (!committed && progress.value > 0f) {
                Log.d("StriderPB", "cancel progress=${progress.value}")
                resetJob = gestureScope.launch {
                    progress.animateTo(0f, StriderPageMotion.pageSlideFloatSpec()) {
                        notifyProgress(value.coerceAtLeast(0f))
                    }
                    notifyProgress(0f)
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    val exit = commitExit.value
                    val ramp = (p * 4f).coerceIn(0f, 1f)
                    alpha = ramp * 0.22f * (1f - p) * (1f - exit)
                }
                .background(Color.Black),
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    val exit = commitExit.value
                    if (p > 0f || exit > 0f) {
                        val transform = computePredictiveBackTransform(
                            progress = p,
                            widthPx = size.width,
                        )
                        val targetExitX = size.width * 1.05f
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        translationX = transform.translationX + (targetExitX - transform.translationX) * exit
                        shape = RoundedCornerShape(transform.cornerRadius.coerceAtLeast(28.dp * exit))
                        clip = true
                        shadowElevation = 24f * (p * 4f).coerceIn(0f, 1f).coerceAtLeast(exit)
                    } else {
                        translationX = 0f
                        clip = false
                        shadowElevation = 0f
                    }
                }
                .then(if (cardBackgroundColor != Color.Transparent) Modifier.background(cardBackgroundColor) else Modifier),
        ) {
            content()
        }
    }
}
