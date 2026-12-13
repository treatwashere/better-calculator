package com.bettercalculator.app.logic

import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Recursive-descent parser for free-typed maths in Maths Notes, e.g. `500 × 10`,
 * `(1,250 + 750) ÷ 4`, `√144 + 2^3`, `£80 + 15%`, `sin(30)`.
 */
class ExpressionParser private constructor(
    private val tokens: List<Token>,
    private val angleMode: AngleMode,
) {
    sealed interface Token {
        data class Number(val value: Double) : Token
        data class Symbol(val char: Char) : Token
        data class Identifier(val name: String) : Token
    }

    private data class Value(val value: Double, val isPercent: Boolean = false)

    private var position = 0

    companion object {
        fun evaluate(text: String, angleMode: AngleMode = AngleMode.DEGREES): Double? {
            val tokens = tokenize(text) ?: return null
            if (tokens.isEmpty()) return null
            val parser = ExpressionParser(tokens, angleMode)
            val result = parser.parseExpression() ?: return null
            if (parser.position != tokens.size || !result.value.isFinite()) return null
            return result.value
        }

        private val subscriptDigits = mapOf(
            '₀' to '0', '₁' to '1', '₂' to '2', '₃' to '3', '₄' to '4',
            '₅' to '5', '₆' to '6', '₇' to '7', '₈' to '8', '₉' to '9',
        )

        private val symbolMap = mapOf(
            '+' to '+', '-' to '-', '−' to '-', '–' to '-',
            '*' to '*', '×' to '*', '·' to '*', '∙' to '*',
            '/' to '/', '÷' to '/',
            '^' to '^', '(' to '(', '[' to '(', ')' to ')', ']' to ')',
            '%' to '%', '!' to '!', '²' to '²', '³' to '³', '√' to '√', '∛' to '∛',
        )

        private fun isAsciiDigit(c: Char) = c in '0'..'9'

        fun tokenize(text: String): List<Token>? {
            val out = mutableListOf<Token>()
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (c.isWhitespace() || c in "$£€¥₹") {
                    i++
                    continue
                }
                if (isAsciiDigit(c) || (c == '.' && i + 1 < text.length && isAsciiDigit(text[i + 1]))) {
                    var j = i
                    val literal = StringBuilder()
                    while (j < text.length) {
                        val d = text[j]
                        if (isAsciiDigit(d) || d == '.') {
                            literal.append(d)
                        } else if (d == ',' && j + 1 < text.length && isAsciiDigit(text[j + 1])) {
                            // grouping separator – skip
                        } else {
                            break
                        }
                        j++
                    }
                    val value = literal.toString().toDoubleOrNull() ?: return null
                    out.add(Token.Number(value))
                    i = j
                    continue
                }
                if (c == 'π') {
                    out.add(Token.Identifier("pi"))
                    i++
                    continue
                }
                if (c.isLetter()) {
                    var j = i
                    val name = StringBuilder()
                    while (j < text.length && text[j].isLetter() && text[j] != 'π') {
                        name.append(text[j])
                        j++
                    }
                    var lower = name.toString().lowercase()
                    if (lower == "log") {
                        while (j < text.length) {
                            val sub = subscriptDigits[text[j]]
                            when {
                                sub != null -> lower += sub
                                isAsciiDigit(text[j]) -> lower += text[j]
                                else -> break
                            }
                            j++
                        }
                    }
                    out.add(if (lower == "x") Token.Symbol('*') else Token.Identifier(lower))
                    i = j
                    continue
                }
                val symbol = symbolMap[c] ?: return null
                out.add(Token.Symbol(symbol))
                i++
            }
            return out
        }

        private fun function(name: String, angleMode: AngleMode): ((Double) -> Double)? = when (name) {
            "sqrt" -> { x -> if (x < 0) Double.NaN else sqrt(x) }
            "cbrt" -> { x -> cbrt(x) }
            "sin" -> { x -> MathFunctions.sin(x, angleMode) }
            "cos" -> { x -> MathFunctions.cos(x, angleMode) }
            "tan" -> { x -> MathFunctions.tan(x, angleMode) }
            "asin", "arcsin" -> { x -> MathFunctions.asin(x, angleMode) }
            "acos", "arccos" -> { x -> MathFunctions.acos(x, angleMode) }
            "atan", "arctan" -> { x -> MathFunctions.atan(x, angleMode) }
            "sinh" -> { x -> kotlin.math.sinh(x) }
            "cosh" -> { x -> kotlin.math.cosh(x) }
            "tanh" -> { x -> kotlin.math.tanh(x) }
            "ln" -> { x -> if (x <= 0) Double.NaN else ln(x) }
            "log", "log10" -> { x -> if (x <= 0) Double.NaN else log10(x) }
            "log2" -> { x -> if (x <= 0) Double.NaN else log2(x) }
            "exp" -> { x -> exp(x) }
            "abs" -> { x -> abs(x) }
            "round" -> { x -> Math.round(x).toDouble() }
            "floor" -> { x -> floor(x) }
            "ceil" -> { x -> ceil(x) }
            else -> null
        }
    }

    private val current: Token? get() = tokens.getOrNull(position)

    private fun consume(symbol: Char): Boolean {
        if (current == Token.Symbol(symbol)) {
            position++
            return true
        }
        return false
    }

    /** expression := term (('+' | '-') term)* */
    private fun parseExpression(): Value? {
        var lhs = parseTerm() ?: return null
        while (true) {
            val c = (current as? Token.Symbol)?.char
            if (c != '+' && c != '-') break
            position++
            val rhs = parseTerm() ?: return null
            // "200 + 10%" means 200 + 10% of 200
            val amount = if (rhs.isPercent) lhs.value * rhs.value else rhs.value
            lhs = Value(if (c == '+') lhs.value + amount else lhs.value - amount)
        }
        return lhs
    }

    /** term := unary (('*' | '/' | implicit) unary)* */
    private fun parseTerm(): Value? {
        var lhs = parseUnary() ?: return null
        while (true) {
            val token = current ?: break
            if (token == Token.Symbol('*') || token == Token.Symbol('/')) {
                position++
                val rhs = parseUnary() ?: return null
                lhs = if (token == Token.Symbol('*')) {
                    Value(lhs.value * rhs.value)
                } else {
                    if (rhs.value == 0.0) return null
                    Value(lhs.value / rhs.value)
                }
            } else if (startsPrimary(token)) {
                val rhs = parseUnary() ?: return null
                lhs = Value(lhs.value * rhs.value)
            } else {
                break
            }
        }
        return lhs
    }

    private fun startsPrimary(token: Token): Boolean = when (token) {
        is Token.Number, is Token.Identifier -> true
        is Token.Symbol -> token.char == '(' || token.char == '√' || token.char == '∛'
    }

    /** unary := ('-' | '+') unary | power */
    private fun parseUnary(): Value? {
        if (consume('-')) {
            val v = parseUnary() ?: return null
            return v.copy(value = -v.value)
        }
        if (consume('+')) return parseUnary()
        return parsePower()
    }

    /** power := postfix ('^' unary)? */
    private fun parsePower(): Value? {
        val base = parsePostfix() ?: return null
        if (consume('^')) {
            val exponent = parseUnary() ?: return null
            return Value(base.value.pow(exponent.value))
        }
        return base
    }

    /** postfix := primary ('%' | '!' | '²' | '³')* */
    private fun parsePostfix(): Value? {
        var v = parsePrimary() ?: return null
        while (true) {
            val c = (current as? Token.Symbol)?.char ?: return v
            v = when (c) {
                '%' -> Value(v.value / 100, isPercent = true)
                '!' -> Value(MathFunctions.factorial(v.value))
                '²' -> Value(v.value * v.value)
                '³' -> Value(v.value * v.value * v.value)
                else -> return v
            }
            position++
        }
    }

    private fun parseArgument(): Double? =
        if (current == Token.Symbol('(')) parsePrimary()?.value else parsePower()?.value

    private fun parsePrimary(): Value? {
        val token = current ?: return null
        position++
        return when (token) {
            is Token.Number -> Value(token.value)
            is Token.Symbol -> when (token.char) {
                '(' -> {
                    val inner = parseExpression() ?: return null
                    consume(')') // tolerate a missing closing bracket at the end
                    Value(inner.value)
                }
                '√' -> {
                    val arg = parseArgument() ?: return null
                    if (arg < 0) return null
                    Value(sqrt(arg))
                }
                '∛' -> Value(cbrt(parseArgument() ?: return null))
                else -> null
            }
            is Token.Identifier -> when (token.name) {
                "pi" -> Value(PI)
                "e" -> Value(E)
                else -> {
                    val f = function(token.name, angleMode) ?: return null
                    val arg = parseArgument() ?: return null
                    Value(f(arg))
                }
            }
        }
    }
}
