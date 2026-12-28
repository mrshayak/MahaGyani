package com.example.data

import kotlin.math.roundToInt

data class ExamPattern(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val board: String,
    val classLevel: String,
    val positiveMarks: Double,
    val negativeMarking: Double,
    val durationMinutes: Int,
    val badgeNoteEn: String,
    val badgeNoteHi: String,
) {
    val markingLabel: String
        get() = if (negativeMarking == 0.0) {
            "+${trimNum(positiveMarks)} / 0"
        } else {
            "+${trimNum(positiveMarks)} / -${trimNum(negativeMarking)}"
        }

    private fun trimNum(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
}

data class ScoreBreakdown(
    val correctCount: Int,
    val wrongCount: Int,
    val skippedCount: Int,
    val positiveMarksEarned: Double,
    val negativeMarksDeducted: Double,
    val netScore: Double,
    val maxScore: Double,
    val accuracyPercent: Double,
)

object ExamPatterns {
    val BSEB_10 = ExamPattern(
        id = "BSEB_10",
        labelEn = "BSEB 10th (Matric)",
        labelHi = "बिहार बोर्ड 10वीं (मैट्रिक)",
        board = "Bihar Board",
        classLevel = "Class 10",
        positiveMarks = 1.0,
        negativeMarking = 0.0,
        durationMinutes = 150,
        badgeNoteEn = "50% OMR rule • No negative marking",
        badgeNoteHi = "50% OMR नियम • कोई नेगेटिव मार्किंग नहीं",
    )
    val BSEB_12 = ExamPattern(
        id = "BSEB_12",
        labelEn = "BSEB 12th (Inter)",
        labelHi = "बिहार बोर्ड 12वीं (इंटर)",
        board = "Bihar Board",
        classLevel = "Class 12",
        positiveMarks = 1.0,
        negativeMarking = 0.0,
        durationMinutes = 180,
        badgeNoteEn = "50% OMR rule • No negative marking",
        badgeNoteHi = "50% OMR नियम • कोई नेगेटिव मार्किंग नहीं",
    )
    val CBSE_10 = ExamPattern(
        id = "CBSE_10",
        labelEn = "CBSE 10th Board",
        labelHi = "CBSE कक्षा 10 बोर्ड",
        board = "CBSE",
        classLevel = "Class 10",
        positiveMarks = 1.0,
        negativeMarking = 0.0,
        durationMinutes = 180,
        badgeNoteEn = "Board blueprint • No negative marking",
        badgeNoteHi = "बोर्ड पैटर्न • कोई नेगेटिव मार्किंग नहीं",
    )
    val CBSE_12 = ExamPattern(
        id = "CBSE_12",
        labelEn = "CBSE 12th Board",
        labelHi = "CBSE कक्षा 12 बोर्ड",
        board = "CBSE",
        classLevel = "Class 12",
        positiveMarks = 1.0,
        negativeMarking = 0.0,
        durationMinutes = 180,
        badgeNoteEn = "Board blueprint • No negative marking",
        badgeNoteHi = "बोर्ड पैटर्न • कोई नेगेटिव मार्किंग नहीं",
    )
    val JEE_MAIN = ExamPattern(
        id = "JEE_MAIN",
        labelEn = "JEE Main",
        labelHi = "JEE Main",
        board = "JEE",
        classLevel = "Competitive",
        positiveMarks = 4.0,
        negativeMarking = 1.0,
        durationMinutes = 180,
        badgeNoteEn = "+4 correct, -1 wrong",
        badgeNoteHi = "+4 सही, -1 गलत",
    )
    val NEET_UG = ExamPattern(
        id = "NEET_UG",
        labelEn = "NEET UG",
        labelHi = "NEET UG",
        board = "NEET",
        classLevel = "Competitive",
        positiveMarks = 4.0,
        negativeMarking = 1.0,
        durationMinutes = 200,
        badgeNoteEn = "+4 correct, -1 wrong",
        badgeNoteHi = "+4 सही, -1 गलत",
    )
    val SSC = ExamPattern(
        id = "SSC",
        labelEn = "SSC CGL / CHSL",
        labelHi = "SSC CGL / CHSL",
        board = "SSC",
        classLevel = "Competitive",
        positiveMarks = 2.0,
        negativeMarking = 0.5,
        durationMinutes = 60,
        badgeNoteEn = "+2 correct, -0.5 wrong",
        badgeNoteHi = "+2 सही, -0.5 गलत",
    )

    val all: List<ExamPattern> = listOf(BSEB_10, BSEB_12, CBSE_10, CBSE_12, JEE_MAIN, NEET_UG, SSC)

    fun byId(id: String?): ExamPattern =
        all.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CBSE_12

    fun inferFromBoardClass(board: String, classLevel: String): ExamPattern = when {
        board.contains("Bihar", ignoreCase = true) && classLevel.contains("10") -> BSEB_10
        board.contains("Bihar", ignoreCase = true) -> BSEB_12
        board.equals("CBSE", ignoreCase = true) && classLevel.contains("10") -> CBSE_10
        board.equals("CBSE", ignoreCase = true) -> CBSE_12
        board.equals("JEE", ignoreCase = true) -> JEE_MAIN
        board.equals("NEET", ignoreCase = true) -> NEET_UG
        board.equals("SSC", ignoreCase = true) -> SSC
        else -> CBSE_12
    }

    fun computeScore(
        questions: List<QuestionItem>,
        answers: Map<String, String>,
        pattern: ExamPattern,
    ): ScoreBreakdown {
        val gradable = questions.filter { it.type == "objective" && it.correctOption.isNotBlank() }
        var correct = 0
        var wrong = 0
        var skipped = 0

        for (q in gradable) {
            val picked = answers[q.id]?.trim()?.uppercase().orEmpty()
            when {
                picked.isEmpty() -> skipped++
                picked == q.correctOption.trim().uppercase() -> correct++
                else -> wrong++
            }
        }

        val earned = correct * pattern.positiveMarks
        val deducted = wrong * pattern.negativeMarking
        val net = earned - deducted
        val maxScore = gradable.size * pattern.positiveMarks
        val accuracy = if (gradable.isEmpty()) 0.0 else (correct.toDouble() / gradable.size.toDouble()) * 100.0

        return ScoreBreakdown(
            correctCount = correct,
            wrongCount = wrong,
            skippedCount = skipped,
            positiveMarksEarned = ((earned * 100).roundToInt()) / 100.0,
            negativeMarksDeducted = ((deducted * 100).roundToInt()) / 100.0,
            netScore = ((net * 100).roundToInt()) / 100.0,
            maxScore = ((maxScore * 100).roundToInt()) / 100.0,
            accuracyPercent = ((accuracy * 10).roundToInt()) / 10.0,
        )
    }

    val bsebAndCbseSubjects: List<String> = listOf(
        "Physics",
        "Chemistry",
        "Biology",
        "Maths",
        "Science",
        "Social Science",
        "History",
        "Geography",
        "Political Science",
        "Economics",
        "Hindi",
        "English",
        "Sanskrit",
        "General",
    )
}
