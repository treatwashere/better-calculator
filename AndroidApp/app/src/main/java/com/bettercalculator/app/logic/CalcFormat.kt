package com.bettercalculator.app.logic

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.min

/** Number formatting shared by the display, history, converter and Maths Notes. */
object CalcFormat {

    /** Formats a computed value, e.g. `5000.0` → `5,000`, `1e20` → `1e20`. */
    fun format(value: Double, maxSignificantDigits: Int = 15): String {
        if (!value.isFinite()) return "Error"
        if (value == 0.0) return "0"
        val magnitude = abs(value)
        val decimal = BigDecimal.valueOf(value)
        if (magnitude >= 1e16 || magnitude < 1e-9) {
            val rounded = decimal.round(MathContext(min(maxSignificantDigits, 10), RoundingMode.HALF_EVEN))
            val exponent = rounded.precision() - rounded.scale() - 1
            val mantissa = rounded.movePointLeft(exponent).stripTrailingZeros().toPlainString()
            return "${mantissa}e$exponent"
        }
        val rounded = decimal.round(MathContext(maxSignificantDigits, RoundingMode.HALF_EVEN)).stripTrailingZeros()
        return grouped(rounded.toPlainString())
    }

    /**
     * Adds grouping separators to a raw, in-progress entry such as `1234.50` → `1,234.50`,
     * keeping trailing zeros and a trailing decimal point.
     */
    fun grouped(entry: String): String {
        var body = entry
        var sign = ""
        if (body.startsWith("-")) {
            sign = "-"
            body = body.substring(1)
        }
        val dot = body.indexOf('.')
        val integerPart = if (dot >= 0) body.substring(0, dot) else body
        val fraction = if (dot >= 0) body.substring(dot) else ""
        val builder = StringBuilder()
        integerPart.reversed().forEachIndexed { index, c ->
            if (index > 0 && index % 3 == 0) builder.append(',')
            builder.append(c)
        }
        var grouped = builder.reverse().toString()
        if (grouped.isEmpty()) grouped = "0"
        return sign + grouped + fraction
    }

    /** Parses a formatted number back into a Double (accepts grouping separators). */
    fun parse(text: String): Double? {
        val cleaned = text.replace(",", "").replace("−", "-").trim()
        if (cleaned.isEmpty()) return null
        if (!cleaned.all { it.isDigit() || it == '.' || it == '-' || it == 'e' || it == 'E' || it == '+' }) return null
        return cleaned.toDoubleOrNull()
    }
}
