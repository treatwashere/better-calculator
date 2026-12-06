import Foundation

/// Finds lines ending in `=` inside a Maths Note, evaluates them and writes the answer after the
/// equals sign (`500 × 10 =` → `500 × 10 = 5,000`). Answers stay live: editing the left-hand
/// side updates the result.
enum MathNoteProcessor {
    struct Output {
        var text: String
        var cursor: Int
        /// UTF-16 ranges of the computed answers, for orange highlighting.
        var resultRanges: [NSRange]
    }

    struct SolvedLine {
        var line: String
        var resultRange: NSRange
        var equalsOffset: Int
        var result: String
    }

    static func process(_ text: String, cursor: Int?) -> Output {
        let lines = text.components(separatedBy: "\n")
        var newLines: [String] = []
        var ranges: [NSRange] = []
        var oldOffset = 0
        var newOffset = 0
        var newCursor = cursor ?? 0
        var cursorResolved = cursor == nil

        for line in lines {
            let oldLength = (line as NSString).length
            var newLine = line
            var solved: SolvedLine?
            if let s = solve(line) {
                solved = s
                newLine = s.line
            }
            let newLength = (newLine as NSString).length

            if !cursorResolved, let c = cursor, c >= oldOffset, c <= oldOffset + oldLength {
                let inLine = c - oldOffset
                if let s = solved, newLine != line, inLine > s.equalsOffset {
                    newCursor = newOffset + newLength
                } else {
                    newCursor = newOffset + min(inLine, newLength)
                }
                cursorResolved = true
            }
            if let s = solved {
                ranges.append(NSRange(location: newOffset + s.resultRange.location, length: s.resultRange.length))
            }
            newLines.append(newLine)
            oldOffset += oldLength + 1
            newOffset += newLength + 1
        }

        let result = newLines.joined(separator: "\n")
        return Output(text: result, cursor: min(max(newCursor, 0), (result as NSString).length), resultRanges: ranges)
    }

    static func solve(_ line: String) -> SolvedLine? {
        guard let equals = line.firstIndex(of: "=") else { return nil }
        let lhs = String(line[..<equals])
        let rhs = String(line[line.index(after: equals)...])
        guard let value = evaluateLeftSide(lhs) else { return nil }

        let rhsTrimmed = rhs.trimmingCharacters(in: .whitespaces)
        let isReplaceable = rhsTrimmed.isEmpty || CalcFormat.parse(rhsTrimmed) != nil
        guard isReplaceable else { return nil }

        let result = CalcFormat.string(from: value, maxSignificantDigits: 10)
        let prefix = lhs + "= "
        return SolvedLine(
            line: prefix + result,
            resultRange: NSRange(location: (prefix as NSString).length, length: (result as NSString).length),
            equalsOffset: (lhs as NSString).length,
            result: result
        )
    }

    /// Evaluates the part before `=`. A label such as `Rent split: 1,850 ÷ 3` is allowed.
    static func evaluateLeftSide(_ lhs: String) -> Double? {
        let trimmed = lhs.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return nil }
        if let value = ExpressionParser.evaluate(trimmed) { return value }
        if let colon = trimmed.lastIndex(of: ":") {
            let expression = String(trimmed[trimmed.index(after: colon)...])
            return ExpressionParser.evaluate(expression)
        }
        return nil
    }

    static func results(in text: String) -> [String] {
        text.components(separatedBy: "\n").compactMap { solve($0)?.result }
    }
}
