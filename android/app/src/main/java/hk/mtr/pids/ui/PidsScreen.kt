package hk.mtr.pids.ui

import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hk.mtr.pids.data.MAX_CUSTOM_CORNER
import hk.mtr.pids.data.MAX_CUSTOM_FRACTION
import hk.mtr.pids.data.MIN_CUSTOM_CORNER
import hk.mtr.pids.data.MIN_CUSTOM_FRACTION
import kotlin.math.abs

/** The reference board was drawn on a 1280x720 canvas; everything is laid out in
 *  those units and scaled to the device. */
private const val DESIGN_HEIGHT = 720f

private const val STATUS_HEIGHT = 108f
private const val CONTENT_HEIGHT = 612f
private const val ROW_HEIGHT = 153f
private const val PROMO_HEIGHT = 459f

@Composable
fun PidsScreen(viewModel: PidsViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    // Back closes the settings overlay instead of leaving the app.
    BackHandler(enabled = ui.settingsOpen) { viewModel.closeSettings() }

    // Swipe horizontally for the custom width, vertically for the custom height;
    // pinch scales both. Adjusting the size turns adaptive mode off (see
    // PidsViewModel.setCustomSize).
    val currentSize = rememberUpdatedState(ui.config.customWidth to ui.config.customHeight)
    val resizeGesture = if (!ui.config.adaptiveDisplay && !ui.settingsOpen) {
        Modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                val (width, height) = currentSize.value
                // A one-finger drag resizes the dominant axis; a pinch scales both.
                val widthPan = if (zoom == 1f && abs(pan.x) >= abs(pan.y)) {
                    1f + pan.x / size.width
                } else {
                    1f
                }
                val heightPan = if (zoom == 1f && abs(pan.y) > abs(pan.x)) {
                    1f + pan.y / size.height
                } else {
                    1f
                }
                viewModel.setCustomSize(width * zoom * widthPan, height * zoom * heightPan)
            }
        }
    } else {
        Modifier
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).then(resizeGesture),
        contentAlignment = Alignment.Center,
    ) {
        DesignCanvas(
            ui.config.adaptiveDisplay,
            ui.config.customWidth,
            ui.config.customHeight,
            ui.config.customCornerRadius,
        ) {
            Board(ui, viewModel)
        }
    }
}

/**
 * The board is designed on a 720-unit-tall canvas.
 *
 * Adaptive display: everything is scaled by the screen height and the canvas takes
 * the full width in those units, so the board fills the whole window on any aspect
 * ratio — no letterboxing, even on near-square or split-screen devices.
 *
 * Custom display: the board's display rectangle is sized to [customWidth] ×
 * [customHeight] of the screen and centred, so black bars always remain. The content
 * keeps its proportions: height sets one uniform scale for everything, while width
 * changes the layout width in design units (rows reflow, text is never stretched).
 * [customCornerRadius] rounds the rectangle's corners.
 */
@Composable
private fun DesignCanvas(
    adaptiveDisplay: Boolean,
    customWidth: Float,
    customHeight: Float,
    customCornerRadius: Float,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val base = LocalDensity.current

        if (adaptiveDisplay) {
            val scale = maxHeight.value / DESIGN_HEIGHT
            val designWidth = maxWidth.value / scale
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density * scale, fontScale = 1f),
            ) {
                Box(Modifier.size(designWidth.dp, DESIGN_HEIGHT.dp)) { content() }
            }
            return@BoxWithConstraints
        }

        val targetWidth = maxWidth.value *
            customWidth.coerceIn(MIN_CUSTOM_FRACTION, MAX_CUSTOM_FRACTION)
        val targetHeight = maxHeight.value *
            customHeight.coerceIn(MIN_CUSTOM_FRACTION, MAX_CUSTOM_FRACTION)
        // One uniform scale from the height; the extra/missing width becomes layout
        // width, so fonts, images and video keep their aspect ratio.
        val scale = targetHeight / DESIGN_HEIGHT
        val designWidth = targetWidth / scale

        CompositionLocalProvider(
            LocalDensity provides Density(density = base.density * scale, fontScale = 1f),
        ) {
            Box(
                Modifier
                    .size(designWidth.dp, DESIGN_HEIGHT.dp)
                    .clip(
                        RoundedCornerShape(
                            customCornerRadius.coerceIn(MIN_CUSTOM_CORNER, MAX_CUSTOM_CORNER).dp,
                        ),
                    ),
            ) { content() }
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
        Box(Modifier.weight(0.7f).fillMaxHeight()) {
            // Left and right groups shrink independently when a narrow custom size
            // leaves them without enough room; text never wraps.
            ScaledToFit(alignEnd = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                }
            }
        }

        Box(Modifier.weight(0.3f).fillMaxHeight()) {
            ScaledToFit(alignEnd = true) {
                Text(
                    text = ui.clock,
                    fontFamily = PidsFonts.latin,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 65.sp,
                    color = Color.White,
                )
            }
        }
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

        Box(
            modifier = Modifier
                .weight(300f)
                .fillMaxHeight()
                .padding(end = 56.dp),
        ) {
            // Down-only fit: "Arriving" / two-digit minutes stay on one line by
            // shrinking the whole block uniformly instead of wrapping or clipping.
            ScaledToFit(alignEnd = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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

/**
 * Down-only fit inside the available box, centred vertically. Lays the content out
 * at its natural width, then scales it uniformly (never up) if it is too wide, so
 * text keeps its proportions and never wraps.
 */
@Composable
private fun ScaledToFit(alignEnd: Boolean = false, content: @Composable () -> Unit) {
    SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
        val placeable = subcompose(FIT_KEY, content).first().measure(Constraints())
        val scale = if (placeable.width == 0) {
            1f
        } else {
            minOf(1f, constraints.maxWidth.toFloat() / placeable.width)
        }
        val width = (placeable.width * scale).toInt()
        val height = (placeable.height * scale).toInt()
        val x = if (alignEnd) constraints.maxWidth - width else 0

        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(
                x = x,
                y = (constraints.maxHeight - height) / 2,
            ) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

private const val FIT_KEY = "fit"
