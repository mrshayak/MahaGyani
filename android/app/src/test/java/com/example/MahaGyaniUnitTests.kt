package com.example

import com.example.core.Sm2Scheduler
import com.example.core.Sm2State
import com.example.core.YouTubeUtils
import com.example.data.ExamPatterns
import com.example.data.QuestionItem
import com.example.data.SmartDuplicateMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MahaGyaniUnitTests {

    @Test
    fun merger_preservesDevanagariMatrasAndMergesPrefixes() {
        val norm = SmartDuplicateMerger.normalize("प्रश्न 5: विद्युत आवेश का SI मात्रक क्या है?")
        assertEquals("विद्युत आवेश का si मात्रक क्या है", norm)

        val merged = SmartDuplicateMerger.merge(
            listOf(
                QuestionItem(id = "h1", type = "objective", questionText = "प्रश्न 1: प्रकाश के परावर्तन के कितने नियम होते हैं?", options = listOf("एक", "दो", "तीन", "चार"), correctOption = "B", timestamps = listOf("02:15"), mergedSources = listOf("bseb10")),
                QuestionItem(id = "h2", type = "objective", questionText = "12. प्रकाश के परावर्तन के कितने नियम होते हैं", options = listOf("एक", "दो", "तीन", "चार"), correctOption = "B", timestamps = listOf("1:10:00"), mergedSources = listOf("bseb10")),
            )
        )
        assertEquals(1, merged.uniqueCount)
        assertEquals(1, merged.duplicatesMergedCount)
        assertEquals(2L, merged.questions.first().repeatCount)
        assertEquals(listOf("02:15", "1:10:00"), merged.questions.first().timestamps)
    }

    @Test
    fun merger_doesNotCollapseNumericallyDistinctQuestions() {
        val merged = SmartDuplicateMerger.merge(
            listOf(
                QuestionItem(id = "n1", type = "objective", questionText = "Find force acting on a 2 kg mass accelerating at 5 m/s2", options = listOf("10 N", "20 N", "5 N", "2 N"), correctOption = "A"),
                QuestionItem(id = "n2", type = "objective", questionText = "Find force acting on a 4 kg mass accelerating at 5 m/s2", options = listOf("10 N", "20 N", "5 N", "2 N"), correctOption = "B"),
            )
        )
        assertEquals(2, merged.uniqueCount)
    }

    @Test
    fun youtubeUtils_extractsIdsAndBuildsTimestampUrl() {
        assertEquals("dQw4w9WgXcQ", YouTubeUtils.extractVideoId("https://www.youtube.com/live/dQw4w9WgXcQ?si=xyz"))
        assertEquals("dQw4w9WgXcQ", YouTubeUtils.extractVideoId("https://youtu.be/dQw4w9WgXcQ?t=45"))
        assertNull(YouTubeUtils.extractVideoId("https://example.com/not-youtube"))

        val url = YouTubeUtils.buildTimestampWatchUrl("dQw4w9WgXcQ", "1:02:05")
        assertNotNull(url)
        assertEquals("https://youtu.be/dQw4w9WgXcQ?t=3725", url)
    }

    @Test
    fun examPatterns_computesBsebAndJeeScoresCorrectly() {
        val questions = listOf(
            QuestionItem(id = "q1", type = "objective", questionText = "Q1", correctOption = "A"),
            QuestionItem(id = "q2", type = "objective", questionText = "Q2", correctOption = "B"),
            QuestionItem(id = "q3", type = "objective", questionText = "Q3", correctOption = "C"),
            QuestionItem(id = "q4", type = "objective", questionText = "Q4", correctOption = "D"),
        )
        val answers = mapOf("q1" to "A", "q2" to "A", "q3" to "C") // 2 right, 1 wrong, 1 skipped

        val bseb = ExamPatterns.computeScore(questions, answers, ExamPatterns.BSEB_12)
        assertEquals(2.0, bseb.netScore, 0.01)
        assertEquals(0.0, bseb.negativeMarksDeducted, 0.01)
        assertEquals(50.0, bseb.accuracyPercent, 0.01)

        val jee = ExamPatterns.computeScore(questions, answers, ExamPatterns.JEE_MAIN)
        assertEquals(7.0, jee.netScore, 0.01) // 2*4 - 1*1 = 7
        assertEquals(1.0, jee.negativeMarksDeducted, 0.01)
        assertEquals(16.0, jee.maxScore, 0.01)

        val ssc = ExamPatterns.computeScore(questions, answers, ExamPatterns.SSC)
        assertEquals(3.5, ssc.netScore, 0.01) // 2*2 - 1*0.5 = 3.5
    }

    @Test
    fun sm2Scheduler_progressesIntervalsAndResetsOnAgain() {
        val s0 = Sm2State()
        val s1 = Sm2Scheduler.review(s0, quality = 4, nowMs = 0L)
        assertEquals(1, s1.intervalDays)
        assertEquals(1, s1.repetitions)

        val s2 = Sm2Scheduler.review(s1, quality = 4, nowMs = 0L)
        assertEquals(6, s2.intervalDays)
        assertEquals(2, s2.repetitions)

        val reset = Sm2Scheduler.review(s2, quality = 1, nowMs = 0L)
        assertEquals(0, reset.repetitions)
        assertEquals(1, reset.intervalDays)
        assertTrue(reset.easeFactor >= 1.3)
    }
}
