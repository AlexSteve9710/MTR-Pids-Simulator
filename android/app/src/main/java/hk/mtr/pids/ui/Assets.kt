package hk.mtr.pids.ui

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import android.graphics.Color as AndroidColor

/** Decodes a bundled asset (PNG/JPG) once and caches it for the composition. */
@Composable
fun rememberAssetImage(path: String?): ImageBitmap? {
    val context = LocalContext.current
    return remember(path) {
        if (path.isNullOrBlank()) return@remember null
        runCatching {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }
}

/**
 * Decodes media from either the bundled assets or a runtime file, so adverts can be
 * swapped on the device without rebuilding the APK.
 */
@Composable
fun rememberMediaImage(path: String, inAssets: Boolean): ImageBitmap? {
    val context = LocalContext.current
    return remember(path, inAssets) {
        runCatching {
            if (inAssets) {
                context.assets.open(path).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } else {
                BitmapFactory.decodeFile(path)?.asImageBitmap()
            }
        }.getOrNull()
    }
}

/** Parses "#RRGGBB" from stations.json, falling back to MTR red. */
fun parseColor(hex: String?): androidx.compose.ui.graphics.Color {
    val value = hex?.trim().orEmpty()
    return runCatching { androidx.compose.ui.graphics.Color(AndroidColor.parseColor(value)) }
        .getOrElse { androidx.compose.ui.graphics.Color(0xFFE2231A) }
}
