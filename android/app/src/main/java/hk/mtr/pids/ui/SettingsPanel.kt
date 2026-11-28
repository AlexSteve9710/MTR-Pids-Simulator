package hk.mtr.pids.ui

import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PROMOS = listOf(
    "正常輪播 / Normal rotation" to "NONE",
    "請勿靠近車門 / Stand back from train doors" to "STANDBACK_TRAIN",
    "請勿靠近幕門 / Stand back from platform doors" to "STANDBACK_PSD",
    "請勿靠近閘門 / Stand back from platform gates" to "STANDBACK_APG",
    "歡迎乘搭港鐵 / Welcome to the MTR" to "WELCOME_MTR",
    "紅磡屯馬綫轉乘 / Hung Hom Tuen Ma transfer" to "HUH_TML",
    "緊急信息 / Emergency message" to "EMERGENCY",
)

private const val MAX_AD_PICKS = 10

private fun languageName(code: String): String = when (code) {
    "EN" -> "English"
    "SC" -> "简体中文"
    else -> "繁體中文"
}

@Composable
fun SettingsPanel(ui: PidsUi, viewModel: PidsViewModel) {
    var draft by remember(ui.settingsOpen) { mutableStateOf(ui.config) }
    var error by remember(ui.settingsOpen) { mutableStateOf("") }

    val stations = remember(draft.lineCode, ui.lines) { viewModel.stationsOf(draft.lineCode) }
    val weatherIcons = remember { viewModel.weatherIcons() }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x9E04203A)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(820.dp)
                .heightIn(max = 680.dp)
                .background(Color.White, RoundedCornerShape(14.dp))
                .padding(horizontal = 30.dp, vertical = 26.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("PIDS Settings", fontSize = 32.sp, color = Color(0xFF12293F))
            Text(
                "顯示設定 / Display configuration",
                modifier = Modifier.padding(top = 4.dp),
                fontSize = 17.sp,
                color = Color(0xFF526779),
            )

            Toggle("Simulation mode (clear to use the live MTR API)", draft.simulation) {
                draft = draft.copy(simulation = it)
            }
            Toggle("Rotate 中文 / English every 45 seconds", draft.rotateLanguage) {
                draft = draft.copy(rotateLanguage = it)
            }
            Toggle("Show promotions (ads, passenger load, announcements)", draft.showAds) {
                draft = draft.copy(showAds = it)
            }
            Text(
                viewModel.adsSummary(),
                modifier = Modifier.padding(start = 54.dp, top = 2.dp),
                fontSize = 15.sp,
                color = Color(0xFF526779),
            )

            val pickAds = rememberLauncherForActivityResult(
                ActivityResultContracts.PickMultipleVisualMedia(MAX_AD_PICKS),
            ) { uris -> viewModel.importAds(uris) }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        pickAds.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                        )
                    },
                    modifier = Modifier.padding(start = 54.dp, top = 6.dp),
                ) {
                    Text("Choose images / videos from gallery (max $MAX_AD_PICKS)", fontSize = 17.sp)
                }

                OutlinedButton(
                    onClick = { viewModel.clearImportedAds() },
                    modifier = Modifier.padding(start = 8.dp, top = 6.dp),
                ) {
                    Text("Clear picked", fontSize = 17.sp)
                }
            }

            if (ui.adsMessage.isNotBlank()) {
                Text(
                    ui.adsMessage,
                    modifier = Modifier.padding(start = 54.dp, top = 4.dp),
                    fontSize = 15.sp,
                    color = Color(0xFF1D6B3F),
                )
            }
            Toggle("Show 模擬 / LIVE label in the status bar", draft.showModeLabel) {
                draft = draft.copy(showModeLabel = it)
            }
            Toggle("Show passenger-load display (simulated)", draft.showPaxLoad) {
                draft = draft.copy(showPaxLoad = it)
            }

            Picker(
                label = "Special announcement",
                current = PROMOS.firstOrNull { it.second == draft.specialPromo }?.first ?: PROMOS.first().first,
                options = PROMOS,
            ) { draft = draft.copy(specialPromo = it) }

            Picker(
                label = "Line",
                current = ui.lines.firstOrNull { it.code == draft.lineCode }?.displayName ?: draft.lineCode,
                options = ui.lines.map { it.displayName to it.code },
            ) { code ->
                val station = viewModel.stationsOf(code).firstOrNull()?.code ?: draft.stationCode
                draft = draft.copy(lineCode = code, stationCode = station)
            }

            Picker(
                label = "Station",
                current = stations.firstOrNull { it.code == draft.stationCode }?.displayName ?: draft.stationCode,
                options = stations.map { it.displayName to it.code },
            ) { draft = draft.copy(stationCode = it) }

            Picker(
                label = "Direction",
                current = draft.direction,
                options = listOf("UP" to "UP", "DOWN" to "DOWN"),
            ) { draft = draft.copy(direction = it) }

            Picker(
                label = "Display language",
                current = languageName(draft.language),
                options = listOf("繁體中文" to "TC", "简体中文" to "SC", "English" to "EN"),
            ) { draft = draft.copy(language = it) }

            Toggle("Use live weather from the Hong Kong Observatory", draft.useLiveWeather) {
                draft = draft.copy(useLiveWeather = it)
            }
            Text(
                "Temperature and icon come from the HKO real-time report; offline, the fallback icon below is used.",
                modifier = Modifier.padding(start = 54.dp, top = 2.dp),
                fontSize = 15.sp,
                color = Color(0xFF526779),
            )

            Picker(
                label = "Fallback weather icon (live weather off or offline)",
                current = draft.weatherIcon,
                options = weatherIcons.map { it to it },
            ) { draft = draft.copy(weatherIcon = it) }

            if (ui.weatherWarning.isNotBlank()) {
                Text(
                    ui.weatherWarning,
                    modifier = Modifier.padding(start = 54.dp, top = 4.dp),
                    fontSize = 15.sp,
                    color = Color(0xFFB54708),
                )
            }

            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (draft.lineCode.isBlank() || draft.stationCode.isBlank()) {
                            error = "Select a line and station before applying."
                        } else {
                            error = ""
                            viewModel.applyConfig(draft)
                            viewModel.closeSettings()
                        }
                    },
                ) { Text("Apply / Refresh") }

                Button(onClick = { viewModel.closeSettings() }) { Text("Close") }
            }

            if (error.isNotBlank()) {
                Text(error, modifier = Modifier.padding(top = 8.dp), fontSize = 17.sp, color = Color(0xFFB42318))
            }
            if (ui.error.isNotBlank()) {
                Text(ui.error, modifier = Modifier.padding(top = 8.dp), fontSize = 17.sp, color = Color(0xFFB42318))
            }

            Text(
                "API data refreshes every 10 seconds; the countdown updates every second. " +
                    "Adverts are read from Android/data/hk.mtr.pids/files/ads/ — press Apply to rescan — " +
                    "and the bundled assets are used when that folder is empty.",
                modifier = Modifier.padding(top = 14.dp),
                fontSize = 16.sp,
                color = Color(0xFF526779),
            )
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, modifier = Modifier.padding(start = 6.dp), fontSize = 20.sp, color = Color(0xFF16324A))
    }
}

@Composable
private fun Picker(
    label: String,
    current: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(Modifier.padding(top = 14.dp)) {
        Text(label, fontSize = 20.sp, color = Color(0xFF16324A))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().height(58.dp),
            ) {
                Text(current, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (name, value) ->
                    DropdownMenuItem(
                        text = { Text(name, fontSize = 18.sp) },
                        onClick = {
                            expanded = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}
