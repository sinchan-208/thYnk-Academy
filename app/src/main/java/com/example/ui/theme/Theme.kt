package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

object BrandColors {
    // Core 2-Color Luxury Palette: Indigo Dye (#003960) & Eggshell Tones (#EFE7D1)
    val IndigoDye = Color(0xFF003960)
    val IndigoDyeElevated = Color(0xFF0A4B78)
    val IndigoDyeDeep = Color(0xFF002744)
    val IndigoDyeSoft = Color(0xFF2D5D7E)
    val IndigoDyeMist = Color(0xFF53758D)
    val IndigoDyeLight = Color(0xFF88A4B8)
    val Eggshell = Color(0xFFEFE7D1)
    val EggshellSoft = Color(0xFFF7F2E4)
    val EggshellMist = Color(0xFFF2ECDB)
    val EggshellDeep = Color(0xFFE1D7BD)

    // Harmonized palette aliases mapped cleanly to Indigo Dye & Eggshell Tones (zero breaking renames)
    val Burgundy = IndigoDyeDeep
    val BurgundyHover = IndigoDyeElevated
    val OxfordNavy = IndigoDye
    val OxfordNavyElevated = IndigoDyeElevated
    val SteelBlue = IndigoDyeSoft
    val SteelBlueDark = IndigoDyeDeep
    val SteelBlueLight = IndigoDyeLight
    val WarmIvory = Eggshell
    val WarmIvorySoft = EggshellSoft
    val WarmIvoryMist = EggshellMist

    val Onyx = IndigoDye
    val OnyxElevated = IndigoDyeElevated
    val OnyxSoft = IndigoDyeSoft
    val BlueSlate = IndigoDyeSoft
    val BlueSlateDark = IndigoDyeDeep
    val BlueSlateLight = IndigoDyeLight
    val AlabasterGrey = Eggshell
    val AlabasterSoft = EggshellSoft
    val AlabasterMist = EggshellMist

    // Core structural tokens mapped to Indigo Dye #003960
    val DeepNavy = IndigoDye
    val DeepNavyElevated = IndigoDyeElevated
    val RoyalNavy = IndigoDye
    val RoyalNavyElevated = IndigoDyeElevated
    val AquaIce = Eggshell
    val AquaIceSoft = EggshellSoft
    val PureWhite = Color(0xFFFFFFFF)
    val OceanTeal = IndigoDyeSoft
    val OceanTealHover = IndigoDyeElevated

    // Primary Action & Signature Accent Tokens mapped to Indigo Dye #003960
    val Crimson = IndigoDye
    val CrimsonDark = IndigoDyeDeep
    val CrimsonHover = IndigoDyeElevated

    // Secondary Accent Tokens mapped to Indigo Soft & Eggshell Tones #EFE7D1
    val RoyalGold = IndigoDyeSoft
    val RoyalGoldBright = Eggshell
    val RoyalGoldSurface = EggshellSoft

    // Matte Eggshell Tones Surfaces for backgrounds & opaque modals
    val WarmParchment = Eggshell
    val CardCream = EggshellSoft
    val InputCream = EggshellMist
    val BorderCream = Color(0xFFD3C8AC)
    val InkPrimary = IndigoDye
    val InkSecondary = IndigoDyeSoft
    val InkMuted = IndigoDyeMist
    val OutlineSubtle = Color(0xFFD0C5AA)
    val OutlineStrong = IndigoDye

    // High-contrast luminous tokens for dark Indigo Dye surfaces
    val OnNavyPrimary = PureWhite
    val OnNavyAccent = Eggshell
    val OnNavySuccess = Color(0xFF4ADE80)
    val OnNavyHighlight = Color(0xFFF7D782)
    val OnNavyDanger = Color(0xFFFCA5A5)
    val OnNavyMuted = Color(0xFFD8E4EC)

    // Semantic Attendance & Progress Status Colors (preserved for instant clarity)
    val EmeraldSuccess = Color(0xFF16A34A)
    val EmeraldDark = Color(0xFF15803D)
    val EmeraldSurface = Color(0xFFDCFCE7)
    val AmberWarning = Color(0xFFEAB308)
    val AmberDark = Color(0xFFB45309)
    val AmberOnFill = Color(0xFF111827)
    val RedAbsentBg = Color(0xFFDC2626)
    val RedAbsentSurface = Color(0xFFFEE2E2)
    val YellowLateSurface = Color(0xFFFEF3C7)
    val BrightBadgeSurface = PureWhite
    val BrightBadgeBlackInk = IndigoDye
    val BrightBadgeRedInk = Color(0xFFDC2626)

    // 25% translucent matte finish opacity constant for secondary layers (75% opaque)
    const val SECONDARY_MATTE_ALPHA = 0.75f
}

/**
 * Reusable diagonal gradients blending the luxury 2-color palette:
 * Indigo Dye (#003960) and Eggshell Tones (#EFE7D1).
 */
object ObsidianChrome {
    /** Rich Indigo Dye -> Soft Indigo -> Eggshell gradient for flagship accents. */
    fun chromeGradient(
        alpha: Float = 1f,
        topRightToBottomLeft: Boolean = true
    ): Brush {
        val stops = listOf(
            0.0f to BrandColors.IndigoDyeDeep.copy(alpha = alpha),
            0.42f to BrandColors.IndigoDye.copy(alpha = alpha),
            0.78f to BrandColors.IndigoDyeSoft.copy(alpha = alpha),
            1.0f to BrandColors.Eggshell.copy(alpha = alpha * 0.94f)
        )
        return if (topRightToBottomLeft) {
            Brush.linearGradient(
                colorStops = stops.toTypedArray(),
                start = Offset(Float.POSITIVE_INFINITY, 0f),
                end = Offset(0f, Float.POSITIVE_INFINITY)
            )
        } else {
            Brush.linearGradient(
                colorStops = stops.toTypedArray(),
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        }
    }

    /** Deep Indigo Dye matte gradient ensuring crisp white/eggshell text contrast on hero banners & KPI tiles. */
    fun darkChromeMatteGradient(alpha: Float = 0.92f): Brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandColors.IndigoDyeDeep.copy(alpha = alpha),
            0.52f to BrandColors.IndigoDye.copy(alpha = alpha),
            0.84f to BrandColors.IndigoDyeElevated.copy(alpha = alpha * 0.96f),
            1.0f to BrandColors.IndigoDyeSoft.copy(alpha = alpha * 0.92f)
        ),
        start = Offset(Float.POSITIVE_INFINITY, 0f),
        end = Offset(0f, Float.POSITIVE_INFINITY)
    )

    /** Top/bottom navigation bar strip gradient in rich Indigo Dye (#003960). */
    fun chromeBarGradient(): Brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandColors.IndigoDyeDeep,
            0.54f to BrandColors.IndigoDye,
            1.0f to BrandColors.IndigoDyeElevated
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    /** Luminous light Eggshell Tones (#EFE7D1) backdrop gradient with whisper-soft Indigo mist. */
    fun ambientCanvasGradient(): Brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandColors.EggshellSoft,
            0.54f to BrandColors.Eggshell,
            0.84f to BrandColors.EggshellDeep,
            1.0f to BrandColors.IndigoDye.copy(alpha = 0.14f)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    /**
     * 100% opaque, ultra-matte Eggshell Tones surface gradient for all modals, popups, dialogs,
     * and overlays so zero text or graphics underneath ever bleed through.
     */
    fun opaqueMatteCardGradient(): Brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandColors.EggshellSoft,
            0.58f to BrandColors.Eggshell,
            1.0f to BrandColors.EggshellDeep
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    /**
     * Darker 25% translucent matte secondary layer card gradient (`alpha = 0.75f` core fill)
     * in rich Indigo Dye (#003960) blending through Indigo Elevated (#0A4B78) & Deep Indigo (#002744).
     */
    fun secondaryMatteCardGradient(): Brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandColors.IndigoDye.copy(alpha = 0.78f),
            0.54f to BrandColors.IndigoDyeElevated.copy(alpha = BrandColors.SECONDARY_MATTE_ALPHA),
            0.86f to BrandColors.IndigoDye.copy(alpha = 0.74f),
            1.0f to BrandColors.IndigoDyeDeep.copy(alpha = 0.76f)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    /** Delicate translucent-only hairline rim for light matte Eggshell surfaces/popups. */
    fun matteLightBorderBrush(): Brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandColors.PureWhite.copy(alpha = 0.40f),
            0.5f to BrandColors.IndigoDyeSoft.copy(alpha = 0.16f),
            1.0f to BrandColors.IndigoDye.copy(alpha = 0.10f)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    /** Delicate translucent-only hairline rim for darker 25% translucent Indigo Dye cards & hero banners. */
    fun matteDarkBorderBrush(): Brush = Brush.linearGradient(
        colorStops = arrayOf(
            0.0f to BrandColors.Eggshell.copy(alpha = 0.28f),
            0.5f to BrandColors.IndigoDyeLight.copy(alpha = 0.18f),
            1.0f to BrandColors.Eggshell.copy(alpha = 0.08f)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
}

val MontserratFamily = FontFamily(
    Font(R.font.montserrat, FontWeight.Normal),
    Font(R.font.montserrat, FontWeight.Medium),
    Font(R.font.montserrat, FontWeight.SemiBold),
    Font(R.font.montserrat, FontWeight.Bold),
    Font(R.font.montserrat, FontWeight.ExtraBold)
)

// Unified typography aliases so all components render consistently in Montserrat
val PlayfairDisplayFamily = MontserratFamily
val PlusJakartaSansFamily = MontserratFamily
val InterFamily = MontserratFamily
val DmSansFamily = MontserratFamily
val JetBrainsMonoFamily = MontserratFamily

private val ThynkColorScheme = lightColorScheme(
    primary = BrandColors.IndigoDye,
    onPrimary = BrandColors.Eggshell,
    primaryContainer = BrandColors.Eggshell,
    onPrimaryContainer = BrandColors.IndigoDye,
    secondary = BrandColors.IndigoDyeDeep,
    onSecondary = BrandColors.PureWhite,
    secondaryContainer = BrandColors.EggshellSoft,
    onSecondaryContainer = BrandColors.IndigoDye,
    tertiary = BrandColors.IndigoDyeSoft,
    onTertiary = BrandColors.PureWhite,
    background = BrandColors.Eggshell,
    onBackground = BrandColors.IndigoDye,
    surface = BrandColors.EggshellSoft,
    onSurface = BrandColors.IndigoDye,
    surfaceVariant = BrandColors.EggshellMist,
    onSurfaceVariant = BrandColors.IndigoDyeSoft,
    outline = BrandColors.IndigoDye,
    outlineVariant = BrandColors.OutlineSubtle,
    error = BrandColors.RedAbsentBg,
    onError = BrandColors.PureWhite
)

private val ThynkTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = MontserratFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )
)

private val ThynkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun ThynkAcademyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ThynkColorScheme,
        typography = ThynkTypography,
        shapes = ThynkShapes,
        content = content
    )
}
