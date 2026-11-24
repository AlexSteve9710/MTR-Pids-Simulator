package hk.mtr.pids.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

class MtrApiException(message: String) : IOException(message)

/**
 * MTR Next Train API. The same endpoint, parsing and clock handling as the desktop
 * build: the API reports Hong Kong wall-clock times with no zone, so the API's own
 * "now" is anchored to the device clock instead of assuming UTC+8.
 */
class MtrApiClient {

    suspend fun schedule(
        line: String,
        station: String,
        direction: String,
        language: String,
    ): ScheduleResult = withContext(Dispatchers.IO) {
        val url = buildString {
            append(ENDPOINT)
            append("?line=").append(URLEncoder.encode(line, "UTF-8"))
            append("&sta=").append(URLEncoder.encode(station, "UTF-8"))
            append("&lang=").append(URLEncoder.encode(language, "UTF-8"))
        }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }

        val body = try {
            val code = connection.responseCode
            if (code !in 200..299) throw MtrApiException("The MTR API returned HTTP $code.")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }

        parse(body, line, station, direction)
    }

    private fun parse(
        body: String,
        line: String,
        station: String,
        direction: String,
    ): ScheduleResult {
        val root = JSONObject(body)

        if (root.optInt("status", 0) != 1) {
            val message = root.optString("message")
            throw MtrApiException(message.ifBlank { "The MTR API returned an alert." })
        }

        val localNow = System.currentTimeMillis()
        val apiNow = parseTime(root.optString("curr_time").ifBlank { root.optString("sys_time") })
        val clockOffset = if (apiNow == null) 0L else localNow - apiNow
        val isDelay = root.optString("isdelay").equals("Y", ignoreCase = true)

        val trains = mutableListOf<TrainInfo>()
        val items = root.optJSONObject("data")
            ?.optJSONObject("$line-$station")
            ?.optJSONArray(direction)

        if (items != null) {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val arrival = parseTime(item.optString("time")) ?: continue
                trains += TrainInfo(
                    sequence = item.optString("seq"),
                    destinationCode = item.optString("dest"),
                    platform = item.optString("plat"),
                    arrivalAt = arrival + clockOffset,
                )
            }
        }

        return ScheduleResult(trains.sortedBy { it.arrivalAt }.take(MAX_ROWS), isDelay)
    }

    private fun parseTime(value: String): Long? {
        if (value.isBlank() || value == "-") return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(value)?.time
        }.getOrNull()
    }

    private companion object {
        const val ENDPOINT = "https://rt.data.gov.hk/v1/transport/mtr/getSchedule.php"
        const val TIMEOUT_MS = 8_000
        const val MAX_ROWS = 4
    }
}
