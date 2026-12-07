import Foundation

enum AngleMode: String, Codable {
    case degrees, radians
}

/// Small numeric helpers shared by the keypad engine and the Maths Notes parser.
enum MathFunctions {
    static func factorial(_ x: Double) -> Double {
        if x < 0 && x == x.rounded() { return .nan }
        if x == x.rounded() {
            guard x <= 170 else { return .infinity }
            var result = 1.0
            var i = 2.0
            while i <= x {
                result *= i
                i += 1
            }
            return result
        }
        return tgamma(x + 1)
    }

    static func nthRoot(_ x: Double, _ n: Double) -> Double {
        guard n != 0 else { return .nan }
        if x < 0 {
            // Odd integer roots of negative numbers are real.
            if n == n.rounded() && Int(n) % 2 != 0 {
                return -pow(-x, 1 / n)
            }
            return .nan
        }
        return pow(x, 1 / n)
    }

    private static func toRadians(_ x: Double, _ mode: AngleMode) -> Double {
        mode == .degrees ? x * .pi / 180 : x
    }

    private static func fromRadians(_ x: Double, _ mode: AngleMode) -> Double {
        mode == .degrees ? x * 180 / .pi : x
    }

    static func sin(_ x: Double, _ mode: AngleMode) -> Double {
        if mode == .degrees && x.truncatingRemainder(dividingBy: 180) == 0 { return 0 }
        return Foundation.sin(toRadians(x, mode))
    }

    static func cos(_ x: Double, _ mode: AngleMode) -> Double {
        if mode == .degrees && (x - 90).truncatingRemainder(dividingBy: 180) == 0 { return 0 }
        return Foundation.cos(toRadians(x, mode))
    }

    static func tan(_ x: Double, _ mode: AngleMode) -> Double {
        if mode == .degrees {
            let r = x.truncatingRemainder(dividingBy: 180)
            if r == 0 { return 0 }
            if abs(r) == 90 { return .nan }
        }
        return Foundation.tan(toRadians(x, mode))
    }

    static func asin(_ x: Double, _ mode: AngleMode) -> Double { fromRadians(Foundation.asin(x), mode) }
    static func acos(_ x: Double, _ mode: AngleMode) -> Double { fromRadians(Foundation.acos(x), mode) }
    static func atan(_ x: Double, _ mode: AngleMode) -> Double { fromRadians(Foundation.atan(x), mode) }
}
