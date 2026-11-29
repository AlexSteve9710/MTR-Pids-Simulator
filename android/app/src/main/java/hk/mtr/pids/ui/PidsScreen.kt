package hk.mtr.pids.ui

import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hk.mtr.pids.data.MAX_CUSTOM_SCALE
import hk.mtr.pids.data.MIN_CUSTOM_SCALE

/** The reference board was drawn on a 16:9 1280x720 canvas; everything is laid out
 *  in those units and the whole canvas is scaled to the device, so the layout keeps
 *  its proportions on any tablet. */
private const val DESIGN_WIDTH = 1280f
private const val DESIGN_HEIGHT = 720f

/** Below this width (in design units) the board falls back to letterboxing. */
private const val MIN_DESIGN_WIDTH = 900f

/**
 * Black frame kept around the board, as a fraction of the screen height (≈27 px on a
 * 1080 px-high phone). Rounded corners and camera cut-outs sit in this margin.
 */
private const val EDGE_MARGIN_FRACTION = 0.025f

private const val STATUS_HEIGHT = 108f
private const val CONTENT_HEIGHT = 612f
private const val ROW_HEIGHT = 153f
private const val PROMO_HEIGHT = 459f

@Composable
fun PidsScreen(viewModel: PidsViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    // Back closes the settings overlay instead of leaving the app.
    BackHandler(enabled = ui.settingsOpen) { viewModel.closeSettings() }

    // Swipe left/right or pinch on the board to resize the custom display. Adjusting
    // the size turns adaptive mode off (see PidsViewModel.setCustomScale).
    val currentScale = rememberUpdatedState(ui.config.customScale)
    val resizeGesture = if (!ui.config.adaptiveDisplay && !ui.settingsOpen) {
        Modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                val factor = zoom * (1f + pan.x / size.width)
                val next = currentScale.value * factor
                viewModel.setCustomScale(next.coerceIn(MIN_CUSTOM_SCALE, MAX_CUSTOM_SCALE))
            }
        }
    } else {
        Modifier
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).then(resizeGesture),
        contentAlignment = Alignment.Center,
    ) {
        DesignCanvas(ui.config.adaptiveDisplay, ui.config.customScale) {
            Board(ui, viewModel)
        }
    }
}

/**
 * The board is designed on a 720-unit-tall canvas.
 *
 * Adaptive display: everything is scaled by the screen height, and the canvas takes
 * the available width in those units, so the layout fills the display instead of
 * being letterboxed. A thin black frame (a fixed fraction of the height) is kept on
 * all four sides so rounded corners and camera cut-outs never cover the board.
 * Very narrow screens fall back to fitting the whole 16:9 canvas.
 *
 * Custom display: the board is drawn as the fixed 16:9 design canvas, scaled to
 * [customScale] of the largest size that fits, and centred. Because it never fills
 * the available width, black bars remain on the left and right at every size.
 */
@Composable
private fun DesignCanvas(
    adaptiveDisplay: Boolean,
    customScale: Float,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val base = LocalDensity.current
        val inset = maxHeight.value * EDGE_MARGIN_FRACTION
        val usableWidth = (maxWidth.value - 2 * inset).coerceAtLeast(1f)
        val usableHeight = (maxHeight.value - 2 * inset).coerceAtLeast(1f)
        val scaleByHeight = usableHeight / DESIGN_HEIGHT

        if (!adaptiveDisplay) {
            val fitScale = minOf(usableWidth / DESIGN_WIDTH, usableHeight / DESIGN_HEIGHT)
            val scale = fitScale * customScale.coerceIn(MIN_CUSTOM_SCALE, MAX_CUSTOM_SCALE)
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density * scale, fontScale = 1f),
            ) {
                Box(Modifier.size(DESIGN_WIDTH.dp, DESIGN_HEIGHT.dp)) { content() }
            }
            return@BoxWithConstraints
        }

        val designWidth = usableWidth / scaleByHeight

        if (designWidth < MIN_DESIGN_WIDTH) {
            // Too narrow for the wide layout: fit the whole 16:9 canvas instead.
            val scale = minOf(usableWidth / DESIGN_WIDTH, scaleByHeight)
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density * scale, fontScale = 1f),
            ) {
                Box(Modifier.size(DESIGN_WIDTH.dp, DESIGN_HEIGHT.dp)) { content() }
            }
        } else {
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density * scaleByHeight, fontScale = 1f),
            ) {
                Box(Modifier.size(designWidth.dp, DESIGN_HEIGHT.dp)) { content() }
            }
        }
    }
}

@Composable
private fun Board(ui: PidsUi, viewModel: PidsViewModel) {
    val lineColor = parseColor(ui.lineColorHex)

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize()) {
            StatusBar(ui)
            Box(Modifier.fillMaxWidth().height(CONTENT_HEIGHT.dp)) {
                if (ui.showAdPanel) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().height(PROMO_HEIGHT.dp)) {
                            PromoPanel(ui, viewModel)
                        }
                        Box(Modifier.fillMaxWidth().height(ROW_HEIGHT.dp)) {
                            ui.nextTrain?.let { TrainRowContent(it, ui.language, lineColor) }
                        }
                    }
                } else if (ui.trains.isEmpty()) {
                    EmptyBoard(ui)
                } else {
                    Column(Modifier.fillMaxSize()) {
                        ui.trains.forEach { TrainRowContent(it, ui.language, lineColor) }
                    }
                }

                if (ui.promo is PromoView.Emergency) EmergencyOverlay()
            }
        }

        // Tap target for the settings panel (the desktop build uses a gear or F2).
        Text(
            text = "⚙",
            fontSize = 34.sp,
            color = Color(0xFFB8D2E6),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .size(52.dp)
                .clickable { viewModel.openSettings() },
        )

        if (ui.settingsOpen) {
            SettingsPanel(ui, viewModel)
        }
    }
}

@Composable
private fun StatusBar(ui: PidsUi) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(STATUS_HEIGHT.dp)
            .background(PidsColors.statusBar)
            .padding(start = 56.dp, end = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Active HKO warning (warnsum), drawn to the left of the weather icon.
        val warning = rememberAssetImage(ui.warningIconCode?.let { "Weather_icon/$it.png" })
        if (warning != null) {
            Image(
                bitmap = warning,
                contentDescription = null,
                modifier = Modifier.padding(end = 14.dp).height(54.dp),
                contentScale = ContentScale.Fit,
            )
        }

        val weather = rememberAssetImage("Weather_icon/${ui.weatherIconCode}.png")
        if (weather != null) {
            Image(
                bitmap = weather,
                contentDescription = null,
                modifier = Modifier.height(54.dp),
                contentScale = ContentScale.Fit,
            )
        }

        Text(
            text = ui.temperature,
            modifier = Modifier.padding(start = 18.dp),
            fontFamily = PidsFonts.latin,
            fontWeight = FontWeight.SemiBold,
            fontSize = 56.sp,
            color = Color.White,
        )

        Text(
            text = ui.status,
            modifier = Modifier.padding(start = 32.dp),
            fontFamily = PidsFonts.text(ui.language),
            fontWeight = PidsFonts.weight(ui.language),
            fontSize = 26.sp,
            color = PidsColors.statusText,
        )

        Box(Modifier.weight(1f))

        Text(
            text = ui.clock,
            fontFamily = PidsFonts.latin,
            fontWeight = FontWeight.SemiBold,
            fontSize = 65.sp,
            color = Color.White,
        )
    }
}

@Composable
private fun TrainRowContent(row: TrainRow, language: String, lineColor: Color) {
    val foreground = if (row.arriving) Color.Gray else Color.Black

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ROW_HEIGHT.dp)
            .background(if (row.alternate) PidsColors.alternateRow else Color.White),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = row.destination,
            modifier = Modifier
                .weight(790f)
                .padding(start = 60.dp, end = 24.dp),
            fontFamily = PidsFonts.text(language),
            fontWeight = PidsFonts.weight(language),
            fontSize = 85.sp,
            color = Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Box(Modifier.weight(190f), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(lineColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = row.badge,
                    fontFamily = PidsFonts.latin,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 61.sp,
                    color = Color.White,
                    maxLines = 1,
                )
            }
        }

        Row(
            modifier = Modifier
                .weight(300f)
                .fillMaxHeight()
                .padding(end = 56.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!row.arriving) {
                Text(
                    text = "${row.minutes} ",
                    fontFamily = PidsFonts.latin,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 79.sp,
                    color = foreground,
                )
            }
            Text(
                text = unitText(row.arriving, language),
                fontFamily = PidsFonts.text(language),
                fontWeight = PidsFonts.weight(language),
                fontSize = 50.sp,
                color = foreground,
            )
        }
    }
}

@Composable
private fun EmptyBoard(ui: PidsUi) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = ui.emptyMessage,
            fontFamily = PidsFonts.text(ui.language),
            fontSize = 42.sp,
            color = PidsColors.emptyText,
        )
    }
}

@Composable
private fun EmergencyOverlay() {
    val emergency = rememberAssetImage("promo/emergency.png")
    if (emergency != null) {
        Image(
            bitmap = emergency,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(Modifier.fillMaxSize().background(Color(0xFFB42318)))
    }
}

fun unitText(arriving: Boolean, language: String): String = when (language) {
    "EN" -> if (arriving) "Arriving" else "min"
    "SC" -> if (arriving) "即将抵达" else "分钟"
    else -> if (arriving) "即將抵達" else "分鐘"
}
