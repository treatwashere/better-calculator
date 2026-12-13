package com.bettercalculator.app.data

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bettercalculator.app.logic.AngleMode
import com.bettercalculator.app.logic.BinaryOperator
import com.bettercalculator.app.logic.CalculatorEngine
import com.bettercalculator.app.logic.ConversionUnit
import com.bettercalculator.app.logic.Converter
import com.bettercalculator.app.logic.UnitCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class CalculatorMode(val title: String) {
    BASIC("Basic"), SCIENTIFIC("Scientific"), NOTES("Maths Notes"), CONVERT("Convert")
}

enum class Appearance(val title: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark")
}

/** Snapshot of the engine for the UI to draw. */
data class CalcUiState(
    val display: String = "0",
    val preview: String = "",
    val activeOperator: BinaryOperator? = null,
    val showsAllClear: Boolean = true,
    val angleMode: AngleMode = AngleMode.DEGREES,
    val isSecond: Boolean = false,
    val hasMemory: Boolean = false,
    val openParens: Int = 0,
    val isError: Boolean = false,
    val currentValue: Double = 0.0,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val history = HistoryStore(app)
    val notes = NotesStore(app)

    private val engine = CalculatorEngine().also {
        it.onEvaluate = { expression, result, value -> history.add(expression, result, value) }
    }

    var calc by mutableStateOf(snapshot())
        private set

    /** Runs a keypad action on the engine and publishes the new state. */
    fun act(action: CalculatorEngine.() -> Unit) {
        engine.action()
        calc = snapshot()
    }

    private fun snapshot() = CalcUiState(
        display = engine.displayText,
        preview = engine.expressionPreview,
        activeOperator = engine.activeOperator,
        showsAllClear = engine.showsAllClear,
        angleMode = engine.angleMode,
        isSecond = engine.isSecond,
        hasMemory = engine.hasMemory,
        openParens = engine.openParenthesisCount,
        isError = engine.isError,
        currentValue = engine.currentValue,
    )

    // Settings

    var mode by mutableStateOf(enumPref("mode", CalculatorMode.BASIC))
        private set
    var appearance by mutableStateOf(enumPref("appearance", Appearance.SYSTEM))
        private set
    var hapticsEnabled by mutableStateOf(prefs.getBoolean("haptics", true))
        private set

    fun updateMode(value: CalculatorMode) {
        mode = value
        prefs.edit().putString("mode", value.name).apply()
    }

    fun updateAppearance(value: Appearance) {
        appearance = value
        prefs.edit().putString("appearance", value.name).apply()
    }

    fun updateHaptics(value: Boolean) {
        hapticsEnabled = value
        prefs.edit().putBoolean("haptics", value).apply()
    }

    private inline fun <reified T : Enum<T>> enumPref(key: String, default: T): T =
        prefs.getString(key, null)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default

    // Converter

    var category by mutableStateOf(enumPref("converter.category", UnitCategory.CURRENCY))
        private set
    private var fromIds by mutableStateOf(readMap("converter.from"))
    private var toIds by mutableStateOf(readMap("converter.to"))
    var rates by mutableStateOf(Converter.fallbackRates + readRates())
        private set
    var ratesUpdated by mutableStateOf(prefs.getLong("converter.ratesDate", 0L).takeIf { it > 0 })
        private set
    var isLoadingRates by mutableStateOf(false)
        private set

    val fromUnit: ConversionUnit get() = category.unit(fromIds[category.name] ?: category.defaultFrom)
    val toUnit: ConversionUnit get() = category.unit(toIds[category.name] ?: category.defaultTo)

    fun convert(value: Double): Double = Converter.convert(value, fromUnit, toUnit, category, rates)

    fun updateCategory(value: UnitCategory) {
        category = value
        prefs.edit().putString("converter.category", value.name).apply()
    }

    fun selectFrom(unit: ConversionUnit) {
        if (unit.id == toUnit.id) toIds = toIds + (category.name to fromUnit.id)
        fromIds = fromIds + (category.name to unit.id)
        persistSelection()
    }

    fun selectTo(unit: ConversionUnit) {
        if (unit.id == fromUnit.id) fromIds = fromIds + (category.name to toUnit.id)
        toIds = toIds + (category.name to unit.id)
        persistSelection()
    }

    fun swapUnits() {
        val from = fromUnit.id
        fromIds = fromIds + (category.name to toUnit.id)
        toIds = toIds + (category.name to from)
        persistSelection()
    }

    private fun persistSelection() {
        prefs.edit()
            .putString("converter.from", JSONObject(fromIds).toString())
            .putString("converter.to", JSONObject(toIds).toString())
            .apply()
    }

    private fun readMap(key: String): Map<String, String> {
        val json = prefs.getString(key, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(json)
            o.keys().asSequence().associateWith { o.getString(it) }
        }.getOrDefault(emptyMap())
    }

    private fun readRates(): Map<String, Double> {
        val json = prefs.getString("converter.rates", null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(json)
            o.keys().asSequence().associateWith { o.getDouble(it) }
        }.getOrDefault(emptyMap())
    }

    /** Fetches live rates (per US dollar) and caches them; keeps cached/bundled rates offline. */
    fun refreshRates(force: Boolean = false) {
        val last = ratesUpdated
        if (!force && last != null && System.currentTimeMillis() - last < 6 * 3600_000L) return
        if (isLoadingRates) return
        isLoadingRates = true
        viewModelScope.launch {
            val fresh = withContext(Dispatchers.IO) {
                runCatching {
                    val connection = URL("https://open.er-api.com/v6/latest/USD").openConnection() as HttpURLConnection
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 10_000
                    try {
                        val body = connection.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        if (json.optString("result") != "success") return@runCatching null
                        val ratesJson = json.getJSONObject("rates")
                        val known = ConversionUnit.currencies.map { it.id }.toSet()
                        val parsed = known.filter { ratesJson.has(it) }.associateWith { ratesJson.getDouble(it) }
                        val updated = json.optLong("time_last_update_unix", 0L).takeIf { it > 0 }?.times(1000)
                            ?: System.currentTimeMillis()
                        parsed to updated
                    } finally {
                        connection.disconnect()
                    }
                }.getOrNull()
            }
            if (fresh != null) {
                rates = rates + fresh.first
                ratesUpdated = fresh.second
                prefs.edit()
                    .putString("converter.rates", JSONObject(rates).toString())
                    .putLong("converter.ratesDate", fresh.second)
                    .apply()
            }
            isLoadingRates = false
        }
    }
}
