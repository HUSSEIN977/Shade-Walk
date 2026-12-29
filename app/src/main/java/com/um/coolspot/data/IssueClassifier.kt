package com.um.coolspot.data

import android.content.Context
import android.graphics.Bitmap
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** What the photo model can recognise. [key] matches the label names written by the training notebook. */
enum class PhotoObject(val key: String, val label: String, val problems: List<ReportCategory>) {
    FAN("fan", "a fan", listOf(ReportCategory.FAN_BROKEN)),
    AIRCON("aircon", "an air conditioner", listOf(ReportCategory.AIRCOND_BROKEN, ReportCategory.AIRCOND_LEAKING)),
    WATER_COOLER("water_cooler", "a water cooler", listOf(ReportCategory.WATER_COOLER)),
    COVERED_WALKWAY("covered_walkway", "a covered walkway", listOf(ReportCategory.WALKWAY_SHADE_DAMAGED)),
    OPEN_PATH("open_path", "a path with no roof", listOf(ReportCategory.NO_SHADE)),
    LEAK("leak", "a leak or puddle", listOf(ReportCategory.ROOF_LEAK, ReportCategory.AIRCOND_LEAKING)),
    OTHER("other", "something else", emptyList())
}

/** [category] is null when the model isn't sure or sees nothing we have a report type for. */
data class PhotoSuggestion(
    val category: ReportCategory?,
    val seen: PhotoObject,
    val confidencePercent: Int,
    /** Other problems the photo could show, most likely first. */
    val alternatives: List<ReportCategory> = emptyList()
)

/** A runner-up object needs at least this probability before its problem is offered. */
private const val MIN_ALTERNATIVE = 0.15f

/** Turns the model's probabilities into a report suggestion. */
fun suggestFrom(probabilities: FloatArray, objects: List<PhotoObject>, threshold: Float): PhotoSuggestion {
    val ranked = objects.indices.sortedByDescending { probabilities[it] }
    val best = ranked.first()
    val seen = objects[best]
    val category = if (probabilities[best] >= threshold) seen.problems.firstOrNull() else null
    val alternatives = ranked
        .filter { it == best || probabilities[it] >= MIN_ALTERNATIVE }
        .flatMap { objects[it].problems }
        .distinct()
        .filter { it != category }
        .take(2)
    return PhotoSuggestion(category, seen, (probabilities[best] * 100).roundToInt(), alternatives)
}

/**
 * Suggests a report category from a photo, on the phone with no internet.
 *
 * The model (MobileNetV3, trained by tools/shadewalk_photo_model.ipynb) recognises which object is in
 * the photo. It can't tell whether that object is broken, so the student always confirms the problem.
 */
class IssueClassifier(private val context: Context) {

    private class Model(
        val interpreter: Interpreter,
        val objects: List<PhotoObject>,
        val size: Int,
        val threshold: Float
    )

    private val model: Model? by lazy { load() }

    /** Returns null when no trained model is bundled in assets. Call off the main thread. */
    @Synchronized
    fun analyse(bitmap: Bitmap): PhotoSuggestion? {
        val model = model ?: return null
        val output = arrayOf(FloatArray(model.objects.size))
        model.interpreter.run(pixels(bitmap, model.size), output)
        return suggestFrom(output[0], model.objects, model.threshold)
    }

    private fun load(): Model? {
        val settings = try {
            JSONObject(context.assets.open("issue_model.json").bufferedReader().use { it.readText() })
        } catch (e: FileNotFoundException) {
            return null
        }
        val labels = settings.getJSONArray("labels")
        val objects = (0 until labels.length()).map { i ->
            PhotoObject.entries.first { it.key == labels.getString(i) }
        }
        val bytes = context.assets.open("issue_model.tflite").use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buffer.put(bytes)
        buffer.rewind()
        return Model(
            Interpreter(buffer), objects, settings.getInt("size"), settings.getDouble("threshold").toFloat()
        )
    }

    /** RGB values from 0 to 255, stretched to a square: the same input the model was trained on. */
    private fun pixels(bitmap: Bitmap, size: Int): ByteBuffer {
        val scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
        val colours = IntArray(size * size)
        scaled.getPixels(colours, 0, size, 0, 0, size, size)
        val input = ByteBuffer.allocateDirect(size * size * 3 * 4).order(ByteOrder.nativeOrder())
        for (colour in colours) {
            input.putFloat((colour shr 16 and 0xFF).toFloat())
            input.putFloat((colour shr 8 and 0xFF).toFloat())
            input.putFloat((colour and 0xFF).toFloat())
        }
        input.rewind()
        return input
    }
}
