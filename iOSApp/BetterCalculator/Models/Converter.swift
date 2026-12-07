import Foundation
import Observation

enum UnitCategory: String, CaseIterable, Identifiable, Codable {
    case currency, length, weight, temperature

    var id: String { rawValue }

    var title: String {
        switch self {
        case .currency: return "Currency"
        case .length: return "Length"
        case .weight: return "Weight"
        case .temperature: return "Temp"
        }
    }

    var units: [ConversionUnit] {
        switch self {
        case .currency: return ConversionUnit.currencies
        case .length: return ConversionUnit.lengths
        case .weight: return ConversionUnit.weights
        case .temperature: return ConversionUnit.temperatures
        }
    }

    var defaultPair: (from: String, to: String) {
        switch self {
        case .currency: return ("EUR", "GBP")
        case .length: return ("km", "mi")
        case .weight: return ("kg", "lb")
        case .temperature: return ("°C", "°F")
        }
    }
}

struct ConversionUnit: Identifiable, Hashable {
    let id: String        // short code shown on the picker, e.g. "EUR", "km"
    let name: String
    var flag: String = ""
    /// Multiplier to the category's base unit (metre, kilogram). Unused for currency/temperature.
    var factor: Double = 1

    var menuTitle: String {
        flag.isEmpty ? "\(id) – \(name)" : "\(flag) \(id) – \(name)"
    }

    static let currencies: [ConversionUnit] = [
        .init(id: "EUR", name: "Euro", flag: "🇪🇺"),
        .init(id: "GBP", name: "British Pound", flag: "🇬🇧"),
        .init(id: "USD", name: "US Dollar", flag: "🇺🇸"),
        .init(id: "JPY", name: "Japanese Yen", flag: "🇯🇵"),
        .init(id: "CHF", name: "Swiss Franc", flag: "🇨🇭"),
        .init(id: "CAD", name: "Canadian Dollar", flag: "🇨🇦"),
        .init(id: "AUD", name: "Australian Dollar", flag: "🇦🇺"),
        .init(id: "NZD", name: "New Zealand Dollar", flag: "🇳🇿"),
        .init(id: "CNY", name: "Chinese Yuan", flag: "🇨🇳"),
        .init(id: "HKD", name: "Hong Kong Dollar", flag: "🇭🇰"),
        .init(id: "SGD", name: "Singapore Dollar", flag: "🇸🇬"),
        .init(id: "INR", name: "Indian Rupee", flag: "🇮🇳"),
        .init(id: "KRW", name: "South Korean Won", flag: "🇰🇷"),
        .init(id: "AED", name: "UAE Dirham", flag: "🇦🇪"),
        .init(id: "SEK", name: "Swedish Krona", flag: "🇸🇪"),
        .init(id: "NOK", name: "Norwegian Krone", flag: "🇳🇴"),
        .init(id: "DKK", name: "Danish Krone", flag: "🇩🇰"),
        .init(id: "PLN", name: "Polish Złoty", flag: "🇵🇱"),
        .init(id: "TRY", name: "Turkish Lira", flag: "🇹🇷"),
        .init(id: "ZAR", name: "South African Rand", flag: "🇿🇦"),
        .init(id: "BRL", name: "Brazilian Real", flag: "🇧🇷"),
        .init(id: "MXN", name: "Mexican Peso", flag: "🇲🇽"),
    ]

    static let lengths: [ConversionUnit] = [
        .init(id: "mm", name: "Millimetres", factor: 0.001),
        .init(id: "cm", name: "Centimetres", factor: 0.01),
        .init(id: "m", name: "Metres", factor: 1),
        .init(id: "km", name: "Kilometres", factor: 1000),
        .init(id: "in", name: "Inches", factor: 0.0254),
        .init(id: "ft", name: "Feet", factor: 0.3048),
        .init(id: "yd", name: "Yards", factor: 0.9144),
        .init(id: "mi", name: "Miles", factor: 1609.344),
        .init(id: "nmi", name: "Nautical Miles", factor: 1852),
    ]

    static let weights: [ConversionUnit] = [
        .init(id: "mg", name: "Milligrams", factor: 0.000001),
        .init(id: "g", name: "Grams", factor: 0.001),
        .init(id: "kg", name: "Kilograms", factor: 1),
        .init(id: "t", name: "Tonnes", factor: 1000),
        .init(id: "oz", name: "Ounces", factor: 0.028349523125),
        .init(id: "lb", name: "Pounds", factor: 0.45359237),
        .init(id: "st", name: "Stone", factor: 6.35029318),
    ]

    static let temperatures: [ConversionUnit] = [
        .init(id: "°C", name: "Celsius"),
        .init(id: "°F", name: "Fahrenheit"),
        .init(id: "K", name: "Kelvin"),
    ]
}

/// Converter state: selected category and units, plus currency rates (bundled fallback rates,
/// refreshed from a free public endpoint and cached locally).
@Observable
final class ConverterModel {
    /// Units per 1 US dollar. Used offline until live rates are fetched.
    static let fallbackRates: [String: Double] = [
        "USD": 1, "EUR": 0.86, "GBP": 0.75, "JPY": 155, "CHF": 0.80, "CAD": 1.40,
        "AUD": 1.53, "NZD": 1.75, "CNY": 7.10, "HKD": 7.78, "SGD": 1.30, "INR": 89,
        "KRW": 1460, "AED": 3.6725, "SEK": 9.45, "NOK": 10.1, "DKK": 6.45, "PLN": 3.65,
        "TRY": 42.5, "ZAR": 17.2, "BRL": 5.35, "MXN": 18.3,
    ]

    private enum Keys {
        static let category = "converter.category"
        static let from = "converter.from"
        static let to = "converter.to"
        static let rates = "converter.rates"
        static let ratesDate = "converter.ratesDate"
    }

    private(set) var category: UnitCategory
    private(set) var fromIDs: [String: String]
    private(set) var toIDs: [String: String]
    private(set) var rates: [String: Double]
    private(set) var ratesDate: Date?
    private(set) var isLoadingRates = false

    @ObservationIgnored private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        category = UnitCategory(rawValue: defaults.string(forKey: Keys.category) ?? "") ?? .currency
        fromIDs = defaults.dictionary(forKey: Keys.from) as? [String: String] ?? [:]
        toIDs = defaults.dictionary(forKey: Keys.to) as? [String: String] ?? [:]
        let cached = defaults.dictionary(forKey: Keys.rates) as? [String: Double] ?? [:]
        rates = Self.fallbackRates.merging(cached) { $1 }
        ratesDate = defaults.object(forKey: Keys.ratesDate) as? Date
    }

    var units: [ConversionUnit] { category.units }

    var fromUnit: ConversionUnit {
        unit(id: fromIDs[category.rawValue] ?? category.defaultPair.from)
    }

    var toUnit: ConversionUnit {
        unit(id: toIDs[category.rawValue] ?? category.defaultPair.to)
    }

    private func unit(id: String) -> ConversionUnit {
        units.first { $0.id == id } ?? units[0]
    }

    func setCategory(_ newValue: UnitCategory) {
        category = newValue
        defaults.set(newValue.rawValue, forKey: Keys.category)
    }

    func setFrom(_ unit: ConversionUnit) {
        if unit.id == toUnit.id {
            toIDs[category.rawValue] = fromUnit.id
        }
        fromIDs[category.rawValue] = unit.id
        persistSelection()
    }

    func setTo(_ unit: ConversionUnit) {
        if unit.id == fromUnit.id {
            fromIDs[category.rawValue] = toUnit.id
        }
        toIDs[category.rawValue] = unit.id
        persistSelection()
    }

    func swapUnits() {
        let from = fromUnit.id
        fromIDs[category.rawValue] = toUnit.id
        toIDs[category.rawValue] = from
        persistSelection()
    }

    private func persistSelection() {
        defaults.set(fromIDs, forKey: Keys.from)
        defaults.set(toIDs, forKey: Keys.to)
    }

    func convert(_ value: Double) -> Double {
        Self.convert(value, from: fromUnit, to: toUnit, category: category, rates: rates)
    }

    static func convert(_ value: Double, from: ConversionUnit, to: ConversionUnit,
                        category: UnitCategory, rates: [String: Double]) -> Double {
        switch category {
        case .currency:
            guard let fromRate = rates[from.id], let toRate = rates[to.id], fromRate > 0 else { return .nan }
            return value / fromRate * toRate
        case .temperature:
            let celsius: Double
            switch from.id {
            case "°F": celsius = (value - 32) * 5 / 9
            case "K": celsius = value - 273.15
            default: celsius = value
            }
            switch to.id {
            case "°F": return celsius * 9 / 5 + 32
            case "K": return celsius + 273.15
            default: return celsius
            }
        case .length, .weight:
            return value * from.factor / to.factor
        }
    }

    func formatted(_ value: Double) -> String {
        guard value.isFinite else { return "—" }
        if category == .currency && abs(value) >= 0.01 {
            return CalcFormat.string(from: (value * 100).rounded() / 100)
        }
        return CalcFormat.string(from: value, maxSignificantDigits: 10)
    }

    // MARK: Live rates

    private struct RatesResponse: Decodable {
        let result: String
        let rates: [String: Double]
        let time_last_update_unix: TimeInterval?
    }

    @MainActor
    func refreshRates(force: Bool = false) async {
        if !force, let ratesDate, Date().timeIntervalSince(ratesDate) < 6 * 3600 { return }
        guard !isLoadingRates, let url = URL(string: "https://open.er-api.com/v6/latest/USD") else { return }
        isLoadingRates = true
        defer { isLoadingRates = false }
        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            let response = try JSONDecoder().decode(RatesResponse.self, from: data)
            guard response.result == "success" else { return }
            let known = Set(ConversionUnit.currencies.map(\.id))
            let fresh = response.rates.filter { known.contains($0.key) }
            rates = rates.merging(fresh) { $1 }
            ratesDate = response.time_last_update_unix.map { Date(timeIntervalSince1970: $0) } ?? Date()
            defaults.set(rates, forKey: Keys.rates)
            defaults.set(ratesDate, forKey: Keys.ratesDate)
        } catch {
            // Offline: keep cached or bundled rates.
        }
    }
}
