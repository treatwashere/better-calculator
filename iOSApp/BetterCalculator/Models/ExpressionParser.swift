import Foundation

/// Recursive-descent parser for free-typed maths in Maths Notes, e.g. `500 × 10`,
/// `(1,250 + 750) ÷ 4`, `√144 + 2^3`, `£80 + 15%`, `sin(30)`.
struct ExpressionParser {
    enum Token: Equatable {
        case number(Double)
        case symbol(Character)
        case identifier(String)
    }

    private struct Value {
        var value: Double
        var isPercent = false
    }

    private let tokens: [Token]
    private var position = 0
    private let angleMode: AngleMode

    static func evaluate(_ text: String, angleMode: AngleMode = .degrees) -> Double? {
        guard let tokens = tokenize(text), !tokens.isEmpty else { return nil }
        var parser = ExpressionParser(tokens: tokens, angleMode: angleMode)
        guard let result = parser.parseExpression(),
              parser.position == tokens.count,
              result.value.isFinite else { return nil }
        return result.value
    }

    private init(tokens: [Token], angleMode: AngleMode) {
        self.tokens = tokens
        self.angleMode = angleMode
    }

    // MARK: Tokenizer

    private static let subscriptDigits: [Character: Character] = [
        "₀": "0", "₁": "1", "₂": "2", "₃": "3", "₄": "4",
        "₅": "5", "₆": "6", "₇": "7", "₈": "8", "₉": "9",
    ]

    private static let symbolMap: [Character: Character] = [
        "+": "+", "-": "-", "−": "-", "–": "-",
        "*": "*", "×": "*", "·": "*", "∙": "*",
        "/": "/", "÷": "/",
        "^": "^", "(": "(", "[": "(", ")": ")", "]": ")",
        "%": "%", "!": "!", "²": "²", "³": "³", "√": "√", "∛": "∛",
    ]

    static func tokenize(_ text: String) -> [Token]? {
        var output: [Token] = []
        let chars = Array(text)
        var i = 0
        func isDigit(_ c: Character) -> Bool { c.isASCII && c.isNumber }

        while i < chars.count {
            let c = chars[i]
            if c.isWhitespace || "$£€¥₹".contains(c) {
                i += 1
                continue
            }
            if isDigit(c) || (c == "." && i + 1 < chars.count && isDigit(chars[i + 1])) {
                var j = i
                var literal = ""
                while j < chars.count {
                    let d = chars[j]
                    if isDigit(d) || d == "." {
                        literal.append(d)
                    } else if d == ",", j + 1 < chars.count, isDigit(chars[j + 1]) {
                        // grouping separator – skip
                    } else {
                        break
                    }
                    j += 1
                }
                guard let value = Double(literal) else { return nil }
                output.append(.number(value))
                i = j
                continue
            }
            if c == "π" {
                output.append(.identifier("pi"))
                i += 1
                continue
            }
            if c.isLetter {
                var j = i
                var name = ""
                while j < chars.count, chars[j].isLetter, chars[j] != "π" {
                    name.append(chars[j])
                    j += 1
                }
                var lower = name.lowercased()
                if lower == "log" {
                    while j < chars.count {
                        if let sub = subscriptDigits[chars[j]] {
                            lower.append(sub)
                        } else if isDigit(chars[j]) {
                            lower.append(chars[j])
                        } else {
                            break
                        }
                        j += 1
                    }
                }
                if lower == "x" {
                    output.append(.symbol("*"))
                } else {
                    output.append(.identifier(lower))
                }
                i = j
                continue
            }
            guard let symbol = symbolMap[c] else { return nil }
            output.append(.symbol(symbol))
            i += 1
        }
        return output
    }

    // MARK: Grammar

    private var current: Token? {
        position < tokens.count ? tokens[position] : nil
    }

    private mutating func consume(_ symbol: Character) -> Bool {
        if current == .symbol(symbol) {
            position += 1
            return true
        }
        return false
    }

    /// expression := term (('+' | '-') term)*
    private mutating func parseExpression() -> Value? {
        guard var lhs = parseTerm() else { return nil }
        while case .symbol(let c)? = current, c == "+" || c == "-" {
            position += 1
            guard let rhs = parseTerm() else { return nil }
            // "200 + 10%" means 200 + 10% of 200
            let amount = rhs.isPercent ? lhs.value * rhs.value : rhs.value
            lhs = Value(value: c == "+" ? lhs.value + amount : lhs.value - amount)
        }
        return lhs
    }

    /// term := unary (('*' | '/' | implicit) unary)*
    private mutating func parseTerm() -> Value? {
        guard var lhs = parseUnary() else { return nil }
        while let token = current {
            if token == .symbol("*") || token == .symbol("/") {
                position += 1
                guard let rhs = parseUnary() else { return nil }
                if token == .symbol("*") {
                    lhs = Value(value: lhs.value * rhs.value)
                } else {
                    guard rhs.value != 0 else { return nil }
                    lhs = Value(value: lhs.value / rhs.value)
                }
            } else if startsPrimary(token) {
                guard let rhs = parseUnary() else { return nil }
                lhs = Value(value: lhs.value * rhs.value)
            } else {
                break
            }
        }
        return lhs
    }

    private func startsPrimary(_ token: Token) -> Bool {
        switch token {
        case .number, .identifier: return true
        case .symbol(let c): return c == "(" || c == "√" || c == "∛"
        }
    }

    /// unary := ('-' | '+') unary | power
    private mutating func parseUnary() -> Value? {
        if consume("-") {
            guard var v = parseUnary() else { return nil }
            v.value = -v.value
            return v
        }
        if consume("+") { return parseUnary() }
        return parsePower()
    }

    /// power := postfix ('^' unary)?
    private mutating func parsePower() -> Value? {
        guard let base = parsePostfix() else { return nil }
        if consume("^") {
            guard let exponent = parseUnary() else { return nil }
            return Value(value: pow(base.value, exponent.value))
        }
        return base
    }

    /// postfix := primary ('%' | '!' | '²' | '³')*
    private mutating func parsePostfix() -> Value? {
        guard var v = parsePrimary() else { return nil }
        while case .symbol(let c)? = current {
            switch c {
            case "%": v = Value(value: v.value / 100, isPercent: true)
            case "!": v = Value(value: MathFunctions.factorial(v.value))
            case "²": v = Value(value: v.value * v.value)
            case "³": v = Value(value: v.value * v.value * v.value)
            default: return v
            }
            position += 1
        }
        return v
    }

    private mutating func parseArgument() -> Double? {
        if current == .symbol("(") {
            return parsePrimary()?.value
        }
        return parsePower()?.value
    }

    private mutating func parsePrimary() -> Value? {
        guard let token = current else { return nil }
        position += 1
        switch token {
        case .number(let value):
            return Value(value: value)
        case .symbol("("):
            guard let inner = parseExpression() else { return nil }
            _ = consume(")") // tolerate a missing closing bracket at the end
            return Value(value: inner.value)
        case .symbol("√"):
            guard let arg = parseArgument(), arg >= 0 else { return nil }
            return Value(value: arg.squareRoot())
        case .symbol("∛"):
            guard let arg = parseArgument() else { return nil }
            return Value(value: cbrt(arg))
        case .identifier(let name):
            switch name {
            case "pi": return Value(value: .pi)
            case "e": return Value(value: M_E)
            default:
                guard let function = Self.function(named: name, angleMode: angleMode),
                      let arg = parseArgument() else { return nil }
                return Value(value: function(arg))
            }
        default:
            return nil
        }
    }

    private static func function(named name: String, angleMode: AngleMode) -> ((Double) -> Double)? {
        switch name {
        case "sqrt": return { $0 < 0 ? .nan : $0.squareRoot() }
        case "cbrt": return { cbrt($0) }
        case "sin": return { MathFunctions.sin($0, angleMode) }
        case "cos": return { MathFunctions.cos($0, angleMode) }
        case "tan": return { MathFunctions.tan($0, angleMode) }
        case "asin", "arcsin": return { MathFunctions.asin($0, angleMode) }
        case "acos", "arccos": return { MathFunctions.acos($0, angleMode) }
        case "atan", "arctan": return { MathFunctions.atan($0, angleMode) }
        case "sinh": return { sinh($0) }
        case "cosh": return { cosh($0) }
        case "tanh": return { tanh($0) }
        case "ln": return { $0 <= 0 ? .nan : log($0) }
        case "log", "log10": return { $0 <= 0 ? .nan : log10($0) }
        case "log2": return { $0 <= 0 ? .nan : log2($0) }
        case "exp": return { exp($0) }
        case "abs": return { abs($0) }
        case "round": return { $0.rounded() }
        case "floor": return { floor($0) }
        case "ceil": return { ceil($0) }
        default: return nil
        }
    }
}
