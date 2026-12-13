package com.bettercalculator.app.logic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

enum class AngleMode { DEGREES, RADIANS }

/** Small numeric helpers shared by the keypad engine and the Maths Notes parser. */
object MathFunctions {

    fun factorial(x: Double): Double {
        if (x < 0 && x == floor(x)) return Double.NaN
        if (x == floor(x)) {
            if (x > 170) return Double.POSITIVE_INFINITY
            var result = 1.0
            var i = 2.0
            while (i <= x) {
                result *= i
                i += 1
            }
            return result
        }
        return gamma(x + 1)
    }

    /** Lanczos approximation of the gamma function (for non-integer factorials). */
    fun gamma(x: Double): Double {
        if (x < 0.5) return PI / (sin(PI * x) * gamma(1 - x))
        val g = 7.0
        val c = doubleArrayOf(
            0.99999999999980993, 676.5203681218851, -1259.1392167224028,
            771.32342877765313, -176.61502916214059, 12.507343278686905,
            -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7,
        )
        val z = x - 1
        var a = c[0]
        val t = z + g + 0.5
        for (i in 1 until 9) a += c[i] / (z + i)
        return Math.sqrt(2 * PI) * t.pow(z + 0.5) * exp(-t) * a
    }

    fun nthRoot(x: Double, n: Double): Double {
        if (n == 0.0) return Double.NaN
        if (x < 0) {
            // Odd integer roots of negative numbers are real.
            if (n == floor(n) && n.toLong() % 2 != 0L) return -((-x).pow(1 / n))
            return Double.NaN
        }
        return x.pow(1 / n)
    }

    private fun toRadians(x: Double, mode: AngleMode) = if (mode == AngleMode.DEGREES) x * PI / 180 else x
    private fun fromRadians(x: Double, mode: AngleMode) = if (mode == AngleMode.DEGREES) x * 180 / PI else x

    fun sin(x: Double, mode: AngleMode): Double {
        if (mode == AngleMode.DEGREES && x % 180 == 0.0) return 0.0
        return kotlin.math.sin(toRadians(x, mode))
    }

    fun cos(x: Double, mode: AngleMode): Double {
        if (mode == AngleMode.DEGREES && (x - 90) % 180 == 0.0) return 0.0
        return kotlin.math.cos(toRadians(x, mode))
    }

    fun tan(x: Double, mode: AngleMode): Double {
        if (mode == AngleMode.DEGREES) {
            val r = x % 180
            if (r == 0.0) return 0.0
            if (abs(r) == 90.0) return Double.NaN
        }
        return kotlin.math.tan(toRadians(x, mode))
    }

    fun asin(x: Double, mode: AngleMode) = fromRadians(kotlin.math.asin(x), mode)
    fun acos(x: Double, mode: AngleMode) = fromRadians(kotlin.math.acos(x), mode)
    fun atan(x: Double, mode: AngleMode) = fromRadians(kotlin.math.atan(x), mode)

    fun logBase(x: Double, base: Double) = ln(x) / ln(base)
}
