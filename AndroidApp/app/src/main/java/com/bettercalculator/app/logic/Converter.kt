package com.bettercalculator.app.logic

import kotlin.math.abs
import kotlin.math.roundToLong

enum class UnitCategory(val title: String, val defaultFrom: String, val defaultTo: String) {
    CURRENCY("Currency", "EUR", "GBP"),
    LENGTH("Length", "km", "mi"),
    WEIGHT("Weight", "kg", "lb"),
    TEMPERATURE("Temp", "°C", "°F");

    val units: List<ConversionUnit>
        get() = when (this) {
            CURRENCY -> ConversionUnit.currencies
            LENGTH -> ConversionUnit.lengths
            WEIGHT -> ConversionUnit.weights
            TEMPERATURE -> ConversionUnit.temperatures
        }

    fun unit(id: String?): ConversionUnit = units.firstOrNull { it.id == id } ?: units.first()
}

data class ConversionUnit(
    /** Short code shown on the picker, e.g. "EUR", "km". */
    val id: String,
    val name: String,
    val flag: String = "",
    /** Multiplier to the category's base unit (metre, kilogram). Unused for currency/temperature. */
    val factor: Double = 1.0,
) {
    val menuTitle: String get() = if (flag.isEmpty()) "$id – $name" else "$flag  $id – $name"

    companion object {
        val currencies = listOf(
            ConversionUnit("EUR", "Euro", "🇪🇺"),
            ConversionUnit("GBP", "British Pound", "🇬🇧"),
            ConversionUnit("USD", "US Dollar", "🇺🇸"),
            ConversionUnit("JPY", "Japanese Yen", "🇯🇵"),
            ConversionUnit("CHF", "Swiss Franc", "🇨🇭"),
            ConversionUnit("CAD", "Canadian Dollar", "🇨🇦"),
            ConversionUnit("AUD", "Australian Dollar", "🇦🇺"),
            ConversionUnit("NZD", "New Zealand Dollar", "🇳🇿"),
            ConversionUnit("CNY", "Chinese Yuan", "🇨🇳"),
            ConversionUnit("HKD", "Hong Kong Dollar", "🇭🇰"),
            ConversionUnit("SGD", "Singapore Dollar", "🇸🇬"),
            ConversionUnit("INR", "Indian Rupee", "🇮🇳"),
            ConversionUnit("KRW", "South Korean Won", "🇰🇷"),
            ConversionUnit("AED", "UAE Dirham", "🇦🇪"),
            ConversionUnit("SEK", "Swedish Krona", "🇸🇪"),
            ConversionUnit("NOK", "Norwegian Krone", "🇳🇴"),
            ConversionUnit("DKK", "Danish Krone", "🇩🇰"),
            ConversionUnit("PLN", "Polish Złoty", "🇵🇱"),
            ConversionUnit("TRY", "Turkish Lira", "🇹🇷"),
            ConversionUnit("ZAR", "South African Rand", "🇿🇦"),
            ConversionUnit("BRL", "Brazilian Real", "🇧🇷"),
            ConversionUnit("MXN", "Mexican Peso", "🇲🇽"),
        )

        val lengths = listOf(
            ConversionUnit("mm", "Millimetres", factor = 0.001),
            ConversionUnit("cm", "Centimetres", factor = 0.01),
            ConversionUnit("m", "Metres", factor = 1.0),
            ConversionUnit("km", "Kilometres", factor = 1000.0),
            ConversionUnit("in", "Inches", factor = 0.0254),
            ConversionUnit("ft", "Feet", factor = 0.3048),
            ConversionUnit("yd", "Yards", factor = 0.9144),
            ConversionUnit("mi", "Miles", factor = 1609.344),
            ConversionUnit("nmi", "Nautical Miles", factor = 1852.0),
        )

        val weights = listOf(
            ConversionUnit("mg", "Milligrams", factor = 0.000001),
            ConversionUnit("g", "Grams", factor = 0.001),
            ConversionUnit("kg", "Kilograms", factor = 1.0),
            ConversionUnit("t", "Tonnes", factor = 1000.0),
            ConversionUnit("oz", "Ounces", factor = 0.028349523125),
            ConversionUnit("lb", "Pounds", factor = 0.45359237),
            ConversionUnit("st", "Stone", factor = 6.35029318),
        )

        val temperatures = listOf(
            ConversionUnit("°C", "Celsius"),
            ConversionUnit("°F", "Fahrenheit"),
            ConversionUnit("K", "Kelvin"),
        )
    }
}

object Converter {
    /** Units per 1 US dollar. Used offline until live rates are fetched. */
    val fallbackRates: Map<String, Double> = mapOf(
        "USD" to 1.0, "EUR" to 0.86, "GBP" to 0.75, "JPY" to 155.0, "CHF" to 0.80, "CAD" to 1.40,
        "AUD" to 1.53, "NZD" to 1.75, "CNY" to 7.10, "HKD" to 7.78, "SGD" to 1.30, "INR" to 89.0,
        "KRW" to 1460.0, "AED" to 3.6725, "SEK" to 9.45, "NOK" to 10.1, "DKK" to 6.45, "PLN" to 3.65,
        "TRY" to 42.5, "ZAR" to 17.2, "BRL" to 5.35, "MXN" to 18.3,
    )

    fun convert(
        value: Double,
        from: ConversionUnit,
        to: ConversionUnit,
        category: UnitCategory,
        rates: Map<String, Double>,
    ): Double = when (category) {
        UnitCategory.CURRENCY -> {
            val fromRate = rates[from.id]
            val toRate = rates[to.id]
            if (fromRate == null || toRate == null || fromRate <= 0) Double.NaN else value / fromRate * toRate
        }
        UnitCategory.TEMPERATURE -> {
            val celsius = when (from.id) {
                "°F" -> (value - 32) * 5 / 9
                "K" -> value - 273.15
                else -> value
            }
            when (to.id) {
                "°F" -> celsius * 9 / 5 + 32
                "K" -> celsius + 273.15
                else -> celsius
            }
        }
        UnitCategory.LENGTH, UnitCategory.WEIGHT -> value * from.factor / to.factor
    }

    fun format(value: Double, category: UnitCategory): String {
        if (!value.isFinite()) return "—"
        if (category == UnitCategory.CURRENCY && abs(value) >= 0.01 && abs(value) < 1e14) {
            return CalcFormat.format((value * 100).roundToLong() / 100.0)
        }
        return CalcFormat.format(value, maxSignificantDigits = 10)
    }
}
