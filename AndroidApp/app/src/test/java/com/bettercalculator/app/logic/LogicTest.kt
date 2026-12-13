package com.bettercalculator.app.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class CalcFormatTest {
    @Test fun formatsNumbers() {
        assertEquals("5,000", CalcFormat.format(5000.0))
        assertEquals("0.3", CalcFormat.format(0.1 + 0.2))
        assertEquals("-1,234.5", CalcFormat.format(-1234.5))
        assertEquals("1.2345e20", CalcFormat.format(1.2345e20))
        assertEquals("1.5e-10", CalcFormat.format(1.5e-10))
        assertEquals("616.6666667", CalcFormat.format(1850.0 / 3, 10))
        assertEquals("Error", CalcFormat.format(Double.NaN))
    }

    @Test fun groupsEntries() {
        assertEquals("1,234.50", CalcFormat.grouped("1234.50"))
        assertEquals("-12.", CalcFormat.grouped("-12."))
        assertEquals("123", CalcFormat.grouped("123"))
    }
}

class CalculatorEngineTest {
    private fun run(vararg keys: Any): CalculatorEngine {
        val e = CalculatorEngine()
        for (k in keys) when (k) {
            is Int -> e.inputDigit(k)
            "." -> e.inputDecimal()
            "+" -> e.inputOperator(BinaryOperator.ADD)
            "-" -> e.inputOperator(BinaryOperator.SUBTRACT)
            "*" -> e.inputOperator(BinaryOperator.MULTIPLY)
            "/" -> e.inputOperator(BinaryOperator.DIVIDE)
            "^" -> e.inputOperator(BinaryOperator.POWER)
            "=" -> e.evaluate()
            "%" -> e.percent()
            "(" -> e.openParenthesis()
            ")" -> e.closeParenthesis()
            "neg" -> e.negate()
            "del" -> e.backspace()
            "sq" -> e.apply(UnaryFunction.SQUARE)
            "sin" -> e.apply(UnaryFunction.SIN)
            else -> error("unknown key $k")
        }
        return e
    }

    @Test fun precedence() = assertEquals("14", run(2, "+", 3, "*", 4, "=").displayText)
    @Test fun repeatEquals() = assertEquals("8", run(2, "+", 3, "=", "=").displayText)
    @Test fun percentOfBase() = assertEquals("55", run(5, 0, "+", 1, 0, "%", "=").displayText)
    @Test fun parentheses() = assertEquals("20", run(5, "*", "(", 1, "+", 3, ")", "=").displayText)
    @Test fun divideByZero() = assertTrue(run(5, "/", 0, "=").isError)
    @Test fun grouping() = assertEquals("1,234,567", run(1, 2, 3, 4, 5, 6, 7).displayText)
    @Test fun backspace() = assertEquals("12", run(1, 2, 3, "del").displayText)
    @Test fun decimals() = assertEquals("0.3", run(".", 1, "+", ".", 2, "=").displayText)
    @Test fun negate() = assertEquals("-2", run(5, "neg", "+", 3, "=").displayText)
    @Test fun power() = assertEquals("1,024", run(2, "^", 1, 0, "=").displayText)
    @Test fun sin30() = assertEquals("0.5", run(3, 0, "sin").displayText)
    @Test fun operatorReplace() = assertEquals("2", run(5, "+", "-", 3, "=").displayText)

    @Test fun previewAndHistory() {
        val e = CalculatorEngine()
        var saved: Pair<String, String>? = null
        e.onEvaluate = { expr, result, _ -> saved = expr to result }
        listOf(1, 2).forEach { e.inputDigit(it) }
        e.inputOperator(BinaryOperator.MULTIPLY)
        assertEquals("12 ×", e.expressionPreview)
        e.inputDigit(3)
        assertEquals("12 × 3", e.expressionPreview)
        e.apply(UnaryFunction.SQUARE)
        e.evaluate()
        assertEquals("12 × 3²" to "108", saved)
        assertEquals("12 × 3²", e.expressionPreview)
    }

    @Test fun allClearLabel() {
        val e = CalculatorEngine()
        assertTrue(e.showsAllClear)
        e.inputDigit(4)
        assertTrue(!e.showsAllClear)
        e.clear()
        assertEquals("0", e.displayText)
    }
}

class ExpressionParserTest {
    private fun eval(s: String) = ExpressionParser.evaluate(s)

    @Test fun basics() {
        assertEquals(5000.0, eval("500 × 10")!!, 1e-9)
        assertEquals(5000.0, eval("500x10")!!, 1e-9)
        assertEquals(500.0, eval("(1,250 + 750) ÷ 4")!!, 1e-9)
        assertEquals(20.0, eval("√144 + 2^3")!!, 1e-9)
        assertEquals(96.75, eval("£86 + 12.5%")!!, 1e-9)
        assertEquals(0.5, eval("sin(30)")!!, 1e-9)
        assertEquals(-4.0, eval("-2^2")!!, 1e-9)
        assertEquals(120.0, eval("5!")!!, 1e-9)
        assertEquals(2.0, eval("log₁₀(100)")!!, 1e-9)
        assertEquals(2 * Math.PI, eval("2π")!!, 1e-9)
        assertEquals(20.0, eval("200 × 10%")!!, 1e-9)
    }

    @Test fun rejectsWords() {
        assertNull(eval("Type a sum and finish it with "))
        assertNull(eval("Total"))
        assertNull(eval("5 / 0"))
    }
}

class MathNoteProcessorTest {
    @Test fun solvesAndMovesCursor() {
        val out = MathNoteProcessor.process("Title\n500 × 10 =", cursor = 16)
        assertEquals("Title\n500 × 10 = 5,000", out.text)
        assertEquals(out.text.length, out.cursor)
        assertEquals(listOf(17 until 22), out.resultRanges)
        assertEquals("5,000", out.text.substring(out.resultRanges[0].first, out.resultRanges[0].last + 1))
    }

    @Test fun updatesLiveAndKeepsCursorOnLeft() {
        val out = MathNoteProcessor.process("600 × 10 = 5,000", cursor = 1)
        assertEquals("600 × 10 = 6,000", out.text)
        assertEquals(1, out.cursor)
    }

    @Test fun labelsAndProse() {
        assertEquals("Rent split: 1,850 ÷ 3 = 616.6666667",
            MathNoteProcessor.process("Rent split: 1,850 ÷ 3 =", null).text)
        val prose = "Finish it with = to see the answer."
        assertEquals(prose, MathNoteProcessor.process(prose, null).text)
        assertEquals("x = 5", MathNoteProcessor.process("x = 5", null).text)
    }

    @Test fun welcomeNoteIsStable() {
        val body = listOf(
            "500 × 10 = 5,000",
            "(1,250 + 750) ÷ 4 = 500",
            "√144 + 2^3 = 20",
            "Dinner: £86 + 12.5% = 96.75",
            "Rent split: 1,850 ÷ 3 = 616.6666667",
        ).joinToString("\n")
        assertEquals(body, MathNoteProcessor.process(body, null).text)
    }
}

class ConverterTest {
    @Test fun units() {
        val c = UnitCategory.TEMPERATURE
        assertEquals(212.0, Converter.convert(100.0, c.unit("°C"), c.unit("°F"), c, emptyMap()), 1e-9)
        val l = UnitCategory.LENGTH
        assertEquals(1.609344, Converter.convert(1.0, l.unit("mi"), l.unit("km"), l, emptyMap()), 1e-9)
        val cur = UnitCategory.CURRENCY
        val gbp = Converter.convert(86.0, cur.unit("EUR"), cur.unit("GBP"), cur, Converter.fallbackRates)
        assertEquals("75", Converter.format(gbp, cur))
    }
}

class HistoryGroupingTest {
    @Test fun groups() {
        val zone = ZoneOffset.UTC
        val now = LocalDate.of(2026, 12, 13).atTime(12, 0).toInstant(zone).toEpochMilli()
        fun at(y: Int, m: Int, d: Int) = HistoryEntry(expression = "1 + 1", result = "2", value = 2.0,
            timestamp = LocalDate.of(y, m, d).atTime(9, 0).toInstant(zone).toEpochMilli())
        val sections = HistoryGrouping.group(
            listOf(at(2026, 12, 13), at(2026, 12, 12), at(2026, 12, 9), at(2026, 11, 20), at(2026, 10, 2), at(2025, 10, 2)),
            now, zone, Locale.UK,
        )
        assertEquals(
            listOf("Today", "Yesterday", "Previous 7 Days", "Previous 30 Days", "October", "October 2025"),
            sections.map { it.title },
        )
    }
}
