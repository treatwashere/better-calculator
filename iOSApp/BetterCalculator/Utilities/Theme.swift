import SwiftUI
import UIKit

enum AppearancePreference: String, CaseIterable, Identifiable {
    case system, light, dark

    var id: String { rawValue }

    var title: String {
        switch self {
        case .system: return "System"
        case .light: return "Light"
        case .dark: return "Dark"
        }
    }

    var systemImage: String {
        switch self {
        case .system: return "circle.lefthalf.filled"
        case .light: return "sun.max"
        case .dark: return "moon"
        }
    }

    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

enum CalculatorMode: String, CaseIterable, Identifiable {
    case basic, scientific, notes, convert

    var id: String { rawValue }

    var title: String {
        switch self {
        case .basic: return "Basic"
        case .scientific: return "Scientific"
        case .notes: return "Maths Notes"
        case .convert: return "Convert"
        }
    }

    var systemImage: String {
        switch self {
        case .basic: return "plus.forwardslash.minus"
        case .scientific: return "function"
        case .notes: return "square.and.pencil"
        case .convert: return "arrow.left.arrow.right"
        }
    }
}

extension Color {
    init(hex: UInt32) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: 1
        )
    }

    static let calcOrange = Color(hex: 0xFF9F0A)
}

extension UIColor {
    static let calcOrange = UIColor(red: 1, green: 159 / 255, blue: 10 / 255, alpha: 1)
}

/// Colours for the current appearance. Dark: pure black with charcoal/grey/orange keys.
/// Light: soft grey background with white number keys and light grey function keys.
struct CalcPalette {
    let background: Color
    let number: Color
    let function: Color
    let operation: Color
    let scientific: Color
    let numberText: Color
    let functionText: Color
    let operationText: Color
    let secondaryText: Color
    let card: Color
    let divider: Color
    let keyShadow: Color

    init(_ scheme: ColorScheme) {
        if scheme == .dark {
            background = Color(hex: 0x000000)
            number = Color(hex: 0x2B2B2E)
            function = Color(hex: 0x5C5C5F)
            operation = .calcOrange
            scientific = Color(hex: 0x1D1D1F)
            numberText = .white
            functionText = .white
            operationText = .white
            secondaryText = Color(hex: 0x8E8E93)
            card = Color(hex: 0x1C1C1E)
            divider = Color.white.opacity(0.15)
            keyShadow = .clear
        } else {
            background = Color(hex: 0xF2F2F7)
            number = Color(hex: 0xFFFFFF)
            function = Color(hex: 0xD1D1D6)
            operation = .calcOrange
            scientific = Color(hex: 0xE5E5EA)
            numberText = .black
            functionText = .black
            operationText = .white
            secondaryText = Color(hex: 0x8A8A8E)
            card = .white
            divider = Color.black.opacity(0.12)
            keyShadow = Color.black.opacity(0.10)
        }
    }
}
