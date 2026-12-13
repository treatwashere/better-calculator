package com.bettercalculator.app.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView

val CalcOrange = Color(0xFFFF9F0A)

/**
 * Colours for the current appearance. Dark: pure black with charcoal/grey/orange keys.
 * Light: soft grey background with white number keys and light grey function keys.
 */
data class CalcPalette(
    val isDark: Boolean,
    val background: Color,
    val number: Color,
    val function: Color,
    val operation: Color,
    val scientific: Color,
    val numberText: Color,
    val functionText: Color,
    val operationText: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val card: Color,
    val divider: Color,
    val frosted: Color,
    val frostedBorder: Color,
    val sheet: Color,
    val keyShadow: Boolean,
) {
    companion object {
        val Dark = CalcPalette(
            isDark = true,
            background = Color(0xFF000000),
            number = Color(0xFF2B2B2E),
            function = Color(0xFF5C5C5F),
            operation = CalcOrange,
            scientific = Color(0xFF1D1D1F),
            numberText = Color.White,
            functionText = Color.White,
            operationText = Color.White,
            primaryText = Color.White,
            secondaryText = Color(0xFF8E8E93),
            card = Color(0xFF1C1C1E),
            divider = Color.White.copy(alpha = 0.15f),
            frosted = Color.White.copy(alpha = 0.13f),
            frostedBorder = Color.White.copy(alpha = 0.08f),
            sheet = Color(0xF21C1C1E),
            keyShadow = false,
        )
        val Light = CalcPalette(
            isDark = false,
            background = Color(0xFFF2F2F7),
            number = Color(0xFFFFFFFF),
            function = Color(0xFFD1D1D6),
            operation = CalcOrange,
            scientific = Color(0xFFE5E5EA),
            numberText = Color.Black,
            functionText = Color.Black,
            operationText = Color.White,
            primaryText = Color.Black,
            secondaryText = Color(0xFF8A8A8E),
            card = Color.White,
            divider = Color.Black.copy(alpha = 0.12f),
            frosted = Color.Black.copy(alpha = 0.06f),
            frostedBorder = Color.Black.copy(alpha = 0.06f),
            sheet = Color(0xF7F2F2F7),
            keyShadow = true,
        )
    }
}

val LocalPalette = staticCompositionLocalOf { CalcPalette.Dark }

/** Native Android haptics, switchable in Settings. */
class Haptics(private val view: View, private val enabled: Boolean) {
    private fun perform(constant: Int) {
        if (enabled) view.performHapticFeedback(constant)
    }

    /** Light tap: number keys, small buttons. */
    fun light() = perform(HapticFeedbackConstants.KEYBOARD_TAP)

    /** Firmer tap: operators, function keys. */
    fun medium() = perform(HapticFeedbackConstants.CONTEXT_CLICK)

    fun selection() = perform(HapticFeedbackConstants.CLOCK_TICK)

    fun success() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
        else HapticFeedbackConstants.CONTEXT_CLICK
    )

    fun error() = perform(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT
        else HapticFeedbackConstants.LONG_PRESS
    )
}

val LocalHaptics = staticCompositionLocalOf<Haptics> { error("Haptics not provided") }

@Composable
fun CalculatorTheme(dark: Boolean, hapticsEnabled: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) CalcPalette.Dark else CalcPalette.Light
    val colors = if (dark) {
        darkColorScheme(
            primary = CalcOrange,
            onPrimary = Color.White,
            secondary = CalcOrange,
            background = palette.background,
            surface = palette.card,
            surfaceContainer = palette.card,
            surfaceContainerHigh = Color(0xFF2C2C2E),
            surfaceContainerLow = palette.card,
            onSurface = Color.White,
            onSurfaceVariant = palette.secondaryText,
            outlineVariant = palette.divider,
        )
    } else {
        lightColorScheme(
            primary = CalcOrange,
            onPrimary = Color.White,
            secondary = CalcOrange,
            background = palette.background,
            surface = palette.card,
            surfaceContainer = palette.card,
            surfaceContainerHigh = Color.White,
            surfaceContainerLow = palette.card,
            onSurface = Color.Black,
            onSurfaceVariant = palette.secondaryText,
            outlineVariant = palette.divider,
        )
    }
    val view = LocalView.current
    val haptics = remember(view, hapticsEnabled) { Haptics(view, hapticsEnabled) }
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalPalette provides palette, LocalHaptics provides haptics, content = content)
    }
}
