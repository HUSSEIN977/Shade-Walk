package com.um.coolspot.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Keeps report photos in the app's private storage, resized so they stay small. */
object ReportPhotos {
    private const val LONGEST_SIDE = 1280

    /** Where the camera app writes a new photo before it is saved to a report. */
    fun cameraUri(context: Context): Uri {
        val folder = File(context.cacheDir, "camera").apply { mkdirs() }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", File(folder, "shot.jpg"))
    }

    fun save(context: Context, source: Uri): Pair<File, Bitmap> {
        val bitmap = resize(decode(context, source))
        val folder = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(folder, "${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return file to bitmap
    }

    fun thumbnail(path: String): Bitmap? =
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })

    private fun decode(context: Context, source: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Unlike BitmapFactory, this keeps phone photos the right way up.
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize((max(info.size.width, info.size.height) / LONGEST_SIDE).coerceAtLeast(1))
            }
        }
        val stream = context.contentResolver.openInputStream(source) ?: error("Can't open photo")
        return stream.use { BitmapFactory.decodeStream(it) } ?: error("Can't read photo")
    }

    private fun resize(bitmap: Bitmap): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= LONGEST_SIDE) return bitmap
        val scale = LONGEST_SIDE.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt(), true
        )
    }
}
