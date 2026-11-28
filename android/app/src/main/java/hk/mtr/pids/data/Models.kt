package hk.mtr.pids.data

data class StationInfo(
    val code: String = "",
    val zh: String = "",
    val sc: String = "",
    val en: String = "",
) {
    fun name(language: String): String = when (language) {
        "EN" -> en
        "SC" -> sc.ifBlank { zh }
        else -> zh
    }

    val displayName: String get() = if (en.isBlank()) zh else "$zh ($en)"
}

data class LineInfo(
    val code: String = "",
    val zh: String = "",
    val sc: String = "",
    val en: String = "",
    val color: String = "#E2231A",
    val stations: List<StationInfo> = emptyList(),
) {
    val displayName: String get() = if (en.isBlank()) zh else "$zh ($en)"
}

/**
 * One departure. [arrivalAt] is epoch millis on the local wall clock, so the
 * countdown can be recomputed every second without touching the network.
 */
data class TrainInfo(
    val sequence: String = "1",
    val destinationCode: String = "",
    val platform: String = "",
    val arrivalAt: Long = 0L,
)

data class ScheduleResult(
    val trains: List<TrainInfo> = emptyList(),
    val isDelay: Boolean = false,
)

enum class PromoKind { NONE, PASSENGER_LOAD, VIDEO, IMAGE, WELCOME, MESSAGE, HUH_TML, EMERGENCY }

data class PaxCar(val number: Int, val level: Char, val firstClass: Boolean)

data class PidsConfig(
    val lineCode: String = "TWL",
    val stationCode: String = "TSW",
    val direction: String = "UP",
    val language: String = "TC",
    val simulation: Boolean = true,
    val rotateLanguage: Boolean = true,
    val showAds: Boolean = true,
    val showModeLabel: Boolean = true,
    val showPaxLoad: Boolean = true,
    val weatherIcon: String = "50",
    val useLiveWeather: Boolean = true,
    val specialPromo: String = "NONE",
) {
    val isNormalPromotion: Boolean get() = specialPromo.isBlank() || specialPromo.equals("NONE", true)

    /** The Chinese variant the board shows; rotation always alternates with English. */
    val chineseVariant: String get() = if (language == "SC") "SC" else "TC"
}
