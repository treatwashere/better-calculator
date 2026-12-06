import SwiftUI

// MARK: - Layout metrics

struct KeypadMetrics {
    var horizontalPadding: CGFloat
    var spacing: CGFloat
    var keyWidth: CGFloat
    var keyHeight: CGFloat
    var scientificWidth: CGFloat = 0
    var scientificHeight: CGFloat = 0
    var displayFont: CGFloat

    var keyFont: CGFloat { min(keyWidth, keyHeight) * 0.44 }
    var scientificFont: CGFloat { min(17, scientificHeight * 0.42) }

    /// Fits the keypad to the space available on any iPhone (SE → Pro Max).
    static func make(for size: CGSize, scientific: Bool, reservedTop: CGFloat? = nil) -> KeypadMetrics {
        let horizontalPadding: CGFloat = scientific ? 14 : 18
        let width = max(size.width - horizontalPadding * 2, 220)

        if scientific {
            let spacing: CGFloat = 8
            let keyWidth = (width - 3 * spacing) / 4
            let sciWidth = (width - 5 * spacing) / 6
            let reserve = reservedTop ?? 118
            let unit = max((size.height - reserve - 9 * spacing - 12) / (5 + 5 * 1.25), 22)
            let sciHeight = min(unit, 44)
            let keyHeight = min(unit * 1.25, keyWidth)
            return KeypadMetrics(horizontalPadding: horizontalPadding, spacing: spacing,
                                 keyWidth: keyWidth, keyHeight: keyHeight,
                                 scientificWidth: sciWidth, scientificHeight: sciHeight,
                                 displayFont: 62)
        }

        let spacing: CGFloat = width < 330 ? 10 : 14
        let keyWidth = (width - 3 * spacing) / 4
        let reserve = reservedTop ?? 170
        let keyHeight = max(min(keyWidth, (size.height - reserve - 4 * spacing - 12) / 5), 40)
        return KeypadMetrics(horizontalPadding: horizontalPadding, spacing: spacing,
                             keyWidth: keyWidth, keyHeight: keyHeight,
                             displayFont: min(92, keyWidth * 1.15))
    }
}

// MARK: - Button

enum KeyKind {
    case number, function, operation, scientific
}

enum KeyFace {
    case text(String)
    case symbol(String)
}

struct CalcButtonStyle: ButtonStyle {
    let background: Color
    let foreground: Color
    let shadow: Color
    let isDark: Bool

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(foreground)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background {
                Capsule(style: .continuous)
                    .fill(background)
                    .brightness(configuration.isPressed ? (isDark ? 0.18 : -0.1) : 0)
                    .shadow(color: shadow, radius: 2, x: 0, y: 1)
            }
            .contentShape(Capsule(style: .continuous))
            .scaleEffect(configuration.isPressed ? 0.93 : 1)
            .animation(.spring(response: 0.22, dampingFraction: 0.65), value: configuration.isPressed)
    }
}

/// A circular (or capsule, when wider than tall) calculator key with press scaling + haptics.
struct CalcButton: View {
    let face: KeyFace
    let kind: KeyKind
    var isActive = false
    let width: CGFloat
    let height: CGFloat
    let fontSize: CGFloat
    var accessibilityName: String?
    let action: () -> Void

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let palette = CalcPalette(colorScheme)
        Button {
            switch kind {
            case .operation: Haptics.impact(.medium, intensity: 0.8)
            case .function: Haptics.impact(.rigid, intensity: 0.6)
            case .number, .scientific: Haptics.impact(.light)
            }
            action()
        } label: {
            label
        }
        .buttonStyle(CalcButtonStyle(
            background: background(palette),
            foreground: foreground(palette),
            shadow: kind == .number || kind == .scientific ? palette.keyShadow : .clear,
            isDark: colorScheme == .dark
        ))
        .frame(width: width, height: height)
        .accessibilityLabel(accessibilityName ?? defaultAccessibilityName)
        .accessibilityAddTraits(isActive ? .isSelected : [])
    }

    @ViewBuilder
    private var label: some View {
        switch face {
        case .text(let text):
            Text(text)
                .font(.system(size: fontSize, weight: kind == .scientific ? .medium : .regular))
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .padding(.horizontal, 4)
        case .symbol(let name):
            Image(systemName: name)
                .font(.system(size: fontSize * 0.78, weight: .medium))
        }
    }

    private var defaultAccessibilityName: String {
        switch face {
        case .text(let text): return text
        case .symbol(let name): return name.replacingOccurrences(of: ".", with: " ")
        }
    }

    private func background(_ palette: CalcPalette) -> Color {
        switch kind {
        case .number: return palette.number
        case .function: return palette.function
        case .operation: return isActive ? (colorScheme == .dark ? .white : Color(hex: 0xFFF4E5)) : palette.operation
        case .scientific: return isActive ? palette.function : palette.scientific
        }
    }

    private func foreground(_ palette: CalcPalette) -> Color {
        switch kind {
        case .number: return palette.numberText
        case .function: return palette.functionText
        case .operation: return isActive ? palette.operation : palette.operationText
        case .scientific: return isActive ? .calcOrange : palette.functionText
        }
    }
}

// MARK: - Standard keypad (4 × 5)

enum StandardKey: Hashable {
    case digit(Int), decimal, op(BinaryOperator), equals, clear, backspace, percent, negate
}

struct StandardPad: View {
    let metrics: KeypadMetrics
    @Environment(CalculatorEngine.self) private var engine

    private let rows: [[StandardKey]] = [
        [.backspace, .clear, .percent, .op(.divide)],
        [.digit(7), .digit(8), .digit(9), .op(.multiply)],
        [.digit(4), .digit(5), .digit(6), .op(.subtract)],
        [.digit(1), .digit(2), .digit(3), .op(.add)],
        [.negate, .digit(0), .decimal, .equals],
    ]

    var body: some View {
        VStack(spacing: metrics.spacing) {
            ForEach(rows.indices, id: \.self) { rowIndex in
                HStack(spacing: metrics.spacing) {
                    ForEach(rows[rowIndex], id: \.self) { key in
                        CalcButton(face: face(for: key), kind: kind(for: key),
                                   isActive: isActive(key),
                                   width: metrics.keyWidth, height: metrics.keyHeight,
                                   fontSize: fontSize(for: key),
                                   accessibilityName: accessibilityName(for: key)) {
                            perform(key)
                        }
                    }
                }
            }
        }
    }

    private func face(for key: StandardKey) -> KeyFace {
        switch key {
        case .digit(let d): return .text("\(d)")
        case .decimal: return .text(".")
        case .op(.divide): return .symbol("divide")
        case .op(.multiply): return .symbol("multiply")
        case .op(.subtract): return .symbol("minus")
        case .op: return .symbol("plus")
        case .equals: return .symbol("equal")
        case .clear: return .text(engine.showsAllClear ? "AC" : "C")
        case .backspace: return .symbol("delete.left")
        case .percent: return .symbol("percent")
        case .negate: return .symbol("plus.forwardslash.minus")
        }
    }

    private func kind(for key: StandardKey) -> KeyKind {
        switch key {
        case .digit, .decimal, .negate: return .number
        case .op, .equals: return .operation
        case .clear, .backspace, .percent: return .function
        }
    }

    private func fontSize(for key: StandardKey) -> CGFloat {
        switch key {
        case .clear: return metrics.keyFont * 0.82
        default: return metrics.keyFont
        }
    }

    private func isActive(_ key: StandardKey) -> Bool {
        if case .op(let op) = key { return engine.activeOperator == op }
        return false
    }

    private func accessibilityName(for key: StandardKey) -> String {
        switch key {
        case .digit(let d): return "\(d)"
        case .decimal: return "Decimal point"
        case .op(let op):
            switch op {
            case .add: return "Add"
            case .subtract: return "Subtract"
            case .multiply: return "Multiply"
            default: return "Divide"
            }
        case .equals: return "Equals"
        case .clear: return engine.showsAllClear ? "All clear" : "Clear"
        case .backspace: return "Delete"
        case .percent: return "Percent"
        case .negate: return "Plus minus"
        }
    }

    private func perform(_ key: StandardKey) {
        switch key {
        case .digit(let d): engine.inputDigit(d)
        case .decimal: engine.inputDecimal()
        case .op(let op): engine.inputOperator(op)
        case .equals:
            engine.evaluate()
            if engine.isError { Haptics.notify(.error) }
        case .clear: engine.clear()
        case .backspace: engine.backspace()
        case .percent: engine.percent()
        case .negate: engine.negate()
        }
    }
}

// MARK: - Scientific keypad (6 × 5 capsules)

enum ScientificKey: Hashable {
    case openParen, closeParen, mc, mPlus, mMinus, mr
    case second, square, cube, power, exp, tenPower
    case reciprocal, squareRoot, cubeRoot, yRoot, ln, log10
    case factorial, sin, cos, tan, e, ee
    case radDeg, sinh, cosh, tanh, pi, rand
}

struct ScientificPad: View {
    let metrics: KeypadMetrics
    @Environment(CalculatorEngine.self) private var engine

    private let rows: [[ScientificKey]] = [
        [.openParen, .closeParen, .mc, .mPlus, .mMinus, .mr],
        [.second, .square, .cube, .power, .exp, .tenPower],
        [.reciprocal, .squareRoot, .cubeRoot, .yRoot, .ln, .log10],
        [.factorial, .sin, .cos, .tan, .e, .ee],
        [.radDeg, .sinh, .cosh, .tanh, .pi, .rand],
    ]

    var body: some View {
        VStack(spacing: metrics.spacing) {
            ForEach(rows.indices, id: \.self) { rowIndex in
                HStack(spacing: metrics.spacing) {
                    ForEach(rows[rowIndex], id: \.self) { key in
                        CalcButton(face: .text(label(for: key)), kind: .scientific,
                                   isActive: isActive(key),
                                   width: metrics.scientificWidth, height: metrics.scientificHeight,
                                   fontSize: metrics.scientificFont) {
                            perform(key)
                        }
                    }
                }
            }
        }
    }

    private func label(for key: ScientificKey) -> String {
        let second = engine.isSecond
        switch key {
        case .openParen: return "("
        case .closeParen: return ")"
        case .mc: return "mc"
        case .mPlus: return "m+"
        case .mMinus: return "m-"
        case .mr: return "mr"
        case .second: return "2nd"
        case .square: return "x²"
        case .cube: return "x³"
        case .power: return "xʸ"
        case .exp: return second ? "yˣ" : "eˣ"
        case .tenPower: return second ? "2ˣ" : "10ˣ"
        case .reciprocal: return "1/x"
        case .squareRoot: return "²√x"
        case .cubeRoot: return "³√x"
        case .yRoot: return "ʸ√x"
        case .ln: return second ? "logᵧ" : "ln"
        case .log10: return second ? "log₂" : "log₁₀"
        case .factorial: return "x!"
        case .sin: return second ? "sin⁻¹" : "sin"
        case .cos: return second ? "cos⁻¹" : "cos"
        case .tan: return second ? "tan⁻¹" : "tan"
        case .e: return "e"
        case .ee: return "EE"
        case .radDeg: return engine.angleMode == .degrees ? "Rad" : "Deg"
        case .sinh: return second ? "sinh⁻¹" : "sinh"
        case .cosh: return second ? "cosh⁻¹" : "cosh"
        case .tanh: return second ? "tanh⁻¹" : "tanh"
        case .pi: return "π"
        case .rand: return "Rand"
        }
    }

    private func isActive(_ key: ScientificKey) -> Bool {
        let active = engine.activeOperator
        switch key {
        case .second: return engine.isSecond
        case .mr: return engine.hasMemory
        case .openParen: return engine.openParenthesisCount > 0
        case .power: return active == .power
        case .yRoot: return active == .root
        case .ee: return active == .ee
        case .exp: return engine.isSecond && active == .powerReversed
        case .ln: return engine.isSecond && active == .logBase
        default: return false
        }
    }

    private func perform(_ key: ScientificKey) {
        let second = engine.isSecond
        switch key {
        case .openParen: engine.openParenthesis()
        case .closeParen: engine.closeParenthesis()
        case .mc: engine.memoryClear()
        case .mPlus: engine.memoryAdd()
        case .mMinus: engine.memorySubtract()
        case .mr: engine.memoryRecall()
        case .second: engine.isSecond.toggle()
        case .square: engine.apply(.square)
        case .cube: engine.apply(.cube)
        case .power: engine.inputOperator(.power)
        case .exp: second ? engine.inputOperator(.powerReversed) : engine.apply(.exp)
        case .tenPower: engine.apply(second ? .twoPower : .tenPower)
        case .reciprocal: engine.apply(.reciprocal)
        case .squareRoot: engine.apply(.squareRoot)
        case .cubeRoot: engine.apply(.cubeRoot)
        case .yRoot: engine.inputOperator(.root)
        case .ln: second ? engine.inputOperator(.logBase) : engine.apply(.ln)
        case .log10: engine.apply(second ? .log2 : .log10)
        case .factorial: engine.apply(.factorial)
        case .sin: engine.apply(second ? .asin : .sin)
        case .cos: engine.apply(second ? .acos : .cos)
        case .tan: engine.apply(second ? .atan : .tan)
        case .e: engine.insertConstant(exp(1.0), label: "e")
        case .ee: engine.inputOperator(.ee)
        case .radDeg: engine.angleMode = engine.angleMode == .degrees ? .radians : .degrees
        case .sinh: engine.apply(second ? .asinh : .sinh)
        case .cosh: engine.apply(second ? .acosh : .cosh)
        case .tanh: engine.apply(second ? .atanh : .tanh)
        case .pi: engine.insertConstant(.pi, label: "π")
        case .rand: engine.insertRandom()
        }
        if engine.isError { Haptics.notify(.error) }
    }
}
