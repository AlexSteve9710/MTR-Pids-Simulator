package hk.mtr.pids.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import hk.mtr.pids.data.AdItem
import hk.mtr.pids.data.AdRepository
import hk.mtr.pids.data.HkoWeatherClient
import hk.mtr.pids.data.LineInfo
import hk.mtr.pids.data.MAX_CUSTOM_FRACTION
import hk.mtr.pids.data.MIN_CUSTOM_FRACTION
import hk.mtr.pids.data.PaxCar
import hk.mtr.pids.data.PidsConfig
import hk.mtr.pids.data.PromoKind
import hk.mtr.pids.data.SettingsStore
import hk.mtr.pids.data.StationCatalog
import hk.mtr.pids.data.StationInfo
import hk.mtr.pids.data.TrainInfo
import hk.mtr.pids.data.TrainRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/** A row as the board renders it, already resolved for the current language. */
data class TrainRow(
    val destination: String,
    val badge: String,
    val minutes: Int,
    val arriving: Boolean,
    val alternate: Boolean,
)

sealed interface PromoView {
    data object None : PromoView
    data class ImageAd(val path: String, val inAssets: Boolean) : PromoView
    data class VideoAd(val path: String, val inAssets: Boolean) : PromoView
    data class PaxLoad(val cars: List<PaxCar>) : PromoView
    data object Welcome : PromoView
    data class Message(val zh: String, val en: String) : PromoView
    data object HuhTml : PromoView
    data object Emergency : PromoView
}

data class PidsUi(
    val config: PidsConfig = PidsConfig(),
    val language: String = "TC",
    val chineseVariant: String = "TC",
    val trains: List<TrainRow> = emptyList(),
    val nextTrain: TrainRow? = null,
    val clock: String = "",
    val status: String = "",
    val error: String = "",
    val temperature: String = "26°C",
    /** HKO icon code currently displayed — live reading, or the fallback chosen in settings. */
    val weatherIconCode: String = "50",
    /** Most severe active HKO warning code (warnsum), or null when there is none. */
    val warningIconCode: String? = null,
    val weatherWarning: String = "",
    val lineColorHex: String = "#E2231A",
    val showAdPanel: Boolean = false,
    val promo: PromoView = PromoView.None,
    val emptyMessage: String = "",
    val lines: List<LineInfo> = emptyList(),
    val settingsOpen: Boolean = false,
    val adsMessage: String = "",
) {
    val isEnglish: Boolean get() = language == "EN"
}

/**
 * Board state for the PIDS display: 1 s clock/countdown, 10 s schedule refresh and
 * the 45 s Chinese/English rotation, all paused together with the view model.
 */
class PidsViewModel(app: Application) : AndroidViewModel(app) {

    private val catalog = StationCatalog(app).apply { load() }
    private val repository = TrainRepository(catalog)
    private val settings = SettingsStore(app)
    private val ads = AdRepository(app)

    private var config: PidsConfig = settings.load()
    private var displayLanguage: String = config.language
    private var rawTrains: List<TrainInfo> = emptyList()
    private var adItems: List<AdItem> = ads.load()
    private var statusCode: String = "INITIALIZING"
    private var errorText: String = ""
    private var settingsOpen: Boolean = false
    private var adsMessage: String = ""

    private val weatherClient = HkoWeatherClient()
    private var temperatureText: String = "$SIMULATED_TEMPERATURE°C"
    private var weatherIconCode: String = config.weatherIcon.ifBlank { DEFAULT_WEATHER_ICON }
    private var warningIconCode: String? = null
    private var weatherWarning: String = ""
    private var hasLiveReading: Boolean = false

    private var promoEntries: List<PromoEntry> = emptyList()
    private var promoIndex: Int = 0
    private var promo: PromoView = PromoView.None
    private var promoJob: Job? = null
    private var saveJob: Job? = null

    private val clockFormat = SimpleDateFormat("HH:mm", Locale.US)

    private val _ui = MutableStateFlow(PidsUi())
    val ui: StateFlow<PidsUi> = _ui.asStateFlow()

    val lines: List<LineInfo> get() = catalog.allLines

    init {
        rebuildPromotions()
        startLoops()
        publish()
    }

    // ---------------------------------------------------------------- public API

    fun applyConfig(newConfig: PidsConfig) {
        config = newConfig
        displayLanguage = newConfig.language
        settings.save(newConfig)
        repository.resetSimulation()
        hasLiveReading = false
        rebuildPromotions()
        publish()
        viewModelScope.launch { refresh() }
        viewModelScope.launch { loadWeather() }
    }

    fun openSettings() {
        settingsOpen = true
        publish()
    }

    /**
     * Live update from the resize gesture (swipe / pinch on the board). Width and
     * height are independent; adjusting either means custom display, so adaptive
     * mode is switched off. The value is persisted once the gesture settles.
     */
    fun setCustomSize(widthFraction: Float, heightFraction: Float) {
        val width = widthFraction.coerceIn(MIN_CUSTOM_FRACTION, MAX_CUSTOM_FRACTION)
        val height = heightFraction.coerceIn(MIN_CUSTOM_FRACTION, MAX_CUSTOM_FRACTION)
        if (!config.adaptiveDisplay && config.customWidth == width && config.customHeight == height) return
        config = config.copy(adaptiveDisplay = false, customWidth = width, customHeight = height)
        publish()
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DEBOUNCE_MS)
            settings.save(config)
        }
    }

    fun closeSettings() {
        settingsOpen = false
        publish()
    }

    /** Called by the video player when playback ends or fails. */
    fun onVideoFinished() = advancePromotion()

    /**
     * Copies up to 10 media items chosen in the system photo picker into the runtime
     * ad folder, replacing the previous selection, and restarts the rotation.
     */
    fun importAds(uris: List<Uri>) {
        if (uris.isEmpty()) return

        viewModelScope.launch {
            val copied = withContext(Dispatchers.IO) { ads.replacePicked(uris) }
            adsMessage = if (copied == 0) {
                "沒有匯入支援的圖片或影片。"
            } else {
                "已匯入 $copied 個廣告，輪播已更新。"
            }
            rebuildPromotions()
            publish()
        }
    }

    /** Removes gallery imports so the rotation returns to the bundled adverts. */
    fun clearImportedAds() {
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) { ads.clearPicked() }
            adsMessage = if (removed == 0) {
                "沒有可清除的已選廣告。"
            } else {
                "已移除 $removed 個已選廣告。"
            }
            rebuildPromotions()
            publish()
        }
    }

    fun stationsOf(lineCode: String): List<StationInfo> = catalog.line(lineCode)?.stations ?: emptyList()

    fun weatherIcons(): List<String> = runCatching {
        getApplication<Application>().assets.list("Weather_icon")?.toList() ?: emptyList()
    }.getOrDefault(emptyList()).filter { it.endsWith(".png", true) }
        .map { it.substringBeforeLast('.') }
        .sorted()

    /** Videos play from disk; bundled ones are copied out of the APK by the repository. */
    fun videoFile(path: String, inAssets: Boolean): File? = ads.videoFile(path, inAssets)

    /** Shown in the settings panel so the ad source in use is obvious on the device. */
    fun adsSummary(): String {
        val source = ads.resolve()
        val where = source.folder?.let { "$it + 內置素材" } ?: "assets/ads（內置）"
        return "廣告來源：$where（${source.items.size} 個檔案）"
    }

    // ------------------------------------------------------------------- timers

    private fun startLoops() {
        viewModelScope.launch {
            while (isActive) {
                publish()
                delay(CLOCK_INTERVAL_MS)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                refresh()
                delay(REFRESH_INTERVAL_MS)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                delay(LANGUAGE_ROTATION_MS)
                if (config.rotateLanguage) {
                    displayLanguage = if (displayLanguage == "EN") config.chineseVariant else "EN"
                    publish()
                }
            }
        }

        viewModelScope.launch {
            while (isActive) {
                loadWeather()
                delay(WEATHER_INTERVAL_MS)
            }
        }
    }

    /**
     * Live reading from the Hong Kong Observatory (temperature + icon code), falling
     * back to the simulated 26 °C and the icon chosen in settings when offline or
     * switched off. A failed refresh keeps the last live reading on screen.
     */
    private suspend fun loadWeather() {
        if (config.useLiveWeather) {
            val reading = runCatching { weatherClient.current(config.language) }.getOrNull()
            if (reading != null) {
                temperatureText = "${reading.temperatureCelsius}°C"
                weatherWarning = reading.warnings.joinToString(" · ")
                weatherIconCode = reading.iconCodes.firstOrNull()?.toString() ?: config.weatherIcon
                hasLiveReading = true

                // Warnings come from warnsum; a failed fetch keeps the current icon.
                val codes = runCatching { weatherClient.warningCodes(config.language) }.getOrNull()
                if (codes != null) warningIconCode = HkoWeatherClient.primaryWarning(codes)

                android.util.Log.d(
                    "MTRPIDS",
                    "weather live: ${temperatureText} icon=$weatherIconCode warning=${warningIconCode ?: "none"} warnings=${reading.warnings.size}",
                )
                publish()
                return
            }

            if (hasLiveReading) return
        }

        temperatureText = "$SIMULATED_TEMPERATURE°C"
        weatherWarning = ""
        warningIconCode = null
        weatherIconCode = config.weatherIcon.ifBlank { DEFAULT_WEATHER_ICON }
        android.util.Log.d(
            "MTRPIDS",
            "weather simulated: live=${config.useLiveWeather} icon=$weatherIconCode",
        )
        publish()
    }

    private suspend fun refresh() {
        try {
            val result = repository.trains(config, System.currentTimeMillis())
            rawTrains = result.trains
            statusCode = when {
                config.simulation -> "SIMULATION"
                result.isDelay -> "SERVICE DELAY"
                else -> "LIVE"
            }
            errorText = if (!config.simulation && rawTrains.isEmpty()) {
                "No train schedule is currently available for this station/direction."
            } else {
                ""
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            // Keep the last good board on screen; the settings panel shows the error.
            statusCode = "DATA UNAVAILABLE"
            errorText = failure.message ?: "Unable to retrieve MTR data."
        }
        publish()
    }

    // --------------------------------------------------------------- promotions

    private data class PromoEntry(val kind: PromoKind, val ad: AdItem? = null)

    private val showAdPanel: Boolean
        get() = config.showAds &&
            (adItems.isNotEmpty() || config.showPaxLoad || !config.isNormalPromotion)

    private fun rebuildPromotions() {
        // Re-read on every apply so files pushed to the runtime folder are picked up
        // without restarting the app.
        adItems = ads.load()

        promoEntries = if (!config.isNormalPromotion) {
            listOf(PromoEntry(promoKindFor(config.specialPromo)))
        } else {
            buildList {
                if (config.showPaxLoad) add(PromoEntry(PromoKind.PASSENGER_LOAD))
                adItems.forEach { add(PromoEntry(if (it.isVideo) PromoKind.VIDEO else PromoKind.IMAGE, it)) }
            }
        }
        promoIndex = 0
        showCurrentPromotion()
    }

    private fun promoKindFor(specialPromo: String): PromoKind = when (specialPromo.uppercase()) {
        "STANDBACK_TRAIN", "STANDBACK_PSD", "STANDBACK_APG" -> PromoKind.MESSAGE
        "WELCOME_MTR" -> PromoKind.WELCOME
        "HUH_TML" -> PromoKind.HUH_TML
        "EMERGENCY" -> PromoKind.EMERGENCY
        else -> PromoKind.NONE
    }

    private fun showCurrentPromotion() {
        promoJob?.cancel()

        if (!showAdPanel || promoEntries.isEmpty()) {
            promo = PromoView.None
            return
        }

        if (promoIndex >= promoEntries.size) promoIndex = 0
        val entry = promoEntries[promoIndex]

        promo = when (entry.kind) {
            PromoKind.IMAGE -> PromoView.ImageAd(entry.ad?.path.orEmpty(), entry.ad?.inAssets ?: true)
            PromoKind.VIDEO -> PromoView.VideoAd(entry.ad?.path.orEmpty(), entry.ad?.inAssets ?: true)
            PromoKind.PASSENGER_LOAD -> PromoView.PaxLoad(paxCars())
            PromoKind.WELCOME -> PromoView.Welcome
            PromoKind.MESSAGE -> PromoView.Message(messageZh(), messageEn())
            PromoKind.HUH_TML -> PromoView.HuhTml
            PromoKind.EMERGENCY -> PromoView.Emergency
            PromoKind.NONE -> PromoView.None
        }

        when (entry.kind) {
            PromoKind.IMAGE, PromoKind.PASSENGER_LOAD -> scheduleAdvance(IMAGE_AD_MS)
            PromoKind.VIDEO -> scheduleAdvance(VIDEO_FALLBACK_MS) // MediaPlayer normally ends it first
            else -> Unit
        }
    }

    private fun scheduleAdvance(afterMs: Long) {
        promoJob?.cancel()
        promoJob = viewModelScope.launch {
            delay(afterMs)
            advancePromotion()
        }
    }

    private fun advancePromotion() {
        if (!config.isNormalPromotion || !showAdPanel || promoEntries.size <= 1) return
        promoIndex = (promoIndex + 1) % promoEntries.size
        showCurrentPromotion()
        publish()
    }

    private fun messageZh(): String {
        val sc = config.chineseVariant == "SC"
        return when (config.specialPromo.uppercase()) {
            "STANDBACK_TRAIN" -> if (sc) "请勿靠近车门" else "請勿靠近車門"
            "STANDBACK_PSD" -> if (sc) "请勿靠近幕门" else "請勿靠近幕門"
            "STANDBACK_APG" -> if (sc) "请勿靠近闸门" else "請勿靠近閘門"
            else -> ""
        }
    }

    private fun messageEn(): String = when (config.specialPromo.uppercase()) {
        "STANDBACK_TRAIN" -> "Please stand back from the train doors"
        "STANDBACK_PSD" -> "Please stand back from the platform doors"
        "STANDBACK_APG" -> "Please stand back from the platform gates"
        else -> ""
    }

    /** Simulated car occupancy — the Next Train API exposes none. */
    private fun paxCars(): List<PaxCar> {
        val carCount = when (config.lineCode.uppercase()) {
            "AEL" -> 7
            "SIL", "DRL" -> 3
            "EAL" -> 9
            else -> 8
        }
        val firstClassCar = if (config.lineCode.equals("EAL", true)) {
            if (config.direction == "UP") 4 else 6
        } else {
            -1
        }

        var seed = 0
        for (ch in "${config.lineCode}${config.stationCode}${config.direction}") {
            seed = (seed * 31 + ch.code) and 0x7fffffff
        }
        val pattern = PAX_PATTERNS[seed % PAX_PATTERNS.size]

        return (1..carCount).map { number ->
            PaxCar(
                number = number,
                level = pattern[(number - 1) % pattern.length],
                firstClass = number == firstClassCar,
            )
        }
    }

    /**
     * On the PIDS board a two-character Chinese station name has a visible gap
     * between its characters (about two spaces wide); longer names are shown as-is.
     */
    private fun destinationName(code: String): String {
        val name = catalog.stationName(code, displayLanguage)
        return if (displayLanguage != "EN" && name.length == 2) "${name[0]}  ${name[1]}" else name
    }

    // ------------------------------------------------------------------ publish

    private fun publish() {
        val now = System.currentTimeMillis()
        val showAds = showAdPanel

        val rows = rawTrains.mapIndexed { index, train ->
            val minutes = max(0, ceil((train.arrivalAt - now) / 60_000.0).toInt())
            TrainRow(
                destination = destinationName(train.destinationCode),
                badge = if (train.platform.isBlank() || train.platform == "-") train.sequence else train.platform,
                minutes = minutes,
                arriving = minutes <= 1,
                alternate = showAds || index % 2 == 1,
            )
        }

        _ui.value = PidsUi(
            config = config,
            language = displayLanguage,
            chineseVariant = config.chineseVariant,
            trains = rows,
            nextTrain = rows.firstOrNull(),
            clock = clockFormat.format(Date(now)),
            status = statusText(),
            error = errorText,
            temperature = temperatureText,
            weatherIconCode = weatherIconCode,
            warningIconCode = warningIconCode,
            weatherWarning = weatherWarning,
            lineColorHex = catalog.line(config.lineCode)?.color ?: "#E2231A",
            showAdPanel = showAds,
            promo = if (showAds) promo else PromoView.None,
            emptyMessage = when (displayLanguage) {
                "EN" -> "No train schedule available"
                "SC" -> "暂无列车资料"
                else -> "暫無列車資料"
            },
            lines = catalog.allLines,
            settingsOpen = settingsOpen,
            adsMessage = adsMessage,
        )
    }

    private fun statusText(): String {
        val traditional = displayLanguage == "TC"
        val simplified = displayLanguage == "SC"

        if (!config.showModeLabel && (statusCode == "SIMULATION" || statusCode == "LIVE")) return ""

        return when (statusCode) {
            "SIMULATION" -> if (traditional) "模擬" else if (simplified) "模拟" else "SIMULATION"
            "LIVE" -> if (traditional) "實時" else if (simplified) "实时" else "LIVE"
            "SERVICE DELAY" -> if (traditional) "服務延誤" else if (simplified) "服务延误" else "SERVICE DELAY"
            "DATA UNAVAILABLE" -> if (traditional) "資料不可用" else if (simplified) "资料不可用" else "DATA UNAVAILABLE"
            else -> "INITIALIZING"
        }
    }

    private companion object {
        const val CLOCK_INTERVAL_MS = 1_000L
        const val REFRESH_INTERVAL_MS = 10_000L
        const val LANGUAGE_ROTATION_MS = 45_000L
        const val IMAGE_AD_MS = 10_000L
        const val VIDEO_FALLBACK_MS = 10 * 60_000L
        const val WEATHER_INTERVAL_MS = 10 * 60_000L
        const val SAVE_DEBOUNCE_MS = 400L
        const val SIMULATED_TEMPERATURE = 26
        const val DEFAULT_WEATHER_ICON = "50"

        val PAX_PATTERNS = listOf(
            "LLMHMLLLM",
            "MLLMHLLML",
            "LLMMLLHLM",
            "LMLHHLLLM",
        )
    }
}
