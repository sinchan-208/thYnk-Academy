package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandColors
import com.example.ui.theme.ObsidianChrome

/**
 * Tracks whether child composables sit on a dark 25% translucent matte card
 * (`true`) vs. a light opaque popup/backdrop (`false`) so shared form labels
 * and charts automatically maintain crisp contrast.
 */
val LocalOnDarkSurface = compositionLocalOf { false }

/**
 * Cached deterministic 128x128 tileable monochrome micro-grain texture
 * simulating finely milled matte stone/paper across backdrops and cards.
 */
private val microGrainImageBitmap: ImageBitmap by lazy {
    val size = 128
    val pixels = IntArray(size * size)
    var seed = 0x51A7C3D9
    for (i in pixels.indices) {
        // Fast xorshift32 PRNG for uniform tiny grains
        seed = seed xor (seed shl 13)
        seed = seed xor (seed ushr 17)
        seed = seed xor (seed shl 5)
        val isBright = (seed and 1) == 0
        val intensity = (seed ushr 1) and 0xFF
        val alpha = (intensity * 100) / 255 // subtle varied speckle alpha
        val rgb = if (isBright) 0xFFFFFF else 0x0A1422
        pixels[i] = (alpha shl 24) or rgb
    }
    Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private val microGrainBrush: ShaderBrush by lazy {
    ShaderBrush(
        ImageShader(
            image = microGrainImageBitmap,
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated
        )
    )
}

private fun DrawScope.drawMicroGrain(alpha: Float) {
    drawRect(brush = microGrainBrush, alpha = alpha)
}

/**
 * Light full-screen atmospheric backdrop dominated by Eggshell Tones (#EFE7D1 / #F7F2E4)
 * with whisper-soft Indigo Dye (#003960) contour sheen and very tiny matte micro-grains.
 */
fun Modifier.obsidianChromeBackdrop(): Modifier = this.drawBehind {
    // Luminous Eggshell Tones matte base
    drawRect(color = BrandColors.Eggshell)

    // Airy diagonal gradient keeping lighter Eggshell tones dominant
    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to BrandColors.EggshellSoft,
                0.50f to BrandColors.Eggshell,
                0.84f to BrandColors.EggshellDeep,
                1.0f to BrandColors.IndigoDye.copy(alpha = 0.14f)
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
    )

    // Soft top-right Eggshell highlight bloom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                BrandColors.EggshellSoft.copy(alpha = 0.92f),
                BrandColors.Eggshell.copy(alpha = 0.30f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.85f, size.height * 0.14f),
            radius = size.maxDimension * 0.68f
        )
    )

    // Subtle Indigo Dye ambient haze on lower-left so 25% translucent Indigo cards read richly
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                BrandColors.IndigoDye.copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = Offset(size.width * 0.12f, size.height * 0.82f),
            radius = size.maxDimension * 0.62f
        )
    )

    // Very tiny fine matte grain overlay
    drawMicroGrain(alpha = 0.048f)
}

/**
 * Deluxe single-layer darker 25% translucent matte surface (`alpha = 0.75f` core fill)
 * in Indigo Dye (#003960) with very tiny fine micro-grains and no double border or
 * shadow ghost underneath.
 */
fun Modifier.obsidianChromeMatteSurface(
    shape: Shape = RoundedCornerShape(16.dp),
    borderWidth: Dp = 0.dp
): Modifier = this
    .clip(shape)
    .background(brush = ObsidianChrome.secondaryMatteCardGradient(), shape = shape)
    .drawBehind {
        // Subtle Eggshell / Deep Indigo matte corner sheen
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to BrandColors.Eggshell.copy(alpha = 0.08f),
                    0.46f to Color.Transparent,
                    1.0f to BrandColors.IndigoDyeDeep.copy(alpha = 0.12f)
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )
        // Very tiny matte grain overlay
        drawMicroGrain(alpha = 0.062f)
    }

/**
 * Deluxe single-layer 25% translucent matte Indigo Dye bar surface (`alpha = 0.75f` core fill)
 * for the logged-in header, footer, and navigation rail with very tiny fine micro-grains
 * and no extra shadow sheet, border, or divider layer.
 */
fun Modifier.obsidianChromeBarSurface(): Modifier = this
    .background(brush = ObsidianChrome.secondaryMatteCardGradient())
    .drawBehind {
        // Subtle Eggshell / Deep Indigo matte sheen
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to BrandColors.Eggshell.copy(alpha = 0.08f),
                    0.46f to Color.Transparent,
                    1.0f to BrandColors.IndigoDyeDeep.copy(alpha = 0.12f)
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )
        // Very tiny matte grain overlay
        drawMicroGrain(alpha = 0.062f)
    }

/**
 * Deluxe single-layer Deep Indigo Dye matte gradient surface for hero cards and KPI tiles
 * with very tiny fine micro-grains and no double border or shadow ghost underneath.
 */
fun Modifier.obsidianChromeDarkSurface(
    shape: Shape = RoundedCornerShape(16.dp),
    borderWidth: Dp = 0.dp
): Modifier = this
    .clip(shape)
    .background(brush = ObsidianChrome.darkChromeMatteGradient(alpha = 0.90f), shape = shape)
    .drawBehind {
        // Subtle matte Eggshell corner sheen
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.65f to BrandColors.IndigoDyeLight.copy(alpha = 0.10f),
                    1.0f to BrandColors.Eggshell.copy(alpha = 0.12f)
                ),
                start = Offset(size.width, 0f),
                end = Offset(0f, size.height)
            )
        )
        drawMicroGrain(alpha = 0.06f)
    }

/**
 * Deluxe single-layered 25% translucent matte Indigo Dye card with very tiny micro-grains.
 * Renders directly as a single Box (no outer Surface shadow sheet and no extra border layer).
 * Sets `LocalOnDarkSurface = true` so shared child inputs and charts adapt text contrast.
 */
@Composable
fun ObsidianChromeMatteCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    shadowElevation: Dp = 0.dp,
    borderWidth: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    CompositionLocalProvider(LocalOnDarkSurface provides true) {
        Box(
            modifier = modifier.obsidianChromeMatteSurface(
                shape = shape,
                borderWidth = 0.dp
            ),
            content = content
        )
    }
}

/**
 * 100% opaque, ultra-matte Eggshell Tones surface specifically for dialogs, popups,
 * modals, and floating overlay windows so NO data beneath is ever visible through them.
 * Sets `LocalOnDarkSurface = false` so modal forms render dark text on light eggshell matte.
 */
@Composable
fun ObsidianChromeOpaqueMatteCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    shadowElevation: Dp = 14.dp,
    borderWidth: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        color = BrandColors.EggshellSoft,
        shape = shape,
        shadowElevation = shadowElevation,
        modifier = modifier
    ) {
        CompositionLocalProvider(LocalOnDarkSurface provides false) {
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(brush = ObsidianChrome.opaqueMatteCardGradient(), shape = shape)
                    .drawBehind {
                        drawMicroGrain(alpha = 0.036f)
                    },
                content = content
            )
        }
    }
}

/**
 * Deluxe single-layered dark Indigo Dye matte card for hero banners and KPI tiles.
 * Renders directly as a single Box with very tiny micro-grains (no shadow ghost or double border).
 */
@Composable
fun ObsidianChromeDarkCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    shadowElevation: Dp = 0.dp,
    borderWidth: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    CompositionLocalProvider(LocalOnDarkSurface provides true) {
        Box(
            modifier = modifier.obsidianChromeDarkSurface(
                shape = shape,
                borderWidth = 0.dp
            ),
            content = content
        )
    }
}
