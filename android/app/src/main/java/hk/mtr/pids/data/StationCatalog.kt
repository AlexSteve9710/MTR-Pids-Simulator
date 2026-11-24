package hk.mtr.pids.data

import android.content.Context
import org.json.JSONArray

/**
 * Reads `assets/stations.json` (the same file the desktop build uses) and falls
 * back to a small built-in catalogue so the display always starts.
 */
class StationCatalog(private val context: Context) {

    private var lineList: List<LineInfo> = emptyList()
    private val linesByCode = mutableMapOf<String, LineInfo>()
    private val stationsByCode = mutableMapOf<String, StationInfo>()

    val allLines: List<LineInfo> get() = lineList

    fun load() {
        val parsed = runCatching {
            val text = context.assets.open("stations.json").bufferedReader().use { it.readText() }
            parse(text)
        }.getOrNull()

        adopt(if (!parsed.isNullOrEmpty()) parsed else fallback())
    }

    fun line(code: String): LineInfo? = linesByCode[code.uppercase()]

    fun station(code: String): StationInfo? = stationsByCode[code.uppercase()]

    fun stationName(code: String, language: String): String =
        station(code)?.name(language) ?: code

    private fun adopt(lines: List<LineInfo>) {
        lineList = lines
        linesByCode.clear()
        stationsByCode.clear()
        for (line in lines) {
            if (line.code.isBlank()) continue
            linesByCode[line.code.uppercase()] = line
            for (station in line.stations) {
                if (station.code.isBlank()) continue
                stationsByCode.putIfAbsent(station.code.uppercase(), station)
            }
        }
    }

    private fun parse(text: String): List<LineInfo> {
        val root = JSONArray(text)
        val lines = mutableListOf<LineInfo>()

        for (i in 0 until root.length()) {
            val line = root.getJSONObject(i)
            val stationsJson = line.optJSONArray("stations") ?: JSONArray()
            val stations = mutableListOf<StationInfo>()

            for (j in 0 until stationsJson.length()) {
                val station = stationsJson.getJSONObject(j)
                stations += StationInfo(
                    code = station.optString("code"),
                    zh = station.optString("zh"),
                    sc = station.optString("sc"),
                    en = station.optString("en"),
                )
            }

            lines += LineInfo(
                code = line.optString("code"),
                zh = line.optString("zh"),
                sc = line.optString("sc"),
                en = line.optString("en"),
                color = line.optString("color", "#E2231A"),
                stations = stations,
            )
        }

        return lines
    }

    private fun fallback(): List<LineInfo> = listOf(
        LineInfo(
            code = "TWL", zh = "荃灣綫", sc = "荃湾线", en = "Tsuen Wan Line", color = "#E2231A",
            stations = listOf(
                StationInfo("TSW", "荃灣", "荃湾", "Tsuen Wan"),
                StationInfo("CEN", "中環", "中环", "Central"),
            ),
        ),
        LineInfo(
            code = "ISL", zh = "港島綫", sc = "港岛线", en = "Island Line", color = "#007DC5",
            stations = listOf(
                StationInfo("CHW", "柴灣", "柴湾", "Chai Wan"),
                StationInfo("CEN", "中環", "中环", "Central"),
            ),
        ),
        LineInfo(
            code = "TKL", zh = "將軍澳綫", sc = "将军澳线", en = "Tseung Kwan O Line", color = "#7D499D",
            stations = listOf(
                StationInfo("TKO", "將軍澳", "将军澳", "Tseung Kwan O"),
                StationInfo("NOP", "北角", "北角", "North Point"),
            ),
        ),
    )
}
