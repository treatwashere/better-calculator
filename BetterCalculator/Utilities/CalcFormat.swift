import Foundation

/// Number formatting shared by the calculator display, history, converter and Maths Notes.
enum CalcFormat {
    private static var decimalFormatters: [Int: NumberFormatter] = [:]
    private static var scientificFormatters: [Int: NumberFormatter] = [:]

    private static func decimalFormatter(_ digits: Int) -> NumberFormatter {
        if let cached = decimalFormatters[digits] { return cached }
        let f = NumberFormatter()
        f.locale = Locale(identifier: "en_US")
        f.numberStyle = .decimal
        f.usesGroupingSeparator = true
        f.groupingSeparator = ","
        f.groupingSize = 3
        f.decimalSeparator = "."
        f.usesSignificantDigits = true
        f.minimumSignificantDigits = 1
        f.maximumSignificantDigits = digits
        decimalFormatters[digits] = f
        return f
    }

    private static func scientificFormatter(_ digits: Int) -> NumberFormatter {
        if let cached = scientificFormatters[digits] { return cached }
        let f = NumberFormatter()
        f.locale = Locale(identifier: "en_US")
        f.numberStyle = .scientific
        f.usesSignificantDigits = true
        f.minimumSignificantDigits = 1
        f.maximumSignificantDigits = digits
        f.exponentSymbol = "e"
        scientificFormatters[digits] = f
        return f
    }

    /// Formats a computed value, e.g. `5000` → `5,000`, `1e20` → `1e20`.
    static func string(from value: Double, maxSignificantDigits: Int = 15) -> String {
        guard value.isFinite else { return "Error" }
        if value == 0 { return "0" }
        let magnitude = abs(value)
        if magnitude >= 1e16 || magnitude < 1e-9 {
            let f = scientificFormatter(min(maxSignificantDigits, 10))
            return f.string(from: NSNumber(value: value)) ?? String(value)
        }
        return decimalFormatter(maxSignificantDigits).string(from: NSNumber(value: value)) ?? String(value)
    }

    /// Adds grouping separators to a raw, in-progress entry such as `1234.50` → `1,234.50`,
    /// preserving trailing zeros and a trailing decimal point.
    static func grouped(entry: String) -> String {
        var body = entry
        var sign = ""
        if body.hasPrefix("-") {
            sign = "-"
            body.removeFirst()
        }
        let parts = body.split(separator: ".", omittingEmptySubsequences: false)
        let integerPart = parts.first.map(String.init) ?? "0"
        var groupedReversed = ""
        for (index, character) in integerPart.reversed().enumerated() {
            if index > 0 && index % 3 == 0 { groupedReversed.append(",") }
            groupedReversed.append(character)
        }
        var grouped = String(groupedReversed.reversed())
        if grouped.isEmpty { grouped = "0" }
        if parts.count > 1 {
            grouped += "." + parts[1]
        }
        return sign + grouped
    }

    /// Parses a formatted number back into a `Double` (accepts grouping separators).
    static func parse(_ text: String) -> Double? {
        let cleaned = text
            .replacingOccurrences(of: ",", with: "")
            .replacingOccurrences(of: "−", with: "-")
            .trimmingCharacters(in: .whitespaces)
        guard !cleaned.isEmpty else { return nil }
        return Double(cleaned)
    }
}
