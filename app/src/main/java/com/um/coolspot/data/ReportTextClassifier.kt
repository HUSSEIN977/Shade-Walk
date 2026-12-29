package com.um.coolspot.data

import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** [category] is null when the model isn't sure or the text isn't about a problem we have a type for. */
data class TextSuggestion(val category: ReportCategory?, val confidencePercent: Int)

/**
 * Suggests a report category from what the student typed, on the phone with no internet.
 *
 * The model is a softmax regression over TF-IDF word features, trained by tools/train_report_model.py.
 * [modelJson] is the content of assets/report_model.json.
 */
class ReportTextClassifier(modelJson: String) {

    /** A label without a matching category is the model's "OTHER" class. */
    private val categories: List<ReportCategory?>
    private val threshold: Double
    private val bias: DoubleArray

    /** For each known term: its IDF, followed by one weight per label. */
    private val terms = HashMap<String, DoubleArray>()

    init {
        val json = JSONObject(modelJson)
        val labels = json.getJSONArray("labels")
        categories = List(labels.length()) { i ->
            ReportCategory.entries.firstOrNull { it.name == labels.getString(i) }
        }
        threshold = json.getDouble("threshold")
        val biasJson = json.getJSONArray("bias")
        bias = DoubleArray(biasJson.length()) { biasJson.getDouble(it) }
        val termsJson = json.getJSONObject("terms")
        for (term in termsJson.keys()) {
            val values = termsJson.getJSONArray(term)
            terms[term] = DoubleArray(values.length()) { values.getDouble(it) }
        }
    }

    /** Returns null when there is too little text to judge. */
    fun analyse(text: String): TextSuggestion? {
        if (text.count { it.isLetter() } < MIN_LETTERS) return null
        val known = features(text).mapNotNull { terms[it] }
        if (known.isEmpty()) return TextSuggestion(null, 0)

        val length = sqrt(known.sumOf { it[0] * it[0] })
        val scores = DoubleArray(bias.size) { label ->
            bias[label] + known.sumOf { it[0] / length * it[label + 1] }
        }
        val highest = scores.max()
        val powers = scores.map { exp(it - highest) }
        val best = scores.indices.maxBy { scores[it] }
        val confidence = powers[best] / powers.sum()
        return TextSuggestion(
            category = if (confidence >= threshold) categories[best] else null,
            confidencePercent = (confidence * 100).roundToInt()
        )
    }

    companion object {
        private const val MIN_LETTERS = 3
        private val WORD = Regex("[a-z0-9]+")

        /** Words, word pairs and 3-4 letter pieces. Must stay identical to features() in the training script. */
        fun features(text: String): Set<String> {
            val words = WORD.findAll(text.lowercase().replace("'", "")).map { it.value }.toList()
            val found = HashSet<String>()
            words.forEach { found += "w:$it" }
            words.zipWithNext { a, b -> found += "p:$a $b" }
            for (word in words) {
                val padded = "<$word>"
                for (n in 3..4) padded.windowed(n).forEach { found += "c:$it" }
            }
            return found
        }
    }
}
