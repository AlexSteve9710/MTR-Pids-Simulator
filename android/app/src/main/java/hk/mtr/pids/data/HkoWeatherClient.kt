package hk.mtr.pids.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * One reading from the Hong Kong Observatory's real-time report.
 * [iconCodes] are HKO icon codes that match the file names in assets/Weather_icon.
 */
data class WeatherReading(
    val temperatureCelsius: Int,
    val iconCodes: List<Int>,
    val warnings: List<String>,
)

/**
 * HKO open data (rhrread) — no API key. The same endpoint and station preference as
 * the desktop build: the Observatory's own reading first, then the first station.
 */
class HkoWeatherClient {

    suspend fun current(language: String): WeatherReading? = withContext(Dispatchers.IO) {
        val lang = when (language) {
            "EN" -> "en"
            "SC" -> "sc"
            else -> "tc"
        }

        val connection = (URL("$ENDPOINT&lang=$lang").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }

        val body = try {
            val code = connection.responseCode
            if (code !in 200..299) return@withContext null
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (failure: Exception) {
            return@withContext null
        } finally {
            connection.disconnect()
        }

        runCatching { parse(JSONObject(body)) }.getOrNull()
    }

    private fun parse(root: JSONObject): WeatherReading? {
        val entries = root.optJSONObject("temperature")?.optJSONArray("data") ?: return null

        var first: Int? = null
        var observatory: Int? = null

        for (index in 0 until entries.length()) {
            val entry = entries.optJSONObject(index) ?: continue
            if (!entry.has("value")) continue

            val celsius = entry.optDouble("value", Double.NaN)
            if (celsius.isNaN()) continue
            val value = celsius.roundToInt()

            if (first == null) first = value

            val place = entry.optString("place")
            if (place.contains("天文台") || place.contains("Observatory", ignoreCase = true)) {
                observatory = value
                break
            }
        }

        val temperature = observatory ?: first ?: return null

        val icons = mutableListOf<Int>()
        root.optJSONArray("icon")?.let { array ->
            for (index in 0 until array.length()) {
                if (!array.isNull(index)) icons += array.optInt(index)
            }
        }

        val warnings = mutableListOf<String>()
        root.optJSONArray("warningMessage")?.let { array ->
            for (index in 0 until array.length()) {
                val text = array.optString(index)
                if (text.isNotBlank()) warnings += text
            }
        }

        return WeatherReading(temperature, icons, warnings)
    }

    /**
     * Active warning codes from `dataType=warnsum` (e.g. WFIRER, TC8NE). Entries whose
     * actionCode is CANCEL are dropped.
     */
    suspend fun warningCodes(language: String): List<String> = withContext(Dispatchers.IO) {
        val lang = when (language) {
            "EN" -> "en"
            "SC" -> "sc"
            else -> "tc"
        }

        val connection = (URL("$WARNING_ENDPOINT&lang=$lang").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }

        val body = try {
            val code = connection.responseCode
            if (code !in 200..299) return@withContext emptyList()
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (failure: Exception) {
            return@withContext emptyList()
        } finally {
            connection.disconnect()
        }

        runCatching { parseWarnings(JSONObject(body)) }.getOrDefault(emptyList())
    }

    private fun parseWarnings(root: JSONObject): List<String> {
        val codes = mutableListOf<String>()
        val keys = root.keys()

        while (keys.hasNext()) {
            val key = keys.next()
            val entry = root.optJSONObject(key) ?: continue
            if (entry.optString("actionCode").equals("CANCEL", ignoreCase = true)) continue

            val code = entry.optString("code").ifBlank { key }
            if (code.isNotBlank()) codes += code.uppercase()
        }

        return codes
    }

    companion object {
        private const val ENDPOINT = "https://data.weather.gov.hk/weatherAPI/opendata/weather.php?dataType=rhrread"
        private const val WARNING_ENDPOINT = "https://data.weather.gov.hk/weatherAPI/opendata/weather.php?dataType=warnsum"
        private const val TIMEOUT_MS = 10_000

        /** Most severe first; also the order icons are picked in. */
        private val WARNING_PRIORITY = listOf(
            "TC10", "TC9", "TC8NE", "TC8NW", "TC8SE", "TC8SW",
            "WRAINR", "WRAINB", "WRAINA", "WTS",
            "WFIRER", "WFIREY", "WL", "WMSGNL",
            "WFROST", "WCOLD", "WHOT", "WFNTSA", "WTMW",
        )

        /** Highest-priority active warning code, or null when there is none. */
        fun primaryWarning(codes: List<String>): String? =
            WARNING_PRIORITY.firstOrNull { it in codes } ?: codes.firstOrNull()
    }
}
