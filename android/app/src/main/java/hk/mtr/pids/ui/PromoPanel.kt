package hk.mtr.pids.ui

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import hk.mtr.pids.data.PaxCar
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun PromoPanel(ui: PidsUi, viewModel: PidsViewModel) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (val promo = ui.promo) {
            is PromoView.ImageAd -> {
                val image = rememberMediaImage(promo.path, promo.inAssets)
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                }
            }

            is PromoView.VideoAd -> AdVideo(promo.path, promo.inAssets, viewModel)
            is PromoView.PaxLoad -> PaxLoadPanel(promo.cars, ui.chineseVariant)
            PromoView.Welcome -> WelcomePanel(ui.chineseVariant)
            is PromoView.Message -> MessagePanel(promo.zh, promo.en, ui.chineseVariant)
            PromoView.HuhTml -> HuhTmlPanel(ui.chineseVariant)
            else -> Unit
        }
    }
}

@Composable
private fun AdVideo(path: String, inAssets: Boolean, viewModel: PidsViewModel) {
    val player = remember(path, inAssets) { mutableStateOf<VideoView?>(null) }
    val file: File? = remember(path, inAssets) { viewModel.videoFile(path, inAssets) }

    // A device without a matching codec prepares the file but never draws a frame,
    // which would leave the panel black until the ten-minute fallback. Watch the
    // playback position instead of trusting onPrepared.
    LaunchedEffect(path, inAssets) {
        if (file == null) {
            viewModel.onVideoFinished()
            return@LaunchedEffect
        }

        delay(1_500)
        var progressed = false
        repeat(VIDEO_PROGRESS_CHECKS) {
            val view = player.value
            if (view != null && view.isPlaying && view.currentPosition > 0) {
                progressed = true
                return@LaunchedEffect
            }
            delay(1_000)
        }
        if (!progressed) viewModel.onVideoFinished()
    }

    if (file == null) return

    val aspect = remember(file) { videoAspect(file) }

    // Fitted at the video's own aspect ratio, then scaled up around the centre with the
    // overflow clipped, so the advert reads larger while the train row below stays put.
    Box(
        modifier = Modifier.fillMaxSize().clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier
                .aspectRatio(aspect)
                .graphicsLayer {
                    scaleX = VIDEO_ZOOM
                    scaleY = VIDEO_ZOOM
                },
            factory = { ctx ->
                VideoView(ctx).apply {
                    // setVideoPath() is routed through the content resolver on recent
                    // APIs and fails for a cache file; an explicit file:// URI works.
                    setVideoURI(Uri.fromFile(file))
                    // VideoView only prepares on its own — playback needs an explicit
                    // start() once the surface is ready, otherwise nothing is drawn.
                    setOnPreparedListener { player ->
                        player.isLooping = false
                        start()
                    }
                    setOnCompletionListener { viewModel.onVideoFinished() }
                    setOnErrorListener { _, _, _ ->
                        viewModel.onVideoFinished()
                        true
                    }
                    player.value = this
                }
            },
        )
    }
}

/** Slight enlargement over the fitted size, as on the desktop build. */
private const val VIDEO_ZOOM = 1.25f

/** Car artwork height in design units; every car is drawn at this height. */
private const val CAR_HEIGHT = 100f

/** Natural aspect ratio of the video file, falling back to 16:9. */
private fun videoAspect(file: File?): Float {
    if (file == null) return 16f / 9f

    return runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0

            when {
                width <= 0 || height <= 0 -> 16f / 9f
                rotation == 90 || rotation == 270 -> height.toFloat() / width
                else -> width.toFloat() / height
            }
        } finally {
            retriever.release()
        }
    }.getOrDefault(16f / 9f)
}

private const val VIDEO_PROGRESS_CHECKS = 6

@Composable
private fun PaxLoadPanel(cars: List<PaxCar>, variant: String) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.White).padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScaledToWidth(Modifier.fillMaxWidth().padding(horizontal = 40.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = paxHeader(variant),
                    fontFamily = PidsFonts.text(variant),
                    fontSize = 96.sp,
                    color = PidsColors.promoText,
                )
                Text(
                    text = "Please go to Cars with spacious space",
                    modifier = Modifier.padding(top = 4.dp),
                    fontFamily = PidsFonts.latin,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 56.sp,
                    color = PidsColors.promoText,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(start = 40.dp, end = 40.dp, top = 10.dp, bottom = 10.dp),
        ) {
            // Eight cars at their natural size are wider than the panel, so the row
            // is scaled down as one unit (the desktop build's Viewbox). Without this
            // the first and last car are clipped at the panel edges.
            ScaledToFit {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    cars.forEach { car -> PaxCarItem(car, variant) }
                }
            }
        }
    }
}

/** Down-only fit: lays the content out at its natural size and scales it to the box. */
@Composable
private fun ScaledToFit(content: @Composable () -> Unit) {
    SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
        val placeable = subcompose(FIT_CONTENT_KEY, content).first().measure(Constraints())

        val width = placeable.width
        val height = placeable.height
        val scale = if (width == 0 || height == 0) {
            1f
        } else {
            minOf(
                constraints.maxWidth.toFloat() / width,
                constraints.maxHeight.toFloat() / height,
                1f,
            )
        }

        val scaledWidth = (width * scale).toInt()
        val scaledHeight = (height * scale).toInt()

        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(
                x = (constraints.maxWidth - scaledWidth) / 2,
                y = (constraints.maxHeight - scaledHeight) / 2,
            ) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

private const val FIT_CONTENT_KEY = "fit"

/**
 * Down-only horizontal fit: lays the content out at its natural width and scales it
 * (uniformly) so it fits the available width. Keeps the large promo headings intact
 * on narrow adaptive layouts instead of clipping them at the screen edges.
 */
@Composable
private fun ScaledToWidth(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SubcomposeLayout(modifier) { constraints ->
        val placeable = subcompose(FIT_WIDTH_CONTENT_KEY, content).first().measure(Constraints())

        val width = placeable.width
        val scale = if (width == 0) 1f else minOf(1f, constraints.maxWidth.toFloat() / width)
        val scaledWidth = (width * scale).toInt()
        val scaledHeight = (placeable.height * scale).toInt()

        layout(constraints.maxWidth, scaledHeight) {
            placeable.placeWithLayer(
                x = (constraints.maxWidth - scaledWidth) / 2,
                y = 0,
            ) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

private const val FIT_WIDTH_CONTENT_KEY = "fit-width"

@Composable
private fun PaxCarItem(car: PaxCar, variant: String) {
    val head = car.number == 1
    val image = rememberAssetImage("promo/Pax${car.level}${if (head) "H" else ""}.png")

    Column(Modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (image != null) {
            // Height must be pinned explicitly: with an unbounded width Compose sizes an
            // Image from the bitmap's intrinsic width and derives the height from the
            // aspect ratio, which made the head car (1.55:1) shorter than the others.
            val carWidth = CAR_HEIGHT * image.width / image.height
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.height(CAR_HEIGHT.dp).width(carWidth.dp),
                contentScale = ContentScale.Fit,
            )
        }
        Box(Modifier.height(80.dp).padding(top = 4.dp), contentAlignment = Alignment.TopCenter) {
            if (car.firstClass) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("頭等", fontFamily = PidsFonts.text(variant), fontSize = 28.sp, color = PidsColors.promoText)
                    Text(
                        "First Class",
                        fontFamily = PidsFonts.latin,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = PidsColors.promoText,
                    )
                }
            } else {
                Text(
                    text = car.number.toString(),
                    fontFamily = PidsFonts.latin,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 64.sp,
                    color = PidsColors.promoText,
                )
            }
        }
    }
}

@Composable
private fun WelcomePanel(variant: String) {
    Box(Modifier.fillMaxSize()) {
        val background = rememberAssetImage("promo/city.jpg")
        if (background != null) {
            Image(
                bitmap = background,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            ScaledToWidth(Modifier.fillMaxWidth().padding(horizontal = 40.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (variant == "SC") "欢迎乘搭港铁" else "歡迎乘搭港鐵",
                        fontFamily = PidsFonts.text(variant),
                        fontSize = 137.sp,
                        color = PidsColors.promoText,
                    )
                    Text(
                        text = "Welcome to the MTR",
                        modifier = Modifier.padding(top = 6.dp),
                        fontFamily = PidsFonts.latin,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 101.sp,
                        color = PidsColors.promoText,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessagePanel(zh: String, en: String, variant: String) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.White).padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScaledToWidth(Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = zh,
                    fontFamily = PidsFonts.text(variant),
                    fontSize = 74.sp,
                    color = PidsColors.promoText,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = en,
                    modifier = Modifier.padding(top = 12.dp),
                    fontFamily = PidsFonts.latin,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 52.sp,
                    color = PidsColors.promoText,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun HuhTmlPanel(variant: String) {
    Row(Modifier.fillMaxSize().background(PidsColors.huhBackground)) {
        Column(
            modifier = Modifier.weight(0.36f).fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val train = rememberAssetImage("promo/train.png")
            if (train != null) {
                Image(
                    bitmap = train,
                    contentDescription = null,
                    modifier = Modifier.width(200.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(
                text = if (variant == "SC") "屯马线" else "屯馬綫",
                modifier = Modifier.padding(top = 8.dp),
                fontFamily = PidsFonts.text(variant),
                fontSize = 54.sp,
                color = Color.White,
            )
        }

        Row(Modifier.weight(0.64f).fillMaxHeight()) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(Color.White))
            Column(
                modifier = Modifier.weight(1f).padding(start = 70.dp, end = 40.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (variant == "SC") "请听从指示" else "請跟從指示",
                    fontFamily = PidsFonts.text(variant),
                    fontSize = 38.sp,
                    color = Color.White,
                )
                Text(
                    text = if (variant == "SC") "经C出口大堂前往" else "經C出口大堂前往",
                    modifier = Modifier.padding(top = 14.dp),
                    fontFamily = PidsFonts.text(variant),
                    fontSize = 54.sp,
                    color = Color.White,
                )
                Text(
                    text = if (variant == "SC") "新月台转车" else "新月台轉車",
                    fontFamily = PidsFonts.text(variant),
                    fontSize = 54.sp,
                    color = Color.White,
                )
            }
        }
    }
}

private fun paxHeader(variant: String): String =
    if (variant == "SC") "您可前往有较多空间的车厢" else "您可前往有較多空間的車廂"
