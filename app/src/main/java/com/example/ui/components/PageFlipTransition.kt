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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.sin

/**
 * Balanced gentle S-curve: soft lift off the paper, clearly visible 3D mid-turn arc,
 * and a whisper-smooth deceleration settle calibrated for 60Hz–240Hz displays.
 */
private val GentlePageFlipEasing = CubicBezierEasing(0.32f, 0.02f, 0.18f, 1.0f)

/**
 * Physical 3D page-flip transition container powered by Compose `Transition` +
 * GPU-only `graphicsLayer` transforms and `drawWithContent` paper lighting/shadows.
 *
 * Keeps pages inside a single `key(page)` loop so incoming pages are never destroyed
 * or recomposed when the outgoing page finishes leaving, preventing frame drops.
 */
@Composable
fun <T> PageFlipContainer(
    targetState: T,
    orderProvider: (T) -> Int,
    modifier: Modifier = Modifier,
    durationMillis: Int = 620,
    pageBackground: Color = Color.Unspecified,
    content: @Composable (T) -> Unit
) {
    var activeTarget by remember { mutableStateOf(targetState) }
    var outgoingPage by remember { mutableStateOf<T?>(null) }
    var isForward by remember { mutableStateOf(true) }
    var step by remember { mutableIntStateOf(0) }
    var startValue by remember { mutableFloatStateOf(0f) }

    val transition = updateTransition(targetState = step, label = "page_flip_step")
    val rawAnimState = transition.animateFloat(
        transitionSpec = {
            tween(durationMillis = durationMillis, easing = GentlePageFlipEasing)
        },
        label = "page_flip_raw"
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
                val isFlippingTransition = exitingPage != null && exitingPage != incomingPage
                val isIncoming = page == incomingPage

                val pageModifier = if (!isFlippingTransition) {
                    Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                } else if (isForward) {
                    if (isIncoming) {
                        // Next page rests underneath and smoothly rises out of the cast shadow
                        Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                val p = progressProvider()
                                val scale = 0.945f + 0.055f * p
                                scaleX = scale
                                scaleY = scale
                                translationX = size.width * 0.055f * (1f - p)
                                alpha = 0.72f + 0.28f * p
                            }
                            .drawWithContent {
                                drawContent()
                                val p = progressProvider()
                                val shadowFade = (1f - p).coerceIn(0f, 1f)
                                if (shadowFade > 0.004f) {
                                    // Sweeping shadow cast behind the turning sheet's right edge
                                    val edgeX = ((1f - p) * size.width * 0.85f).coerceIn(1f, size.width)
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.28f * shadowFade),
                                                Color.Black.copy(alpha = 0.14f * shadowFade),
                                                Color.Transparent
                                            ),
                                            startX = 0f,
                                            endX = edgeX
                                        ),
                                        size = Size(edgeX, size.height)
                                    )
                                }
                            }
                    } else {
                        // Current page lifts and turns gently leftward around the binding spine
                        Modifier
                            .fillMaxSize()
                            .zIndex(2f)
                            .graphicsLayer {
                                val p = progressProvider()
                                cameraDistance = 16f
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                rotationY = -92f * p
                                translationX = -size.width * 0.045f * p
                                val liftScale = 1f - 0.03f * p
                                scaleX = liftScale
                                scaleY = liftScale
                                // Hold crisp through the flip arc, fade gently only near 90° edge-on
                                alpha = if (p < 0.72f) 1f else (1f - ((p - 0.72f) / 0.26f)).coerceIn(0f, 1f)
                            }
                            .drawWithContent {
                                drawContent()
                                val p = progressProvider()
                                val wave = sin(p * PI).toFloat().coerceIn(0f, 1f)
                                if (wave > 0.004f) {
                                    // Paper crease highlight + soft curving page shadow
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Black.copy(alpha = 0.08f * wave),
                                                0.18f to Color.White.copy(alpha = 0.10f * wave),
                                                0.75f to Color.Black.copy(alpha = 0.06f * wave),
                                                1.0f to Color.Black.copy(alpha = 0.20f * wave)
                                            ),
                                            startX = 0f,
                                            endX = size.width
                                        )
                                    )
                                    // Crisp illuminated paper edge along the turning right side
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.65f * wave),
                                        start = Offset(size.width - 2f, 0f),
                                        end = Offset(size.width - 2f, size.height),
                                        strokeWidth = 4f
                                    )
                                }
                            }
                    }
                } else {
                    if (isIncoming) {
                        // Returning (previous) page folds smoothly back down from the left spine
                        Modifier
                            .fillMaxSize()
                            .zIndex(2f)
                            .graphicsLayer {
                                val p = progressProvider()
                                val inv = 1f - p
                                cameraDistance = 16f
                                transformOrigin = TransformOrigin(0f, 0.5f)
                                rotationY = -92f * inv
                                translationX = -size.width * 0.045f * inv
                                val liftScale = 0.97f + 0.03f * p
                                scaleX = liftScale
                                scaleY = liftScale
                                alpha = if (p > 0.28f) 1f else ((p - 0.02f) / 0.26f).coerceIn(0f, 1f)
                            }
                            .drawWithContent {
                                drawContent()
                                val p = progressProvider()
                                val wave = sin(p * PI).toFloat().coerceIn(0f, 1f)
                                if (wave > 0.004f) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Black.copy(alpha = 0.08f * wave),
                                                0.18f to Color.White.copy(alpha = 0.10f * wave),
                                                0.75f to Color.Black.copy(alpha = 0.06f * wave),
                                                1.0f to Color.Black.copy(alpha = 0.20f * wave)
                                            ),
                                            startX = 0f,
                                            endX = size.width
                                        )
                                    )
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.65f * wave),
                                        start = Offset(size.width - 2f, 0f),
                                        end = Offset(size.width - 2f, size.height),
                                        strokeWidth = 4f
                                    )
                                }
                            }
                    } else {
                        // Current page settles softly underneath as the previous page folds back over it
                        Modifier
                            .fillMaxSize()
                            .zIndex(1f)
                            .graphicsLayer {
                                val p = progressProvider()
                                val scale = 1f - 0.055f * p
                                scaleX = scale
                                scaleY = scale
                                translationX = size.width * 0.055f * p
                                alpha = 1f - 0.28f * p
                            }
                            .drawWithContent {
                                drawContent()
                                val p = progressProvider()
                                val shadowStrength = (p * (1f - 0.2f * p)).coerceIn(0f, 1f)
                                if (shadowStrength > 0.004f) {
                                    val edgeX = (p * size.width * 0.85f).coerceIn(1f, size.width)
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.28f * shadowStrength),
                                                Color.Black.copy(alpha = 0.14f * shadowStrength),
                                                Color.Transparent
                                            ),
                                            startX = 0f,
                                            endX = edgeX
                                        ),
                                        size = Size(edgeX, size.height)
                                    )
                                }
                            }
                    }
                }

                PageSlot(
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
private fun PageSlot(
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
