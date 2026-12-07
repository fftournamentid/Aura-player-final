package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.example.data.model.AppTheme

@Composable
fun MyApplicationTheme(
    appTheme: AppTheme = AppTheme.CYBERPUNK_NEON,
    reducedMotion: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val target = AuraThemePalettes.paletteFor(appTheme)
    val animDuration = if (reducedMotion) 0 else 380
    val animSpec = tween<Color>(durationMillis = animDuration)

    val bgTop by animateColorAsState(target.bgTop, animSpec, label = "bgTop")
    val bgMid by animateColorAsState(target.bgMid, animSpec, label = "bgMid")
    val bgBottom by animateColorAsState(target.bgBottom, animSpec, label = "bgBottom")
    val surface by animateColorAsState(target.surface, animSpec, label = "surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, animSpec, label = "surfaceElevated")
    val primaryAccent by animateColorAsState(target.primaryAccent, animSpec, label = "primaryAccent")
    val secondaryAccent by animateColorAsState(target.secondaryAccent, animSpec, label = "secondaryAccent")
    val tertiaryAccent by animateColorAsState(target.tertiaryAccent, animSpec, label = "tertiaryAccent")
    val borderSubtle by animateColorAsState(target.borderSubtle, animSpec, label = "borderSubtle")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "textSecondary")

    val animatedPalette = AuraPalette(
        bgTop = bgTop,
        bgMid = bgMid,
        bgBottom = bgBottom,
        surface = surface,
        surfaceElevated = surfaceElevated,
        primaryAccent = primaryAccent,
        secondaryAccent = secondaryAccent,
        tertiaryAccent = tertiaryAccent,
        borderSubtle = borderSubtle,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        onAccent = target.onAccent
    )

    val colorScheme = darkColorScheme(
        primary = animatedPalette.primaryAccent,
        onPrimary = animatedPalette.onAccent,
        primaryContainer = animatedPalette.surfaceElevated,
        onPrimaryContainer = animatedPalette.primaryAccent,
        secondary = animatedPalette.secondaryAccent,
        onSecondary = Color.White,
        secondaryContainer = animatedPalette.surface,
        onSecondaryContainer = animatedPalette.textPrimary,
        tertiary = animatedPalette.tertiaryAccent,
        onTertiary = animatedPalette.onAccent,
        background = animatedPalette.bgBottom,
        onBackground = animatedPalette.textPrimary,
        surface = animatedPalette.surface,
        onSurface = animatedPalette.textPrimary,
        surfaceVariant = animatedPalette.surfaceElevated,
        onSurfaceVariant = animatedPalette.textSecondary,
        outline = animatedPalette.borderSubtle,
        error = RoseNeon,
        onError = Color.White
    )

    CompositionLocalProvider(LocalAuraPalette provides animatedPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
