import Foundation
import Observation

// MARK: - Expression building blocks

enum BinaryOperator: String, Codable, Hashable {
    case add, subtract, multiply, divide, power, root, ee, powerReversed, logBase

    var symbol: String {
        switch self {
        case .add: return "+"
        case .subtract: return "−"
        case .multiply: return "×"
        case .divide: return "÷"
        case .power: return "^"
        case .root: return "ʸ√"
        case .ee: return "E"
        case .powerReversed: return "yˣ"
        case .logBase: return "logᵧ"
        }
    }

    var precedence: Int {
        switch self {
        case .add, .subtract: return 1
        case .multiply, .divide: return 2
        case .power, .root, .ee, .powerReversed, .logBase: return 3
        }
    }

    var isRightAssociative: Bool { self == .power || self == .powerReversed }

    func apply(_ a: Double, _ b: Double) -> Double {
        switch self {
        case .add: return a + b
        case .subtract: return a - b
        case .multiply: return a * b
        case .divide: return b == 0 ? .nan : a / b
        case .power: return pow(a, b)
        case .root: return MathFunctions.nthRoot(a, b)      // x ʸ√ y → y-th root of x
        case .ee: return a * pow(10, b)                     // x EE y → x × 10^y
        case .powerReversed: return pow(b, a)               // x yˣ y → y^x
        case .logBase: return log(a) / log(b)               // x logᵧ y → log base y of x
        }
    }
}

enum ExprToken: Equatable {
    case number(Double, String)
    case op(BinaryOperator)
    case open
    case close
}

enum UnaryFunction: Hashable {
    case square, cube, exp, tenPower, twoPower, reciprocal, squareRoot, cubeRoot
    case ln, log10, log2, factorial
    case sin, cos, tan, asin, acos, atan
    case sinh, cosh, tanh, asinh, acosh, atanh

    func evaluate(_ x: Double, angle: AngleMode) -> Double {
        switch self {
        case .square: return x * x
        case .cube: return x * x * x
        case .exp: return Foundation.exp(x)
        case .tenPower: return pow(10, x)
        case .twoPower: return pow(2, x)
        case .reciprocal: return x == 0 ? .nan : 1 / x
        case .squareRoot: return x < 0 ? .nan : x.squareRoot()
        case .cubeRoot: return cbrt(x)
        case .ln: return x <= 0 ? .nan : Foundation.log(x)
        case .log10: return x <= 0 ? .nan : Foundation.log10(x)
        case .log2: return x <= 0 ? .nan : Foundation.log2(x)
        case .factorial: return MathFunctions.factorial(x)
        case .sin: return MathFunctions.sin(x, angle)
        case .cos: return MathFunctions.cos(x, angle)
        case .tan: return MathFunctions.tan(x, angle)
        case .asin: return MathFunctions.asin(x, angle)
        case .acos: return MathFunctions.acos(x, angle)
        case .atan: return MathFunctions.atan(x, angle)
        case .sinh: return Foundation.sinh(x)
        case .cosh: return Foundation.cosh(x)
        case .tanh: return Foundation.tanh(x)
        case .asinh: return Foundation.asinh(x)
        case .acosh: return Foundation.acosh(x)
        case .atanh: return Foundation.atanh(x)
        }
    }

    func label(for operand: String) -> String {
        let simple = UnaryFunction.isSimple(operand)
        let wrapped = simple ? operand : "(\(operand))"
        let call = operand.hasPrefix("(") && operand.hasSuffix(")") ? operand : "(\(operand))"
        switch self {
        case .square: return "\(wrapped)²"
        case .cube: return "\(wrapped)³"
        case .exp: return "e^\(wrapped)"
        case .tenPower: return "10^\(wrapped)"
        case .twoPower: return "2^\(wrapped)"
        case .reciprocal: return "1/\(wrapped)"
        case .squareRoot: return "√\(wrapped)"
        case .cubeRoot: return "∛\(wrapped)"
        case .ln: return "ln\(call)"
        case .log10: return "log₁₀\(call)"
        case .log2: return "log₂\(call)"
        case .factorial: return "\(wrapped)!"
        case .sin: return "sin\(call)"
        case .cos: return "cos\(call)"
        case .tan: return "tan\(call)"
        case .asin: return "sin⁻¹\(call)"
        case .acos: return "cos⁻¹\(call)"
        case .atan: return "tan⁻¹\(call)"
        case .sinh: return "sinh\(call)"
        case .cosh: return "cosh\(call)"
        case .tanh: return "tanh\(call)"
        case .asinh: return "sinh⁻¹\(call)"
        case .acosh: return "cosh⁻¹\(call)"
        case .atanh: return "tanh⁻¹\(call)"
        }
    }

    private static func isSimple(_ operand: String) -> Bool {
        if operand.hasPrefix("(") && operand.hasSuffix(")") { return true }
        return operand.allSatisfy { $0.isNumber || $0 == "." || $0 == "," || $0 == "π" || $0 == "e" }
    }
}

// MARK: - Engine

/// Calculator state machine. Builds an expression from key presses and evaluates it with
/// standard operator precedence, like the modern iOS Calculator.
@Observable
final class CalculatorEngine {
    enum EntryState {
        /// The user is typing digits into `entryText`.
        case typing
        /// `entryValue` holds a computed value (result, constant, function output).
        case result
        /// An operator or "(" was just pressed; the next digit starts a new operand.
        case awaiting
    }

    static let maxDigits = 16

    private(set) var tokens: [ExprToken] = []
    private(set) var entryText = "0"
    private(set) var entryValue: Double = 0
    private(set) var entryLabel: String?
    private(set) var state: EntryState = .result
    private(set) var isError = false
    private(set) var lastExpression: String?
    private(set) var memory: Double?
    var angleMode: AngleMode = .degrees
    var isSecond = false

    @ObservationIgnored private var lastOperation: (op: BinaryOperator, value: Double, label: String)?
    /// Called after every successful `=` with (expression, formatted result, value).
    @ObservationIgnored var onEvaluate: ((String, String, Double) -> Void)?

    // MARK: Derived state

    var currentValue: Double {
        state == .typing ? (Double(entryText) ?? 0) : entryValue
    }

    var displayText: String {
        if isError { return "Error" }
        return state == .typing ? CalcFormat.grouped(entry: entryText) : CalcFormat.string(from: entryValue)
    }

    private var currentLabel: String {
        entryLabel ?? displayText
    }

    var expressionPreview: String {
        if isError || tokens.isEmpty { return lastExpression ?? "" }
        var parts = tokens
        if state != .awaiting {
            parts.append(.number(currentValue, currentLabel))
        }
        return Self.render(parts)
    }

    var activeOperator: BinaryOperator? {
        guard state == .awaiting, case .op(let op)? = tokens.last else { return nil }
        return op
    }

    var showsAllClear: Bool {
        !(state == .typing && entryText != "0")
    }

    var openParenthesisCount: Int {
        tokens.filter { $0 == .open }.count
    }

    var hasMemory: Bool { memory != nil }

    // MARK: Input

    func inputDigit(_ digit: Int) {
        resetIfError()
        if state != .typing { beginTyping() }
        let digitCount = entryText.filter(\.isNumber).count
        guard digitCount < Self.maxDigits else { return }
        if entryText == "0" {
            entryText = "\(digit)"
        } else if entryText == "-0" {
            entryText = "-\(digit)"
        } else {
            entryText += "\(digit)"
        }
    }

    func inputDecimal() {
        resetIfError()
        if state != .typing { beginTyping() }
        if !entryText.contains(".") { entryText += "." }
    }

    func inputOperator(_ op: BinaryOperator) {
        resetIfError()
        if state == .awaiting {
            if case .op? = tokens.last {
                tokens[tokens.count - 1] = .op(op)
                return
            }
            if tokens.last == .open { return }
        }
        let value = currentValue
        commitEntry()
        tokens.append(.op(op))
        entryValue = value
        entryLabel = nil
        state = .awaiting
        lastExpression = nil
    }

    func openParenthesis() {
        resetIfError()
        switch state {
        case .awaiting:
            break
        case .typing:
            if !(tokens.isEmpty && entryText == "0") {
                commitEntry()
                tokens.append(.op(.multiply))
            }
        case .result:
            if tokens.isEmpty {
                lastExpression = nil
            } else {
                commitEntry()
                tokens.append(.op(.multiply))
            }
        }
        tokens.append(.open)
        entryValue = 0
        entryLabel = nil
        state = .awaiting
    }

    func closeParenthesis() {
        guard !isError, openParenthesisCount > 0 else { return }
        if state == .awaiting && tokens.last == .open { return }
        commitEntry()
        guard let openIndex = tokens.lastIndex(of: .open) else { return }
        let inner = Array(tokens[(openIndex + 1)...])
        let label = "(" + Self.render(inner) + ")"
        tokens.removeSubrange(openIndex...)
        guard let value = Self.evaluate(inner), value.isFinite else {
            setError(expression: label)
            return
        }
        entryValue = value
        entryLabel = label
        state = .result
    }

    func evaluate() {
        if isError {
            allClear()
            return
        }
        var expression = tokens
        if tokens.isEmpty {
            guard state == .result, let last = lastOperation else {
                entryValue = currentValue
                entryLabel = nil
                state = .result
                return
            }
            // Repeated "=" re-applies the last operation (2 + 3 = = → 8).
            expression = [.number(entryValue, CalcFormat.string(from: entryValue)), .op(last.op), .number(last.value, last.label)]
        } else {
            expression.append(.number(currentValue, currentLabel))
            for _ in 0..<expression.filter({ $0 == .open }).count {
                expression.append(.close)
            }
        }

        let text = Self.render(expression)
        guard let result = Self.evaluate(expression), result.isFinite else {
            setError(expression: text)
            return
        }

        if expression.count >= 3,
           case .number(let value, let label)? = expression.last,
           case .op(let op) = expression[expression.count - 2] {
            lastOperation = (op, value, label)
        } else {
            lastOperation = nil
        }

        tokens = []
        entryValue = result
        entryLabel = nil
        state = .result
        lastExpression = text
        onEvaluate?(text, CalcFormat.string(from: result), result)
    }

    func apply(_ function: UnaryFunction) {
        resetIfError()
        let x = currentValue
        let label = function.label(for: currentLabel)
        let value = function.evaluate(x, angle: angleMode)
        guard value.isFinite else {
            setError(expression: label)
            return
        }
        entryValue = value
        entryLabel = label
        state = .result
        if tokens.isEmpty { lastExpression = nil }
    }

    func insertConstant(_ value: Double, label: String?) {
        resetIfError()
        entryValue = value
        entryLabel = label
        state = .result
        if tokens.isEmpty { lastExpression = nil }
    }

    func insertRandom() {
        insertConstant(Double.random(in: 0..<1), label: nil)
    }

    func percent() {
        resetIfError()
        let x = currentValue
        var value = x / 100
        // 50 + 10% → 50 + 5, like the iOS Calculator.
        if tokens.count >= 2,
           case .op(let op)? = tokens.last, op == .add || op == .subtract,
           case .number(let base, _) = tokens[tokens.count - 2] {
            value = base * x / 100
        }
        let label = currentLabel + "%"
        entryValue = value
        entryLabel = label
        state = .result
    }

    func negate() {
        resetIfError()
        switch state {
        case .typing:
            if entryText.hasPrefix("-") {
                entryText.removeFirst()
            } else {
                entryText = "-" + entryText
            }
        case .awaiting:
            entryText = "-0"
            entryLabel = nil
            state = .typing
        case .result:
            entryValue = -entryValue
            entryLabel = entryLabel.map { "−(\($0))" }
        }
    }

    func backspace() {
        guard !isError, state == .typing else { return }
        entryText.removeLast()
        if entryText.isEmpty || entryText == "-" {
            entryText = "0"
        }
    }

    /// "C" clears the current entry, "AC" clears everything.
    func clear() {
        if showsAllClear {
            allClear()
        } else {
            entryText = "0"
            entryLabel = nil
        }
    }

    func allClear() {
        tokens = []
        entryText = "0"
        entryValue = 0
        entryLabel = nil
        state = .result
        isError = false
        lastExpression = nil
        lastOperation = nil
    }

    // MARK: Memory

    func memoryClear() { memory = nil }

    func memoryAdd() {
        resetIfError()
        memory = (memory ?? 0) + currentValue
        settleEntry()
    }

    func memorySubtract() {
        resetIfError()
        memory = (memory ?? 0) - currentValue
        settleEntry()
    }

    func memoryRecall() {
        guard let memory else { return }
        insertConstant(memory, label: nil)
    }

    // MARK: History & external input

    func load(expression: String, value: Double) {
        allClear()
        entryValue = value
        lastExpression = expression
        state = .result
    }

    // MARK: Helpers

    private func beginTyping() {
        if state == .result && tokens.isEmpty { lastExpression = nil }
        entryText = "0"
        entryLabel = nil
        state = .typing
    }

    private func settleEntry() {
        if state == .typing {
            entryValue = currentValue
            state = .result
        }
    }

    private func commitEntry() {
        tokens.append(.number(currentValue, currentLabel))
    }

    private func resetIfError() {
        if isError { allClear() }
    }

    private func setError(expression: String) {
        tokens = []
        entryValue = 0
        entryLabel = nil
        state = .result
        isError = true
        lastExpression = expression
        lastOperation = nil
    }

    static func render(_ tokens: [ExprToken]) -> String {
        var output = ""
        var previous: ExprToken?
        for token in tokens {
            let piece: String
            switch token {
            case .number(_, let label): piece = label
            case .op(let op): piece = op.symbol
            case .open: piece = "("
            case .close: piece = ")"
            }
            if let previous, previous != .open, token != .close {
                output += " "
            }
            output += piece
            previous = token
        }
        return output
    }

    /// Shunting-yard evaluation with operator precedence.
    static func evaluate(_ tokens: [ExprToken]) -> Double? {
        var output: [Double] = []
        var operators: [ExprToken] = []

        func reduce() -> Bool {
            guard case .op(let op)? = operators.popLast(), output.count >= 2 else { return false }
            let b = output.removeLast()
            let a = output.removeLast()
            output.append(op.apply(a, b))
            return true
        }

        for token in tokens {
            switch token {
            case .number(let value, _):
                output.append(value)
            case .op(let op):
                while case .op(let top)? = operators.last,
                      top.precedence > op.precedence || (top.precedence == op.precedence && !op.isRightAssociative) {
                    guard reduce() else { return nil }
                }
                operators.append(token)
            case .open:
                operators.append(token)
            case .close:
                while let top = operators.last, top != .open {
                    guard reduce() else { return nil }
                }
                if operators.last == .open { operators.removeLast() }
            }
        }
        while let top = operators.last {
            if top == .open {
                operators.removeLast()
                continue
            }
            guard reduce() else { return nil }
        }
        return output.count == 1 ? output[0] : nil
    }
}
