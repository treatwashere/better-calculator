package com.bettercalculator.app.logic

import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sqrt

// MARK: - Expression building blocks

enum class BinaryOperator(val symbol: String, val precedence: Int) {
    ADD("+", 1), SUBTRACT("−", 1), MULTIPLY("×", 2), DIVIDE("÷", 2),
    POWER("^", 3), ROOT("ʸ√", 3), EE("E", 3), POWER_REVERSED("yˣ", 3), LOG_BASE("logᵧ", 3);

    val isRightAssociative: Boolean get() = this == POWER || this == POWER_REVERSED

    fun apply(a: Double, b: Double): Double = when (this) {
        ADD -> a + b
        SUBTRACT -> a - b
        MULTIPLY -> a * b
        DIVIDE -> if (b == 0.0) Double.NaN else a / b
        POWER -> a.pow(b)
        ROOT -> MathFunctions.nthRoot(a, b)        // x ʸ√ y → y-th root of x
        EE -> a * 10.0.pow(b)                      // x EE y → x × 10^y
        POWER_REVERSED -> b.pow(a)                 // x yˣ y → y^x
        LOG_BASE -> MathFunctions.logBase(a, b)    // x logᵧ y → log base y of x
    }
}

sealed interface ExprToken {
    data class Num(val value: Double, val label: String) : ExprToken
    data class Op(val op: BinaryOperator) : ExprToken
    data object Open : ExprToken
    data object Close : ExprToken
}

enum class UnaryFunction {
    SQUARE, CUBE, EXP, TEN_POWER, TWO_POWER, RECIPROCAL, SQUARE_ROOT, CUBE_ROOT,
    LN, LOG10, LOG2, FACTORIAL,
    SIN, COS, TAN, ASIN, ACOS, ATAN,
    SINH, COSH, TANH, ASINH, ACOSH, ATANH;

    fun evaluate(x: Double, angle: AngleMode): Double = when (this) {
        SQUARE -> x * x
        CUBE -> x * x * x
        EXP -> exp(x)
        TEN_POWER -> 10.0.pow(x)
        TWO_POWER -> 2.0.pow(x)
        RECIPROCAL -> if (x == 0.0) Double.NaN else 1 / x
        SQUARE_ROOT -> if (x < 0) Double.NaN else sqrt(x)
        CUBE_ROOT -> cbrt(x)
        LN -> if (x <= 0) Double.NaN else ln(x)
        LOG10 -> if (x <= 0) Double.NaN else log10(x)
        LOG2 -> if (x <= 0) Double.NaN else log2(x)
        FACTORIAL -> MathFunctions.factorial(x)
        SIN -> MathFunctions.sin(x, angle)
        COS -> MathFunctions.cos(x, angle)
        TAN -> MathFunctions.tan(x, angle)
        ASIN -> MathFunctions.asin(x, angle)
        ACOS -> MathFunctions.acos(x, angle)
        ATAN -> MathFunctions.atan(x, angle)
        SINH -> kotlin.math.sinh(x)
        COSH -> kotlin.math.cosh(x)
        TANH -> kotlin.math.tanh(x)
        ASINH -> kotlin.math.asinh(x)
        ACOSH -> kotlin.math.acosh(x)
        ATANH -> kotlin.math.atanh(x)
    }

    fun label(operand: String): String {
        val wrapped = if (isSimple(operand)) operand else "($operand)"
        val call = if (operand.startsWith("(") && operand.endsWith(")")) operand else "($operand)"
        return when (this) {
            SQUARE -> "$wrapped²"
            CUBE -> "$wrapped³"
            EXP -> "e^$wrapped"
            TEN_POWER -> "10^$wrapped"
            TWO_POWER -> "2^$wrapped"
            RECIPROCAL -> "1/$wrapped"
            SQUARE_ROOT -> "√$wrapped"
            CUBE_ROOT -> "∛$wrapped"
            LN -> "ln$call"
            LOG10 -> "log₁₀$call"
            LOG2 -> "log₂$call"
            FACTORIAL -> "$wrapped!"
            SIN -> "sin$call"
            COS -> "cos$call"
            TAN -> "tan$call"
            ASIN -> "sin⁻¹$call"
            ACOS -> "cos⁻¹$call"
            ATAN -> "tan⁻¹$call"
            SINH -> "sinh$call"
            COSH -> "cosh$call"
            TANH -> "tanh$call"
            ASINH -> "sinh⁻¹$call"
            ACOSH -> "cosh⁻¹$call"
            ATANH -> "tanh⁻¹$call"
        }
    }

    private fun isSimple(operand: String): Boolean {
        if (operand.startsWith("(") && operand.endsWith(")")) return true
        return operand.all { it.isDigit() || it == '.' || it == ',' || it == 'π' || it == 'e' }
    }
}

// MARK: - Engine

/**
 * Calculator state machine. Builds an expression from key presses and evaluates it with
 * standard operator precedence, like the modern iOS Calculator.
 */
class CalculatorEngine {
    enum class EntryState {
        /** The user is typing digits into [entryText]. */
        TYPING,
        /** [entryValue] holds a computed value (result, constant, function output). */
        RESULT,
        /** An operator or "(" was just pressed; the next digit starts a new operand. */
        AWAITING,
    }

    private data class LastOperation(val op: BinaryOperator, val value: Double, val label: String)

    private val tokens = mutableListOf<ExprToken>()
    val tokenList: List<ExprToken> get() = tokens

    var entryText = "0"; private set
    var entryValue = 0.0; private set
    var entryLabel: String? = null; private set
    var state = EntryState.RESULT; private set
    var isError = false; private set
    var lastExpression: String? = null; private set
    var memory: Double? = null; private set
    var angleMode = AngleMode.DEGREES
    var isSecond = false

    private var lastOperation: LastOperation? = null

    /** Called after every successful `=` with (expression, formatted result, value). */
    var onEvaluate: ((String, String, Double) -> Unit)? = null

    // Derived state

    val currentValue: Double
        get() = if (state == EntryState.TYPING) entryText.toDoubleOrNull() ?: 0.0 else entryValue

    val displayText: String
        get() = when {
            isError -> "Error"
            state == EntryState.TYPING -> CalcFormat.grouped(entryText)
            else -> CalcFormat.format(entryValue)
        }

    private val currentLabel: String get() = entryLabel ?: displayText

    val expressionPreview: String
        get() {
            if (isError || tokens.isEmpty()) return lastExpression ?: ""
            val parts = tokens.toMutableList()
            if (state != EntryState.AWAITING) parts.add(ExprToken.Num(currentValue, currentLabel))
            return render(parts)
        }

    val activeOperator: BinaryOperator?
        get() = if (state == EntryState.AWAITING) (tokens.lastOrNull() as? ExprToken.Op)?.op else null

    val showsAllClear: Boolean get() = !(state == EntryState.TYPING && entryText != "0")

    val openParenthesisCount: Int get() = tokens.count { it == ExprToken.Open }

    val hasMemory: Boolean get() = memory != null

    // Input

    fun inputDigit(digit: Int) {
        resetIfError()
        if (state != EntryState.TYPING) beginTyping()
        if (entryText.count { it.isDigit() } >= MAX_DIGITS) return
        entryText = when (entryText) {
            "0" -> "$digit"
            "-0" -> "-$digit"
            else -> entryText + digit
        }
    }

    fun inputDecimal() {
        resetIfError()
        if (state != EntryState.TYPING) beginTyping()
        if (!entryText.contains('.')) entryText += "."
    }

    fun inputOperator(op: BinaryOperator) {
        resetIfError()
        if (state == EntryState.AWAITING) {
            if (tokens.lastOrNull() is ExprToken.Op) {
                tokens[tokens.lastIndex] = ExprToken.Op(op)
                return
            }
            if (tokens.lastOrNull() == ExprToken.Open) return
        }
        val value = currentValue
        commitEntry()
        tokens.add(ExprToken.Op(op))
        entryValue = value
        entryLabel = null
        state = EntryState.AWAITING
        lastExpression = null
    }

    fun openParenthesis() {
        resetIfError()
        when (state) {
            EntryState.AWAITING -> Unit
            EntryState.TYPING -> if (!(tokens.isEmpty() && entryText == "0")) {
                commitEntry()
                tokens.add(ExprToken.Op(BinaryOperator.MULTIPLY))
            }
            EntryState.RESULT -> if (tokens.isEmpty()) {
                lastExpression = null
            } else {
                commitEntry()
                tokens.add(ExprToken.Op(BinaryOperator.MULTIPLY))
            }
        }
        tokens.add(ExprToken.Open)
        entryValue = 0.0
        entryLabel = null
        state = EntryState.AWAITING
    }

    fun closeParenthesis() {
        if (isError || openParenthesisCount == 0) return
        if (state == EntryState.AWAITING && tokens.lastOrNull() == ExprToken.Open) return
        commitEntry()
        val openIndex = tokens.lastIndexOf(ExprToken.Open)
        if (openIndex < 0) return
        val inner = tokens.subList(openIndex + 1, tokens.size).toList()
        val label = "(" + render(inner) + ")"
        while (tokens.size > openIndex) tokens.removeAt(tokens.lastIndex)
        val value = evaluate(inner)
        if (value == null || !value.isFinite()) {
            setError(label)
            return
        }
        entryValue = value
        entryLabel = label
        state = EntryState.RESULT
    }

    fun evaluate() {
        if (isError) {
            allClear()
            return
        }
        val expression: MutableList<ExprToken>
        if (tokens.isEmpty()) {
            val last = lastOperation
            if (state != EntryState.RESULT || last == null) {
                entryValue = currentValue
                entryLabel = null
                state = EntryState.RESULT
                return
            }
            // Repeated "=" re-applies the last operation (2 + 3 = = → 8).
            expression = mutableListOf(
                ExprToken.Num(entryValue, CalcFormat.format(entryValue)),
                ExprToken.Op(last.op),
                ExprToken.Num(last.value, last.label),
            )
        } else {
            expression = tokens.toMutableList()
            expression.add(ExprToken.Num(currentValue, currentLabel))
            repeat(expression.count { it == ExprToken.Open }) { expression.add(ExprToken.Close) }
        }

        val text = render(expression)
        val result = evaluate(expression)
        if (result == null || !result.isFinite()) {
            setError(text)
            return
        }

        val lastToken = expression.last()
        val opToken = expression.getOrNull(expression.size - 2)
        lastOperation = if (expression.size >= 3 && lastToken is ExprToken.Num && opToken is ExprToken.Op) {
            LastOperation(opToken.op, lastToken.value, lastToken.label)
        } else {
            null
        }

        tokens.clear()
        entryValue = result
        entryLabel = null
        state = EntryState.RESULT
        lastExpression = text
        onEvaluate?.invoke(text, CalcFormat.format(result), result)
    }

    fun apply(function: UnaryFunction) {
        resetIfError()
        val label = function.label(currentLabel)
        val value = function.evaluate(currentValue, angleMode)
        if (!value.isFinite()) {
            setError(label)
            return
        }
        entryValue = value
        entryLabel = label
        state = EntryState.RESULT
        if (tokens.isEmpty()) lastExpression = null
    }

    fun insertConstant(value: Double, label: String?) {
        resetIfError()
        entryValue = value
        entryLabel = label
        state = EntryState.RESULT
        if (tokens.isEmpty()) lastExpression = null
    }

    fun insertRandom() = insertConstant(Math.random(), null)

    fun percent() {
        resetIfError()
        val x = currentValue
        var value = x / 100
        // 50 + 10% → 50 + 5, like the iOS Calculator.
        val last = tokens.lastOrNull()
        val base = tokens.getOrNull(tokens.size - 2)
        if (last is ExprToken.Op && (last.op == BinaryOperator.ADD || last.op == BinaryOperator.SUBTRACT) && base is ExprToken.Num) {
            value = base.value * x / 100
        }
        val label = "$currentLabel%"
        entryValue = value
        entryLabel = label
        state = EntryState.RESULT
    }

    fun negate() {
        resetIfError()
        when (state) {
            EntryState.TYPING -> entryText = if (entryText.startsWith("-")) entryText.substring(1) else "-$entryText"
            EntryState.AWAITING -> {
                entryText = "-0"
                entryLabel = null
                state = EntryState.TYPING
            }
            EntryState.RESULT -> {
                entryValue = -entryValue
                entryLabel = entryLabel?.let { "−($it)" }
            }
        }
    }

    fun backspace() {
        if (isError || state != EntryState.TYPING) return
        entryText = entryText.dropLast(1)
        if (entryText.isEmpty() || entryText == "-") entryText = "0"
    }

    /** "C" clears the current entry, "AC" clears everything. */
    fun clear() {
        if (showsAllClear) {
            allClear()
        } else {
            entryText = "0"
            entryLabel = null
        }
    }

    fun allClear() {
        tokens.clear()
        entryText = "0"
        entryValue = 0.0
        entryLabel = null
        state = EntryState.RESULT
        isError = false
        lastExpression = null
        lastOperation = null
    }

    // Memory

    fun memoryClear() {
        memory = null
    }

    fun memoryAdd() {
        resetIfError()
        memory = (memory ?: 0.0) + currentValue
        settleEntry()
    }

    fun memorySubtract() {
        resetIfError()
        memory = (memory ?: 0.0) - currentValue
        settleEntry()
    }

    fun memoryRecall() {
        val m = memory ?: return
        insertConstant(m, null)
    }

    fun toggleAngleMode() {
        angleMode = if (angleMode == AngleMode.DEGREES) AngleMode.RADIANS else AngleMode.DEGREES
    }

    // History & external input

    fun load(expression: String, value: Double) {
        allClear()
        entryValue = value
        lastExpression = expression
        state = EntryState.RESULT
    }

    // Helpers

    private fun beginTyping() {
        if (state == EntryState.RESULT && tokens.isEmpty()) lastExpression = null
        entryText = "0"
        entryLabel = null
        state = EntryState.TYPING
    }

    private fun settleEntry() {
        if (state == EntryState.TYPING) {
            entryValue = currentValue
            state = EntryState.RESULT
        }
    }

    private fun commitEntry() {
        tokens.add(ExprToken.Num(currentValue, currentLabel))
    }

    private fun resetIfError() {
        if (isError) allClear()
    }

    private fun setError(expression: String) {
        tokens.clear()
        entryValue = 0.0
        entryLabel = null
        state = EntryState.RESULT
        isError = true
        lastExpression = expression
        lastOperation = null
    }

    companion object {
        const val MAX_DIGITS = 16

        fun render(tokens: List<ExprToken>): String {
            val out = StringBuilder()
            var previous: ExprToken? = null
            for (token in tokens) {
                val piece = when (token) {
                    is ExprToken.Num -> token.label
                    is ExprToken.Op -> token.op.symbol
                    ExprToken.Open -> "("
                    ExprToken.Close -> ")"
                }
                if (previous != null && previous != ExprToken.Open && token != ExprToken.Close) out.append(' ')
                out.append(piece)
                previous = token
            }
            return out.toString()
        }

        /** Shunting-yard evaluation with operator precedence. */
        fun evaluate(tokens: List<ExprToken>): Double? {
            val output = ArrayDeque<Double>()
            val operators = ArrayDeque<ExprToken>()

            fun reduce(): Boolean {
                val top = operators.removeLastOrNull() as? ExprToken.Op ?: return false
                if (output.size < 2) return false
                val b = output.removeLast()
                val a = output.removeLast()
                output.addLast(top.op.apply(a, b))
                return true
            }

            for (token in tokens) {
                when (token) {
                    is ExprToken.Num -> output.addLast(token.value)
                    is ExprToken.Op -> {
                        while (true) {
                            val top = operators.lastOrNull() as? ExprToken.Op ?: break
                            val higher = top.op.precedence > token.op.precedence ||
                                (top.op.precedence == token.op.precedence && !token.op.isRightAssociative)
                            if (!higher) break
                            if (!reduce()) return null
                        }
                        operators.addLast(token)
                    }
                    ExprToken.Open -> operators.addLast(token)
                    ExprToken.Close -> {
                        while (operators.isNotEmpty() && operators.last() != ExprToken.Open) {
                            if (!reduce()) return null
                        }
                        if (operators.lastOrNull() == ExprToken.Open) operators.removeLast()
                    }
                }
            }
            while (operators.isNotEmpty()) {
                if (operators.last() == ExprToken.Open) {
                    operators.removeLast()
                    continue
                }
                if (!reduce()) return null
            }
            return if (output.size == 1) output.first() else null
        }
    }
}
