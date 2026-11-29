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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import hk.mtr.pids.data.MAX_CUSTOM_CORNER
import hk.mtr.pids.data.MAX_CUSTOM_FRACTION
import hk.mtr.pids.data.MIN_CUSTOM_CORNER
import hk.mtr.pids.data.MIN_CUSTOM_FRACTION
import kotlin.math.roundToInt

private val PROMOS = listOf(
    "正常輪播" to "NONE",
    "請勿靠近車門" to "STANDBACK_TRAIN",
    "請勿靠近幕門" to "STANDBACK_PSD",
    "請勿靠近閘門" to "STANDBACK_APG",
    "歡迎乘搭港鐵" to "WELCOME_MTR",
    "紅磡屯馬綫轉乘" to "HUH_TML",
    "緊急信息" to "EMERGENCY",
)

private const val MAX_AD_PICKS = 10

private fun languageName(code: String): String = when (code) {
    "EN" -> "English"
    "SC" -> "简体中文"
    else -> "繁體中文"
}

private fun directionName(code: String): String = when (code) {
    "DOWN" -> "下行"
    else -> "上行"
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
                .widthIn(max = 820.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp)
                .background(Color.White, RoundedCornerShape(14.dp))
                .padding(horizontal = 30.dp, vertical = 26.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("PIDS 設定", fontSize = 32.sp, color = Color(0xFF12293F))
            Text(
                "顯示設定",
                modifier = Modifier.padding(top = 4.dp),
                fontSize = 17.sp,
                color = Color(0xFF526779),
            )

            Toggle("自適應顯示（鋪滿畫面，無黑邊）", draft.adaptiveDisplay) {
                draft = draft.copy(adaptiveDisplay = it)
            }
            SizeSlider(
                label = "自訂顯示寬度",
                value = draft.customWidth,
                enabled = !draft.adaptiveDisplay,
            ) { draft = draft.copy(customWidth = it) }
            SizeSlider(
                label = "自訂顯示高度",
                value = draft.customHeight,
                enabled = !draft.adaptiveDisplay,
            ) { draft = draft.copy(customHeight = it) }
            CornerSlider(
                value = draft.customCornerRadius,
                enabled = !draft.adaptiveDisplay,
            ) { draft = draft.copy(customCornerRadius = it) }
            Text(
                "關閉自適應後可獨立調節寬高與圓角（內容等比縮放，不會拉伸）；開啟自適應時自訂調節停用。" +
                    "也可在看板上左右滑動調節寬度、上下滑動調節高度，或雙指縮放同時調節；" +
                    "自訂模式四周會保留黑邊。",
                modifier = Modifier.padding(start = 54.dp, top = 4.dp, end = 30.dp),
                fontSize = 15.sp,
                color = Color(0xFF526779),
            )

            Toggle("模擬模式（取消勾選則使用港鐵實時 API）", draft.simulation) {
                draft = draft.copy(simulation = it)
            }
            Toggle("每 45 秒輪換中文／英文", draft.rotateLanguage) {
                draft = draft.copy(rotateLanguage = it)
            }
            Toggle("顯示宣傳內容（廣告、車廂載客情況、特別廣播）", draft.showAds) {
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
                    Text("從相簿選擇圖片／影片（最多 $MAX_AD_PICKS 個）", fontSize = 17.sp)
                }

                OutlinedButton(
                    onClick = { viewModel.clearImportedAds() },
                    modifier = Modifier.padding(start = 8.dp, top = 6.dp),
                ) {
                    Text("清除已選", fontSize = 17.sp)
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
            Toggle("在狀態欄顯示「模擬／實時」標示", draft.showModeLabel) {
                draft = draft.copy(showModeLabel = it)
            }
            Toggle("顯示車廂載客情況（模擬）", draft.showPaxLoad) {
                draft = draft.copy(showPaxLoad = it)
            }

            Picker(
                label = "特別廣播",
                current = PROMOS.firstOrNull { it.second == draft.specialPromo }?.first ?: PROMOS.first().first,
                options = PROMOS,
            ) { draft = draft.copy(specialPromo = it) }

            Picker(
                label = "路綫",
                current = ui.lines.firstOrNull { it.code == draft.lineCode }?.displayName ?: draft.lineCode,
                options = ui.lines.map { it.displayName to it.code },
            ) { code ->
                val station = viewModel.stationsOf(code).firstOrNull()?.code ?: draft.stationCode
                draft = draft.copy(lineCode = code, stationCode = station)
            }

            Picker(
                label = "車站",
                current = stations.firstOrNull { it.code == draft.stationCode }?.displayName ?: draft.stationCode,
                options = stations.map { it.displayName to it.code },
            ) { draft = draft.copy(stationCode = it) }

            Picker(
                label = "方向",
                current = directionName(draft.direction),
                options = listOf("上行" to "UP", "下行" to "DOWN"),
            ) { draft = draft.copy(direction = it) }

            Picker(
                label = "顯示語言",
                current = languageName(draft.language),
                options = listOf("繁體中文" to "TC", "简体中文" to "SC", "English" to "EN"),
            ) { draft = draft.copy(language = it) }

            Toggle("使用香港天文台實時天氣", draft.useLiveWeather) {
                draft = draft.copy(useLiveWeather = it)
            }
            Text(
                "氣溫與圖示來自天文台實時報告；離線時改用下方的備用圖示。",
                modifier = Modifier.padding(start = 54.dp, top = 2.dp),
                fontSize = 15.sp,
                color = Color(0xFF526779),
            )

            Picker(
                label = "備用天氣圖示（關閉實時天氣或離線時使用）",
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
                            error = "請先選擇路綫與車站再套用。"
                        } else {
                            error = ""
                            viewModel.applyConfig(draft)
                            viewModel.closeSettings()
                        }
                    },
                ) { Text("套用／重新整理") }

                Button(onClick = { viewModel.closeSettings() }) { Text("關閉") }
            }

            if (error.isNotBlank()) {
                Text(error, modifier = Modifier.padding(top = 8.dp), fontSize = 17.sp, color = Color(0xFFB42318))
            }
            if (ui.error.isNotBlank()) {
                Text(ui.error, modifier = Modifier.padding(top = 8.dp), fontSize = 17.sp, color = Color(0xFFB42318))
            }

            Text(
                "API 資料每 10 秒更新一次；倒數每秒更新。" +
                    "廣告讀取自 Android/data/hk.mtr.pids/files/ads/（按「套用」重新掃描），" +
                    "該目錄為空時使用內置素材。",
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
private fun SizeSlider(
    label: String,
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Text(
        "$label：${(value * 100).roundToInt()}%",
        modifier = Modifier.padding(start = 54.dp, top = 10.dp),
        fontSize = 18.sp,
        color = if (enabled) Color(0xFF16324A) else Color(0xFF8A9BA8),
    )
    Slider(
        value = value,
        onValueChange = onChange,
        modifier = Modifier
            .padding(start = 38.dp, end = 30.dp)
            .fillMaxWidth(),
        enabled = enabled,
        valueRange = MIN_CUSTOM_FRACTION..MAX_CUSTOM_FRACTION,
    )
}

@Composable
private fun CornerSlider(
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Text(
        "自訂圓角：${value.roundToInt()}",
        modifier = Modifier.padding(start = 54.dp, top = 10.dp),
        fontSize = 18.sp,
        color = if (enabled) Color(0xFF16324A) else Color(0xFF8A9BA8),
    )
    Slider(
        value = value,
        onValueChange = onChange,
        modifier = Modifier
            .padding(start = 38.dp, end = 30.dp)
            .fillMaxWidth(),
        enabled = enabled,
        valueRange = MIN_CUSTOM_CORNER..MAX_CUSTOM_CORNER,
    )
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
