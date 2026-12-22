package com.gazahub.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.gazahub.app.R

/** Design tokens mirrored from the web panels. */
object AppColors {
    val Primary = Color(0xFF035297)
    val PrimaryDark = Color(0xFF023868)
    val Success = Color(0xFF42B769)
    val Background = Color(0xFFF9F9F9)
    val Text = Color(0xFF0F2742)
    val Muted = Color(0xFF64748B)
    val Border = Color(0xFFE2E8F0)
    val Danger = Color(0xFFDC2626)
    val Warning = Color(0xFFF59E0B)
    val Tint = Color(0xFFEAF2FB)

    val Gradient = Brush.linearGradient(
        listOf(Primary, PrimaryDark),
        start = Offset(Float.POSITIVE_INFINITY, 0f),
        end = Offset(0f, Float.POSITIVE_INFINITY),
    )
}

@OptIn(ExperimentalTextApi::class)
private fun cairo(weight: FontWeight) = Font(
    R.font.cairo,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val Cairo = FontFamily(
    cairo(FontWeight.Normal),
    cairo(FontWeight.Medium),
    cairo(FontWeight.SemiBold),
    cairo(FontWeight.Bold),
    cairo(FontWeight.ExtraBold),
    cairo(FontWeight.Black),
)

private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Cairo),
        displayMedium = displayMedium.copy(fontFamily = Cairo),
        displaySmall = displaySmall.copy(fontFamily = Cairo),
        headlineLarge = headlineLarge.copy(fontFamily = Cairo),
        headlineMedium = headlineMedium.copy(fontFamily = Cairo),
        headlineSmall = headlineSmall.copy(fontFamily = Cairo),
        titleLarge = titleLarge.copy(fontFamily = Cairo),
        titleMedium = titleMedium.copy(fontFamily = Cairo),
        titleSmall = titleSmall.copy(fontFamily = Cairo),
        bodyLarge = bodyLarge.copy(fontFamily = Cairo),
        bodyMedium = bodyMedium.copy(fontFamily = Cairo),
        bodySmall = bodySmall.copy(fontFamily = Cairo),
        labelLarge = labelLarge.copy(fontFamily = Cairo),
        labelMedium = labelMedium.copy(fontFamily = Cairo),
        labelSmall = labelSmall.copy(fontFamily = Cairo),
    )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = AppColors.Primary,
            onPrimary = Color.White,
            primaryContainer = AppColors.Tint,
            onPrimaryContainer = AppColors.Primary,
            secondary = AppColors.Success,
            secondaryContainer = AppColors.Tint,
            onSecondaryContainer = AppColors.Primary,
            background = AppColors.Background,
            onBackground = AppColors.Text,
            surface = Color.White,
            onSurface = AppColors.Text,
            surfaceVariant = Color.White,
            onSurfaceVariant = AppColors.Muted,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color.White,
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Color.White,
            outline = AppColors.Border,
            outlineVariant = AppColors.Border,
            error = AppColors.Danger,
        ),
        typography = AppTypography,
        content = content,
    )
}
