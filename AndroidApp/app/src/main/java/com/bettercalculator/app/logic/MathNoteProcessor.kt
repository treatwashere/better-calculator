package com.bettercalculator.app.logic

/**
 * Finds lines ending in `=` inside a Maths Note, evaluates them and writes the answer after the
 * equals sign (`500 × 10 =` → `500 × 10 = 5,000`). Answers stay live: editing the left-hand
 * side updates the result.
 */
object MathNoteProcessor {
    data class Output(
        val text: String,
        val cursor: Int,
        /** Character ranges of the computed answers, for orange highlighting. */
        val resultRanges: List<IntRange>,
    )

    data class SolvedLine(
        val line: String,
        val resultStart: Int,
        val resultLength: Int,
        val equalsOffset: Int,
        val result: String,
    )

    fun process(text: String, cursor: Int?): Output {
        val lines = text.split("\n")
        val newLines = mutableListOf<String>()
        val ranges = mutableListOf<IntRange>()
        var oldOffset = 0
        var newOffset = 0
        var newCursor = cursor ?: 0
        var cursorResolved = cursor == null

        for (line in lines) {
            val solved = solve(line)
            val newLine = solved?.line ?: line

            if (!cursorResolved && cursor != null && cursor >= oldOffset && cursor <= oldOffset + line.length) {
                val inLine = cursor - oldOffset
                newCursor = if (solved != null && newLine != line && inLine > solved.equalsOffset) {
                    newOffset + newLine.length
                } else {
                    newOffset + minOf(inLine, newLine.length)
                }
                cursorResolved = true
            }
            if (solved != null) {
                val start = newOffset + solved.resultStart
                ranges.add(start until start + solved.resultLength)
            }
            newLines.add(newLine)
            oldOffset += line.length + 1
            newOffset += newLine.length + 1
        }

        val result = newLines.joinToString("\n")
        return Output(result, newCursor.coerceIn(0, result.length), ranges)
    }

    fun solve(line: String): SolvedLine? {
        val equals = line.indexOf('=')
        if (equals < 0) return null
        val lhs = line.substring(0, equals)
        val rhs = line.substring(equals + 1)
        val value = evaluateLeftSide(lhs) ?: return null

        val rhsTrimmed = rhs.trim()
        val isReplaceable = rhsTrimmed.isEmpty() || CalcFormat.parse(rhsTrimmed) != null
        if (!isReplaceable) return null

        val result = CalcFormat.format(value, maxSignificantDigits = 10)
        val prefix = "$lhs= "
        return SolvedLine(
            line = prefix + result,
            resultStart = prefix.length,
            resultLength = result.length,
            equalsOffset = lhs.length,
            result = result,
        )
    }

    /** Evaluates the part before `=`. A label such as `Rent split: 1,850 ÷ 3` is allowed. */
    fun evaluateLeftSide(lhs: String): Double? {
        val trimmed = lhs.trim()
        if (trimmed.isEmpty()) return null
        ExpressionParser.evaluate(trimmed)?.let { return it }
        val colon = trimmed.lastIndexOf(':')
        if (colon >= 0) return ExpressionParser.evaluate(trimmed.substring(colon + 1))
        return null
    }

    fun results(text: String): List<String> = text.split("\n").mapNotNull { solve(it)?.result }
}
