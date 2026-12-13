package com.bettercalculator.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.logic.AngleMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Basic and Scientific modes: display + keypad(s). */
@Composable
fun CalculatorScreen(vm: AppViewModel, scientific: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val metrics = KeypadMetrics.make(maxWidth, maxHeight, scientific)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = metrics.horizontalPadding)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(metrics.spacing),
        ) {
            Spacer(Modifier.weight(1f))
            CalcDisplay(
                vm = vm,
                fontSize = metrics.displayFont,
                showsAngleBadge = scientific,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .padding(bottom = if (scientific) 4.dp else 12.dp),
            )
            AnimatedVisibility(
                visible = scientific,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                ScientificPad(vm, metrics)
            }
            StandardPad(vm, metrics)
        }
    }
}

/**
 * Right-aligned, thin, auto-shrinking result with a muted expression preview above it.
 * Swipe left or right on the number to delete the last digit; long-press to copy.
 */
@Composable
fun CalcDisplay(vm: AppViewModel, fontSize: Float, showsAngleBadge: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val state = vm.calc
    var showCopy by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value
        val previewSize = max(20f, fontSize * 0.34f)
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = headTruncate(state.preview, widthDp, previewSize).ifEmpty { " " },
                color = palette.secondaryText,
                fontSize = previewSize.sp,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var total = 0f
                        val threshold = with(density) { 36.dp.toPx() }
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = {
                                if (abs(total) > threshold) {
                                    vm.act { backspace() }
                                    haptics.light()
                                }
                            },
                        ) { _, amount -> total += amount }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onLongPress = {
                            haptics.medium()
                            showCopy = true
                        })
                    },
                verticalAlignment = Alignment.Bottom,
            ) {
                if (showsAngleBadge && state.angleMode == AngleMode.RADIANS) {
                    Text(
                        "Rad",
                        color = palette.secondaryText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Box {
                    Text(
                        text = state.display,
                        color = palette.primaryText,
                        fontSize = fittedSize(state.display, fontSize, widthDp).sp,
                        fontWeight = FontWeight.Thin,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.semantics {
                            contentDescription = state.display
                            liveRegion = LiveRegionMode.Polite
                        },
                    )
                    DropdownMenu(expanded = showCopy, onDismissRequest = { showCopy = false }) {
                        DropdownMenuItem(
                            text = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                            onClick = {
                                clipboard.setText(AnnotatedString(state.display.replace(",", "")))
                                showCopy = false
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Shrinks the font as more digits are entered so the number stays on one line. */
private fun fittedSize(text: String, base: Float, widthDp: Float): Float {
    val count = max(text.length, 1)
    val comfortable = 7f
    var size = if (count <= comfortable) base else max(base * comfortable / count * 1.1f, base * 0.42f)
    // Thin digits are roughly 0.55em wide; never overflow the available width.
    size = min(size, (widthDp - 40f) / (count * 0.56f))
    return max(size, 18f)
}

/** Keeps the end of a long expression visible ("…3 × 4 + 5"). */
private fun headTruncate(text: String, widthDp: Float, fontSize: Float): String {
    val maxChars = max(4, (widthDp / (fontSize * 0.55f)).toInt())
    return if (text.length <= maxChars) text else "…" + text.takeLast(maxChars - 1)
}
