package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

object BrandColors {
    val Crimson = Color(0xFFCD0046)
    val CrimsonDark = Color(0xFF9E0036)
    val CrimsonHover = Color(0xFFA60039)
    val WarmParchment = Color(0xFFF6F0D8)
    val CardCream = Color(0xFFFFFAE5)
    val InputCream = Color(0xFFF4EED4)
    val BorderCream = Color(0xFFEBE3C3)
    val InkPrimary = Color(0xFF0F172A)
    val InkSecondary = Color(0xFF334155)
    val InkMuted = Color(0xFF475569)
    val OutlineSubtle = Color(0x260F172A) // 15% slate-900
    val OutlineStrong = Color(0x330F172A) // 20% slate-900
    val EmeraldSuccess = Color(0xFF047857)
    val EmeraldDark = Color(0xFF064E3B)
    val EmeraldSurface = Color(0xFFECFDF5)
    val AmberWarning = Color(0xFFB45309)
    val AmberDark = Color(0xFF78350F)
}

val DynaPuffFamily = FontFamily(
    Font(R.font.dynapuff, FontWeight.Normal),
    Font(R.font.dynapuff, FontWeight.Bold)
)

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

val DmSansFamily = FontFamily(
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.SemiBold),
    Font(R.font.dm_sans, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

private val ThynkColorScheme = lightColorScheme(
    primary = BrandColors.Crimson,
    onPrimary = Color.White,
    primaryContainer = Color(0x1FCD0046),
    onPrimaryContainer = BrandColors.CrimsonDark,
    secondary = BrandColors.CrimsonDark,
    onSecondary = Color.White,
    secondaryContainer = BrandColors.InputCream,
    onSecondaryContainer = BrandColors.InkPrimary,
    tertiary = BrandColors.EmeraldSuccess,
    onTertiary = Color.White,
    background = BrandColors.WarmParchment,
    onBackground = BrandColors.InkPrimary,
    surface = BrandColors.CardCream,
    onSurface = BrandColors.InkPrimary,
    surfaceVariant = BrandColors.InputCream,
    onSurfaceVariant = BrandColors.InkSecondary,
    outline = BrandColors.OutlineStrong,
    outlineVariant = BrandColors.OutlineSubtle,
    error = BrandColors.CrimsonDark,
    onError = Color.White
)

private val ThynkTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

private val ThynkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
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
