package es.brisa

import android.content.ContentResolver
import android.content.ContentUris
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as C
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

enum class Choice {
    KEEP,
    PROTECT,
    MARK,
}

data class Media(
    val uri: String,
    val folder: String,
    val name: String,
    val bytes: Long,
    val date: Long,
    val duration: Long,
    val video: Boolean,
    val favorite: Boolean,
    val generation: Long,
) {
    val key = "$uri:$generation:$bytes:$date"
    val bigVideo
        get() = video && bytes >= 100_000_000

    val download
        get() =
            listOf("whatsapp", "telegram", "download", "descargas").any {
                folder.contains(it, true)
            }

    fun capture(days: Int, now: Long) =
        !video &&
            date > 0 &&
            date < now - days * 86400000L &&
            listOf("screenshot", "captura", "screen_shot").any {
                (folder + name).contains(it, true)
            }

    fun eligible(choice: Choice?, excluded: Set<String>, protect: Boolean) =
        choice == null && folder !in excluded && !(protect && favorite)
}

fun gesture(x: Float, y: Float, threshold: Float): Choice? =
    when {
        -y > threshold && -y > abs(x) -> Choice.PROTECT
        abs(x) <= threshold || abs(x) < abs(y) -> null
        x > 0 -> Choice.KEEP
        else -> Choice.MARK
    }

fun scan(resolver: ContentResolver, images: Boolean, videos: Boolean): List<Media> {
    val result = mutableListOf<Media>()
    val columns =
        arrayOf(
            C._ID,
            C.RELATIVE_PATH,
            C.DISPLAY_NAME,
            C.SIZE,
            C.DATE_TAKEN,
            C.DATE_ADDED,
            C.DURATION,
            C.IS_FAVORITE,
            C.GENERATION_MODIFIED,
            C.VOLUME_NAME,
        )
    for (video in listOf(false, true)) {
        if (if (video) !videos else !images) continue
        fun collection(volume: String) =
            if (video) MediaStore.Video.Media.getContentUri(volume)
            else MediaStore.Images.Media.getContentUri(volume)
        requireNotNull(
                resolver.query(
                    collection("external"),
                    columns,
                    "is_trashed=0 AND is_pending=0",
                    null,
                    null,
                )
            )
            .use { cursor ->
                while (cursor.moveToNext()) {
                    val uri =
                        ContentUris.withAppendedId(
                            collection(cursor.getString(9)),
                            cursor.getLong(0),
                        )
                    result +=
                        Media(
                            uri.toString(),
                            cursor.getString(1)?.trimEnd('/') ?: "Otros",
                            cursor.getString(2).orEmpty(),
                            cursor.getLong(3),
                            cursor.getLong(4).takeIf { it > 0 } ?: cursor.getLong(5) * 1000,
                            cursor.getLong(6),
                            video,
                            cursor.getInt(7) == 1,
                            cursor.getLong(8),
                        )
                }
            }
    }
    return result.sortedByDescending { it.date }
}

val spanish = Locale("es", "ES")

fun Long.sizeLabel() =
    when {
        this >= 1_000_000_000 -> String.format(spanish, "%.2f GB", this / 1e9)
        this >= 1_000_000 -> String.format(spanish, "%.1f MB", this / 1e6)
        else -> "${this/1000} kB"
    }

fun List<Media>.total() = sumOf { it.bytes }.sizeLabel()

fun Media.info() =
    SimpleDateFormat("d MMM yyyy", spanish).format(java.util.Date(date)) +
        "   ·   ${bytes.sizeLabel()}" +
        if (video) "   ·   %d:%02d".format(duration / 60000, duration / 1000 % 60) else ""
