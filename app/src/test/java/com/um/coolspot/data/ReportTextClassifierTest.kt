package com.um.coolspot.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReportTextClassifierTest {

    private val classifier = ReportTextClassifier(File("src/main/assets/report_model.json").readText())

    @Test
    fun suggestsTheRightTypeForClearReports() {
        assertEquals(ReportCategory.FAN_BROKEN, classifier.analyse("the fan in the library is not spinning")?.category)
        assertEquals(ReportCategory.AIRCOND_BROKEN, classifier.analyse("aircond rosak")?.category)
        assertEquals(ReportCategory.WATER_COOLER, classifier.analyse("water cooler broken again")?.category)
    }

    @Test
    fun makesNoSuggestionForUnrelatedOrUnknownText() {
        assertNull(classifier.analyse("the wifi is down")?.category)
        assertNull(classifier.analyse("你好你好")?.category)
    }

    @Test
    fun waitsForEnoughText() {
        assertNull(classifier.analyse(""))
        assertNull(classifier.analyse("fa"))
    }

    /** Shown suggestions on the exam set, which the model never trained on. Prints the score for the report. */
    @Test
    fun suggestionsOnExamSetAreMostlyCorrect() {
        val exam = File("../tools/report_text/exam.txt").readLines()
            .filter { "|" in it && !it.startsWith("#") }
            .map { it.substringBefore("|") to it.substringAfter("|") }
        val shown = exam.mapNotNull { (label, text) -> classifier.analyse(text)?.category?.let { label to it.name } }
        val correct = shown.count { (label, suggested) -> label == suggested }
        println("Exam: ${exam.size} sentences, ${shown.size} suggestions, $correct correct")
        assertTrue(correct >= shown.size * 0.8)
    }
}
