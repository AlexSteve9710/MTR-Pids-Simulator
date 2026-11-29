package hk.mtr.pids.data

import android.content.Context
import org.json.JSONObject

/** Persists [PidsConfig] as JSON in SharedPreferences (the settings.json equivalent). */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("mtr.pids", Context.MODE_PRIVATE)

    fun load(): PidsConfig {
        val raw = prefs.getString(KEY, null) ?: return PidsConfig()
        return runCatching {
            val json = JSONObject(raw)
            // v0.3.7 stored one uniform customScale; reuse it for both axes.
            val legacyScale = json.optDouble("customScale", DEFAULT_CUSTOM_WIDTH.toDouble()).toFloat()
            PidsConfig(
                lineCode = json.optString("lineCode", "TWL"),
                stationCode = json.optString("stationCode", "TSW"),
                direction = json.optString("direction", "UP").let { if (it == "DOWN") "DOWN" else "UP" },
                language = json.optString("language", "TC").let { if (it in setOf("TC", "SC", "EN")) it else "TC" },
                simulation = json.optBoolean("simulation", true),
                rotateLanguage = json.optBoolean("rotateLanguage", true),
                showAds = json.optBoolean("showAds", true),
                showModeLabel = json.optBoolean("showModeLabel", true),
                showPaxLoad = json.optBoolean("showPaxLoad", true),
                weatherIcon = json.optString("weatherIcon", "50"),
                useLiveWeather = json.optBoolean("useLiveWeather", true),
                specialPromo = json.optString("specialPromo", "NONE"),
                adaptiveDisplay = json.optBoolean("adaptiveDisplay", true),
                customWidth = json.optDouble("customWidth", legacyScale.toDouble())
                    .toFloat().coerceIn(MIN_CUSTOM_FRACTION, MAX_CUSTOM_FRACTION),
                customHeight = json.optDouble("customHeight", legacyScale.toDouble())
                    .toFloat().coerceIn(MIN_CUSTOM_FRACTION, MAX_CUSTOM_FRACTION),
                customCornerRadius = json.optDouble("customCornerRadius", DEFAULT_CUSTOM_CORNER.toDouble())
                    .toFloat().coerceIn(MIN_CUSTOM_CORNER, MAX_CUSTOM_CORNER),
            )
        }.getOrDefault(PidsConfig())
    }

    fun save(config: PidsConfig) {
        val json = JSONObject().apply {
            put("lineCode", config.lineCode)
            put("stationCode", config.stationCode)
            put("direction", config.direction)
            put("language", config.language)
            put("simulation", config.simulation)
            put("rotateLanguage", config.rotateLanguage)
            put("showAds", config.showAds)
            put("showModeLabel", config.showModeLabel)
            put("showPaxLoad", config.showPaxLoad)
            put("weatherIcon", config.weatherIcon)
            put("useLiveWeather", config.useLiveWeather)
            put("specialPromo", config.specialPromo)
            put("adaptiveDisplay", config.adaptiveDisplay)
            put("customWidth", config.customWidth.toDouble())
            put("customHeight", config.customHeight.toDouble())
            put("customCornerRadius", config.customCornerRadius.toDouble())
        }
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    private companion object {
        const val KEY = "config"
    }
}
