package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlinx.coroutines.flow.first

/**
 * Silky exponential deceleration curve tuned for 120Hz-240Hz high-refresh displays:
 * immediate velocity response with a weightless, jitter-free glide settle.
 */
private val SilkyGlideEasing = CubicBezierEasing(0.12f, 0.96f, 0.22f, 1.0f)

/**
 * Pure GPU-composited horizontal gliding transition container (`translationX` + subtle parallax
 * `scale` + soft `alpha`) with zero per-frame Canvas allocations or 3D rotations so frame times
 * stay well under 4ms on 240Hz panels.
 */
@Composable
fun <T> SmoothGlideContainer(
    targetState: T,
    orderProvider: (T) -> Int,
    modifier: Modifier = Modifier,
    durationMillis: Int = 260,
    pageBackground: Color = Color.Unspecified,
    content: @Composable (T) -> Unit
) {
    var activeTarget by remember { mutableStateOf(targetState) }
    var outgoingPage by remember { mutableStateOf<T?>(null) }
    var isForward by remember { mutableStateOf(true) }
    var step by remember { mutableIntStateOf(0) }
    var startValue by remember { mutableFloatStateOf(0f) }

    val transition = updateTransition(targetState = step, label = "smooth_glide_step")
    val rawAnimState = transition.animateFloat(
        transitionSpec = {
            tween(durationMillis = durationMillis, easing = SilkyGlideEasing)
        },
        label = "smooth_glide_raw"
    ) { it.toFloat() }

    LaunchedEffect(targetState) {
        if (targetState != activeTarget) {
            isForward = orderProvider(targetState) >= orderProvider(activeTarget)
            outgoingPage = activeTarget
            activeTarget = targetState
            startValue = rawAnimState.value
            step += 1
        }
    }

    LaunchedEffect(step) {
        if (step > 0 && outgoingPage != null) {
            snapshotFlow {
                transition.currentState == transition.targetState && !transition.isRunning
            }.first { it }
            outgoingPage = null
        }
    }

    val incomingPage = activeTarget
    val exitingPage = outgoingPage
    val visiblePages = remember(exitingPage, incomingPage) {
        if (exitingPage != null && exitingPage != incomingPage) {
            listOf(exitingPage, incomingPage)
        } else {
            listOf(incomingPage)
        }
    }

    val progressProvider = remember(exitingPage, incomingPage, step, startValue) {
        {
            if (exitingPage == null) {
                1f
            } else {
                val span = (step.toFloat() - startValue).let { if (it <= 0.0001f) 1f else it }
                ((rawAnimState.value - startValue) / span).coerceIn(0f, 1f)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        visiblePages.forEach { page ->
            key(page) {
                val isGliding = exitingPage != null && exitingPage != incomingPage
                val isIncoming = page == incomingPage

                val pageModifier = if (!isGliding) {
                    Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                } else if (isForward) {
                    if (isIncoming) {
                        Modifier
                            .fillMaxSize()
                            .zIndex(2f)
                            .graphicsLayer {
                                val p = progressProvider()
                                translationX = size.width * 0.24f * (1f - p)
                                val s = 0.988f + 0.012f * p
                                scaleX = s
                                scaleY = s
                                alpha = (p / 0.55f).coerceIn(0f, 1f)
                            }
                    } else {
                        Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                val p = progressProvider()
                                translationX = -size.width * 0.14f * p
                                val s = 1f - 0.012f * p
                                scaleX = s
                                scaleY = s
                                alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                            }
                    }
                } else {
                    if (isIncoming) {
                        Modifier
                            .fillMaxSize()
                            .zIndex(2f)
                            .graphicsLayer {
                                val p = progressProvider()
                                translationX = -size.width * 0.22f * (1f - p)
                                val s = 0.988f + 0.012f * p
                                scaleX = s
                                scaleY = s
                                alpha = (p / 0.55f).coerceIn(0f, 1f)
                            }
                    } else {
                        Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                val p = progressProvider()
                                translationX = size.width * 0.18f * p
                                val s = 1f - 0.012f * p
                                scaleX = s
                                scaleY = s
                                alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                            }
                    }
                }

                GlideSlot(
                    pageBackground = pageBackground,
                    modifier = pageModifier
                ) {
                    content(page)
                }
            }
        }
    }
}

@Composable
private fun GlideSlot(
    pageBackground: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bgModifier = if (pageBackground != Color.Unspecified) {
        modifier.background(pageBackground)
    } else {
        modifier
    }
    Box(modifier = bgModifier) {
        content()
    }
}
