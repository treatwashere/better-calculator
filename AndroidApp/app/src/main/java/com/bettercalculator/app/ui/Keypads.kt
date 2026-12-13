package com.bettercalculator.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bettercalculator.app.data.AppViewModel
import com.bettercalculator.app.data.CalcUiState
import com.bettercalculator.app.logic.AngleMode
import com.bettercalculator.app.logic.BinaryOperator
import com.bettercalculator.app.logic.UnaryFunction
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

// MARK: - Layout metrics

data class KeypadMetrics(
    val horizontalPadding: Dp,
    val spacing: Dp,
    val keyWidth: Dp,
    val keyHeight: Dp,
    val scientificWidth: Dp = 0.dp,
    val scientificHeight: Dp = 0.dp,
    val displayFont: Float,
) {
    val keyFont: Float get() = min(keyWidth.value, keyHeight.value) * 0.44f
    val scientificFont: Float get() = min(16f, scientificHeight.value * 0.4f)

    companion object {
        /** Fits the keypad to the space available on any phone. */
        fun make(width: Dp, height: Dp, scientific: Boolean, reservedTop: Dp? = null): KeypadMetrics {
            val padding = if (scientific) 14.dp else 18.dp
            val w = max(width.value - padding.value * 2, 220f)
            val h = height.value
            if (scientific) {
                val spacing = 8f
                val keyWidth = (w - 3 * spacing) / 4
                val sciWidth = (w - 5 * spacing) / 6
                val reserve = reservedTop?.value ?: 118f
                val unit = max((h - reserve - 9 * spacing - 12) / (5 + 5 * 1.25f), 22f)
                val sciHeight = min(unit, 44f)
                val keyHeight = min(unit * 1.25f, keyWidth)
                return KeypadMetrics(padding, spacing.dp, keyWidth.dp, keyHeight.dp, sciWidth.dp, sciHeight.dp, 62f)
            }
            val spacing = if (w < 330) 10f else 14f
            val keyWidth = (w - 3 * spacing) / 4
            val reserve = reservedTop?.value ?: 170f
            val keyHeight = max(min(keyWidth, (h - reserve - 4 * spacing - 12) / 5), 40f)
            return KeypadMetrics(padding, spacing.dp, keyWidth.dp, keyHeight.dp, displayFont = min(92f, keyWidth * 1.15f))
        }
    }
}

// MARK: - Key

enum class KeyKind { NUMBER, FUNCTION, OPERATION, SCIENTIFIC }

/** A circular (or capsule, when wider than tall) calculator key with press scaling + haptics. */
@Composable
fun CalcKey(
    kind: KeyKind,
    width: Dp,
    height: Dp,
    fontSize: Float,
    label: String? = null,
    icon: ImageVector? = null,
    active: Boolean = false,
    description: String = label ?: "",
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val background = when (kind) {
        KeyKind.NUMBER -> palette.number
        KeyKind.FUNCTION -> palette.function
        KeyKind.OPERATION -> if (active) (if (palette.isDark) Color.White else Color(0xFFFFF4E5)) else palette.operation
        KeyKind.SCIENTIFIC -> if (active) palette.function else palette.scientific
    }
    val foreground = when (kind) {
        KeyKind.NUMBER -> palette.numberText
        KeyKind.FUNCTION -> palette.functionText
        KeyKind.OPERATION -> if (active) palette.operation else palette.operationText
        KeyKind.SCIENTIFIC -> if (active) CalcOrange else palette.functionText
    }
    val shown = if (pressed) lerp(background, if (palette.isDark) Color.White else Color.Black, if (palette.isDark) 0.22f else 0.1f) else background
    val shape = RoundedCornerShape(50)
    val elevated = palette.keyShadow && (kind == KeyKind.NUMBER || kind == KeyKind.SCIENTIFIC)

    Box(
        modifier = Modifier
            .size(width, height)
            .pressScale(interaction, 0.93f)
            .shadow(if (elevated) 1.5.dp else 0.dp, shape, clip = false)
            .clip(shape)
            .background(shown)
            .clickable(interaction, indication = null, role = Role.Button) {
                when (kind) {
                    KeyKind.OPERATION, KeyKind.FUNCTION -> haptics.medium()
                    else -> haptics.light()
                }
                onClick()
            }
            .semantics {
                contentDescription = description
                selected = active
            },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size((fontSize * 0.95f).dp))
        } else if (label != null) {
            Text(
                label,
                color = foreground,
                fontSize = fontSize.sp,
                fontWeight = if (kind == KeyKind.SCIENTIFIC) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

// MARK: - Standard keypad (4 × 5)

private sealed interface StandardKey {
    data class Digit(val value: Int) : StandardKey
    data class Operator(val op: BinaryOperator) : StandardKey
    data object Decimal : StandardKey
    data object Equals : StandardKey
    data object Clear : StandardKey
    data object Backspace : StandardKey
    data object Percent : StandardKey
    data object Negate : StandardKey
}

private val standardRows: List<List<StandardKey>> = listOf(
    listOf(StandardKey.Backspace, StandardKey.Clear, StandardKey.Percent, StandardKey.Operator(BinaryOperator.DIVIDE)),
    listOf(StandardKey.Digit(7), StandardKey.Digit(8), StandardKey.Digit(9), StandardKey.Operator(BinaryOperator.MULTIPLY)),
    listOf(StandardKey.Digit(4), StandardKey.Digit(5), StandardKey.Digit(6), StandardKey.Operator(BinaryOperator.SUBTRACT)),
    listOf(StandardKey.Digit(1), StandardKey.Digit(2), StandardKey.Digit(3), StandardKey.Operator(BinaryOperator.ADD)),
    listOf(StandardKey.Negate, StandardKey.Digit(0), StandardKey.Decimal, StandardKey.Equals),
)

@Composable
fun StandardPad(vm: AppViewModel, metrics: KeypadMetrics) {
    val state = vm.calc
    val haptics = LocalHaptics.current
    Column(verticalArrangement = Arrangement.spacedBy(metrics.spacing)) {
        standardRows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(metrics.spacing)) {
                row.forEach { key ->
                    val kind = when (key) {
                        is StandardKey.Digit, StandardKey.Decimal, StandardKey.Negate -> KeyKind.NUMBER
                        is StandardKey.Operator, StandardKey.Equals -> KeyKind.OPERATION
                        else -> KeyKind.FUNCTION
                    }
                    CalcKey(
                        kind = kind,
                        width = metrics.keyWidth,
                        height = metrics.keyHeight,
                        fontSize = if (key == StandardKey.Clear) metrics.keyFont * 0.82f else metrics.keyFont,
                        label = standardLabel(key, state),
                        icon = if (key == StandardKey.Backspace) Icons.AutoMirrored.Outlined.Backspace else null,
                        active = key is StandardKey.Operator && state.activeOperator == key.op,
                        description = standardDescription(key, state),
                    ) {
                        when (key) {
                            is StandardKey.Digit -> vm.act { inputDigit(key.value) }
                            is StandardKey.Operator -> vm.act { inputOperator(key.op) }
                            StandardKey.Decimal -> vm.act { inputDecimal() }
                            StandardKey.Equals -> {
                                vm.act { evaluate() }
                                if (vm.calc.isError) haptics.error()
                            }
                            StandardKey.Clear -> vm.act { clear() }
                            StandardKey.Backspace -> vm.act { backspace() }
                            StandardKey.Percent -> vm.act { percent() }
                            StandardKey.Negate -> vm.act { negate() }
                        }
                    }
                }
            }
        }
    }
}

private fun standardLabel(key: StandardKey, state: CalcUiState): String? = when (key) {
    is StandardKey.Digit -> key.value.toString()
    is StandardKey.Operator -> when (key.op) {
        BinaryOperator.DIVIDE -> "÷"
        BinaryOperator.MULTIPLY -> "×"
        BinaryOperator.SUBTRACT -> "−"
        else -> "+"
    }
    StandardKey.Decimal -> "."
    StandardKey.Equals -> "="
    StandardKey.Clear -> if (state.showsAllClear) "AC" else "C"
    StandardKey.Backspace -> null
    StandardKey.Percent -> "%"
    StandardKey.Negate -> "+/−"
}

private fun standardDescription(key: StandardKey, state: CalcUiState): String = when (key) {
    is StandardKey.Digit -> key.value.toString()
    is StandardKey.Operator -> when (key.op) {
        BinaryOperator.DIVIDE -> "Divide"
        BinaryOperator.MULTIPLY -> "Multiply"
        BinaryOperator.SUBTRACT -> "Subtract"
        else -> "Add"
    }
    StandardKey.Decimal -> "Decimal point"
    StandardKey.Equals -> "Equals"
    StandardKey.Clear -> if (state.showsAllClear) "All clear" else "Clear"
    StandardKey.Backspace -> "Delete"
    StandardKey.Percent -> "Percent"
    StandardKey.Negate -> "Plus minus"
}

// MARK: - Scientific keypad (6 × 5 capsules)

private enum class SciKey {
    OPEN, CLOSE, MC, M_PLUS, M_MINUS, MR,
    SECOND, SQUARE, CUBE, POWER, EXP, TEN_POWER,
    RECIPROCAL, SQRT, CBRT, Y_ROOT, LN, LOG10,
    FACTORIAL, SIN, COS, TAN, E, EE,
    RAD_DEG, SINH, COSH, TANH, PI, RAND,
}

@Composable
fun ScientificPad(vm: AppViewModel, metrics: KeypadMetrics) {
    val state = vm.calc
    val haptics = LocalHaptics.current
    Column(verticalArrangement = Arrangement.spacedBy(metrics.spacing)) {
        SciKey.entries.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(metrics.spacing)) {
                row.forEach { key ->
                    CalcKey(
                        kind = KeyKind.SCIENTIFIC,
                        width = metrics.scientificWidth,
                        height = metrics.scientificHeight,
                        fontSize = metrics.scientificFont,
                        label = sciLabel(key, state),
                        active = sciActive(key, state),
                    ) {
                        vm.act { performScientific(key, isSecond) }
                        if (vm.calc.isError) haptics.error()
                    }
                }
            }
        }
    }
}

private fun sciLabel(key: SciKey, state: CalcUiState): String {
    val second = state.isSecond
    return when (key) {
        SciKey.OPEN -> "("
        SciKey.CLOSE -> ")"
        SciKey.MC -> "mc"
        SciKey.M_PLUS -> "m+"
        SciKey.M_MINUS -> "m-"
        SciKey.MR -> "mr"
        SciKey.SECOND -> "2nd"
        SciKey.SQUARE -> "x²"
        SciKey.CUBE -> "x³"
        SciKey.POWER -> "xʸ"
        SciKey.EXP -> if (second) "yˣ" else "eˣ"
        SciKey.TEN_POWER -> if (second) "2ˣ" else "10ˣ"
        SciKey.RECIPROCAL -> "1/x"
        SciKey.SQRT -> "²√x"
        SciKey.CBRT -> "³√x"
        SciKey.Y_ROOT -> "ʸ√x"
        SciKey.LN -> if (second) "logᵧ" else "ln"
        SciKey.LOG10 -> if (second) "log₂" else "log₁₀"
        SciKey.FACTORIAL -> "x!"
        SciKey.SIN -> if (second) "sin⁻¹" else "sin"
        SciKey.COS -> if (second) "cos⁻¹" else "cos"
        SciKey.TAN -> if (second) "tan⁻¹" else "tan"
        SciKey.E -> "e"
        SciKey.EE -> "EE"
        SciKey.RAD_DEG -> if (state.angleMode == AngleMode.DEGREES) "Rad" else "Deg"
        SciKey.SINH -> if (second) "sinh⁻¹" else "sinh"
        SciKey.COSH -> if (second) "cosh⁻¹" else "cosh"
        SciKey.TANH -> if (second) "tanh⁻¹" else "tanh"
        SciKey.PI -> "π"
        SciKey.RAND -> "Rand"
    }
}

private fun sciActive(key: SciKey, state: CalcUiState): Boolean {
    val active = state.activeOperator
    return when (key) {
        SciKey.SECOND -> state.isSecond
        SciKey.MR -> state.hasMemory
        SciKey.OPEN -> state.openParens > 0
        SciKey.POWER -> active == BinaryOperator.POWER
        SciKey.Y_ROOT -> active == BinaryOperator.ROOT
        SciKey.EE -> active == BinaryOperator.EE
        SciKey.EXP -> state.isSecond && active == BinaryOperator.POWER_REVERSED
        SciKey.LN -> state.isSecond && active == BinaryOperator.LOG_BASE
        else -> false
    }
}

private fun com.bettercalculator.app.logic.CalculatorEngine.performScientific(key: SciKey, second: Boolean) {
    when (key) {
        SciKey.OPEN -> openParenthesis()
        SciKey.CLOSE -> closeParenthesis()
        SciKey.MC -> memoryClear()
        SciKey.M_PLUS -> memoryAdd()
        SciKey.M_MINUS -> memorySubtract()
        SciKey.MR -> memoryRecall()
        SciKey.SECOND -> isSecond = !isSecond
        SciKey.SQUARE -> apply(UnaryFunction.SQUARE)
        SciKey.CUBE -> apply(UnaryFunction.CUBE)
        SciKey.POWER -> inputOperator(BinaryOperator.POWER)
        SciKey.EXP -> if (second) inputOperator(BinaryOperator.POWER_REVERSED) else apply(UnaryFunction.EXP)
        SciKey.TEN_POWER -> apply(if (second) UnaryFunction.TWO_POWER else UnaryFunction.TEN_POWER)
        SciKey.RECIPROCAL -> apply(UnaryFunction.RECIPROCAL)
        SciKey.SQRT -> apply(UnaryFunction.SQUARE_ROOT)
        SciKey.CBRT -> apply(UnaryFunction.CUBE_ROOT)
        SciKey.Y_ROOT -> inputOperator(BinaryOperator.ROOT)
        SciKey.LN -> if (second) inputOperator(BinaryOperator.LOG_BASE) else apply(UnaryFunction.LN)
        SciKey.LOG10 -> apply(if (second) UnaryFunction.LOG2 else UnaryFunction.LOG10)
        SciKey.FACTORIAL -> apply(UnaryFunction.FACTORIAL)
        SciKey.SIN -> apply(if (second) UnaryFunction.ASIN else UnaryFunction.SIN)
        SciKey.COS -> apply(if (second) UnaryFunction.ACOS else UnaryFunction.COS)
        SciKey.TAN -> apply(if (second) UnaryFunction.ATAN else UnaryFunction.TAN)
        SciKey.E -> insertConstant(E, "e")
        SciKey.EE -> inputOperator(BinaryOperator.EE)
        SciKey.RAD_DEG -> toggleAngleMode()
        SciKey.SINH -> apply(if (second) UnaryFunction.ASINH else UnaryFunction.SINH)
        SciKey.COSH -> apply(if (second) UnaryFunction.ACOSH else UnaryFunction.COSH)
        SciKey.TANH -> apply(if (second) UnaryFunction.ATANH else UnaryFunction.TANH)
        SciKey.PI -> insertConstant(PI, "π")
        SciKey.RAND -> insertRandom()
    }
}
