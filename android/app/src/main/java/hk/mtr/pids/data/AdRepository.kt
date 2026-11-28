package hk.mtr.pids.data

import android.content.Context
import android.net.Uri
import java.io.File

data class AdItem(
    val name: String,
    /** Asset path ("ads/0.jpg") or absolute file path, depending on [inAssets]. */
    val path: String,
    val isVideo: Boolean,
    val inAssets: Boolean,
)

/**
 * Advertisements, runtime folder first:
 *
 *   /sdcard/Android/data/hk.mtr.pids/files/ads/
 *
 * Files dropped or `adb push`ed there win, so a demo tablet can change its adverts
 * without rebuilding the APK. When that folder holds no supported media the bundled
 * `assets/ads` folder is used, so a fresh install always has something to show.
 */
class AdRepository(private val context: Context) {

    data class Source(val folder: File?, val fromAssets: Boolean, val items: List<AdItem>)

    /** `/sdcard/Android/data/<pkg>/files/ads` — no storage permission needed. */
    val runtimeFolder: File
        get() = (context.getExternalFilesDir(null) ?: context.filesDir).resolve(FOLDER)

    fun load(): List<AdItem> = resolve().items

    /**
     * Runtime media supplements the bundled set instead of replacing it: a folder with a
     * single video still rotates through the bundled images afterwards, and files with
     * the same name override the bundled one.
     */
    fun resolve(): Source {
        val folder = runtimeFolder
        val runtime = readFolder(folder)
        val bundled = readAssets()

        val merged = runtime + bundled.filterNot { asset ->
            runtime.any { it.name.equals(asset.name, ignoreCase = true) }
        }

        return Source(
            folder = if (runtime.isEmpty()) null else folder,
            fromAssets = runtime.isEmpty(),
            items = order(merged),
        )
    }

    /** Videos play from disk; bundled ones are copied out of the APK first. */
    fun videoFile(path: String, inAssets: Boolean): File? {
        if (!inAssets) return File(path).takeIf { it.isFile }

        val target = File(context.cacheDir, "ad_" + File(path).name)
        if (target.exists() && target.length() > 0L) return target

        return try {
            context.assets.open(path).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            target
        } catch (failure: Exception) {
            null
        }
    }

    /**
     * Copies media picked from the system photo picker into [runtimeFolder], replacing
     * the previous selection. Copies (rather than keeping content:// URIs) so the
     * selection survives a reboot without holding read grants. Returns how many of
     * the (max [MAX_PICKED]) items were imported.
     */
    fun replacePicked(uris: List<Uri>): Int {
        val folder = runtimeFolder.apply { mkdirs() }

        folder.listFiles()
            ?.filter { it.name.startsWith(PICK_PREFIX) }
            ?.forEach { it.delete() }

        var copied = 0
        uris.take(MAX_PICKED).forEachIndexed { index, uri ->
            val extension = extensionFor(context.contentResolver.getType(uri).orEmpty())
                ?: return@forEachIndexed

            val target = File(folder, "$PICK_PREFIX${(index + 1).toString().padStart(2, '0')}.$extension")
            val ok = try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } != null
            } catch (failure: Exception) {
                false
            }
            if (ok) copied++
        }

        return copied
    }

    /** Deletes the imported picks; the rotation falls back to whatever else is there. */
    fun clearPicked(): Int {
        val picks = runtimeFolder.listFiles()
            ?.filter { it.name.startsWith(PICK_PREFIX) }
            ?: return 0

        var removed = 0
        picks.forEach { if (it.delete()) removed++ }
        return removed
    }

    private fun extensionFor(mime: String): String? = when (mime.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/bmp" -> "bmp"
        "video/mp4" -> "mp4"
        "video/quicktime" -> "mov"
        "video/x-matroska" -> "mkv"
        "video/webm" -> "webm"
        "video/3gpp" -> "3gp"
        else -> null
    }

    private fun readFolder(folder: File): List<AdItem> {
        val files = folder.listFiles()?.filter { it.isFile } ?: return emptyList()
        return order(files.map { AdItem(it.name, it.absolutePath, isVideo(it.name), inAssets = false) })
    }

    private fun readAssets(): List<AdItem> {
        val names = try {
            context.assets.list(FOLDER)?.toList() ?: emptyList()
        } catch (failure: Exception) {
            emptyList()
        }
        return order(names.map { AdItem(it, "$FOLDER/$it", isVideo(it), inAssets = true) })
    }

    /** Videos first, then images, each group by file name — same order as the desktop build. */
    private fun order(items: List<AdItem>): List<AdItem> {
        val supported = items.filter { it.isVideo || isImage(it.name) }
        return supported.filter { it.isVideo }.sortedBy { it.name.lowercase() } +
            supported.filterNot { it.isVideo }.sortedBy { it.name.lowercase() }
    }

    private fun isVideo(name: String) = extension(name) in VIDEO_EXTENSIONS

    private fun isImage(name: String) = extension(name) in IMAGE_EXTENSIONS

    private fun extension(name: String) = name.substringAfterLast('.', "").lowercase()

    private companion object {
        const val FOLDER = "ads"
        const val PICK_PREFIX = "pick-"
        const val MAX_PICKED = 10
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp")
        val VIDEO_EXTENSIONS = setOf("mp4", "mov", "m4v", "3gp", "webm", "mkv", "wmv", "avi")
    }
}
