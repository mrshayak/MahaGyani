package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val board: String = "CBSE",
    val classLevel: String = "Class 12",
    val medium: String = "en",
    val preferredLang: String = "en",
    val streakDays: Long = 0L,
    val testsCompleted: Long = 0L,
    val totalXp: Long = 0L,
    val squadId: String? = null,
    val badges: List<String> = emptyList(),
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QuestionItem(
    val id: String = "",
    val type: String = "objective", // "objective" | "subjective"
    val questionText: String = "",
    val options: List<String> = emptyList(), // 4 items for objective
    val correctOption: String = "", // "A" | "B" | "C" | "D" (hidden until submit)
    val modelAnswer: String = "",
    val repeatCount: Long = 1L,
    val timestamps: List<String> = emptyList(),
    val mergedSources: List<String> = emptyList(),
    val orderIndex: Long = 0L,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "type" to type,
        "questionText" to questionText,
        "options" to options,
        "correctOption" to correctOption,
        "modelAnswer" to modelAnswer,
        "repeatCount" to repeatCount.coerceAtLeast(1L),
        "timestamps" to timestamps,
        "mergedSources" to mergedSources,
        "orderIndex" to orderIndex,
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): QuestionItem = QuestionItem(
            id = map["id"] as? String ?: "",
            type = map["type"] as? String ?: "objective",
            questionText = map["questionText"] as? String ?: "",
            options = (map["options"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            correctOption = map["correctOption"] as? String ?: "",
            modelAnswer = map["modelAnswer"] as? String ?: "",
            repeatCount = (map["repeatCount"] as? Number)?.toLong()?.coerceAtLeast(1L) ?: 1L,
            timestamps = (map["timestamps"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            mergedSources = (map["mergedSources"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
            orderIndex = (map["orderIndex"] as? Number)?.toLong() ?: 0L,
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CachedTest(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val youtubeVideoId: String? = null,
    val sourceUrls: List<String> = emptyList(),
    val title: String = "",
    val board: String = "CBSE",
    val classLevel: String = "Class 12",
    val subject: String = "General",
    val medium: String = "en",
    val rawCount: Long = 0L,
    val uniqueCount: Long = 0L,
    val duplicatesMergedCount: Long = 0L,
    val objCount: Long = 0L,
    val subjCount: Long = 0L,
    val published: Boolean = false,
    val verified: Boolean = false,
    val pinned: Boolean = false,
    val playsCount: Long = 0L,
    val examPattern: String = "CBSE_12",
    val negativeMarking: Double = 0.0,
    val positiveMarks: Double = 1.0,
    val durationMinutes: Long = 180L,
    val chapter: String? = null,
    val examYear: Long? = null,
    val sourceType: String = "youtube",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val testId: String = "",
    val testTitle: String = "",
    val board: String = "CBSE",
    val squadId: String? = null,
    val attemptNumber: Long = 1L,
    val answers: Map<String, String> = emptyMap(),
    val score: Long = 0L,
    val maxScore: Long = 0L,
    val accuracy: Double = 0.0,
    val timeSeconds: Long = 0L,
    val wrongQuestionIds: List<String> = emptyList(),
    val markedForReviewIds: List<String> = emptyList(),
    val examPattern: String = "CBSE_12",
    val negativeMarks: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val skippedCount: Long = 0L,
    val netScore: Double = 0.0,
    val weekKey: String = "",
    @ServerTimestamp val submittedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Squad(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val maxMembers: Long = 5L,
    val board: String = "CBSE",
    val streakDays: Long = 0L,
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val avgFirstAttemptScore: Double = 0.0,
    val completionRatio: Double = 0.0,
    val weeklyPoints: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SquadMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "member",
    val memberUids: List<String> = emptyList(),
    val firstAttemptScore: Double = 0.0,
    val completedTestsCount: Long = 0L,
    @ServerTimestamp val joinedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SquadNudge(
    @DocumentId val id: String = "",
    val fromUserId: String = "",
    val fromUserName: String = "",
    val toUserId: String = "",
    val message: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val entryType: String = "topper", // "squad" | "topper" | "creator"
    val entityId: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val board: String = "CBSE",
    val weekKey: String = "",
    val points: Double = 0.0,
    val accuracy: Double = 0.0,
    val avgTimeSeconds: Long = 0L,
    val completionRatio: Double = 0.0,
    val publishedTests: Long = 0L,
    val totalPlays: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BroadcastAlert(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val boardFilter: String = "ALL",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val testId: String = "",
    val testTitle: String = "",
    val questionId: String = "",
    val questionText: String = "",
    val kind: String = "bookmark", // "mistake" | "bookmark"
    val subject: String = "General",
    val correctOption: String? = null,
    val modelAnswer: String? = null,
    val repeatCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InboxAlert(
    @DocumentId val id: String = "",
    val kind: String = "jagao", // "jagao" | "broadcast" | "squad" | "badge"
    val title: String = "",
    val body: String = "",
    val fromName: String? = null,
    val squadId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class MergeResult(
    val rawCount: Int,
    val uniqueCount: Int,
    val duplicatesMergedCount: Int,
    val questions: List<QuestionItem>,
)

data class ExtractionProgress(
    val isRunning: Boolean = false,
    val currentChunk: Int = 0,
    val totalChunks: Int = 0,
    val rawFound: Int = 0,
    val uniqueCount: Int = 0,
    val duplicatesMerged: Int = 0,
    val statusMessage: String = "",
    val error: String? = null,
    val cachedHitTest: CachedTest? = null,
    val noCaptionsFound: Boolean = false,
    val activeJobId: String? = null,
    val aiMode: String = "server",
    val quotaRemaining: Int? = null,
)

enum class TestMode { OBJECTIVE_OMR, SUBJECTIVE_FLIP, VVI_REPEATED, MISTAKES_REVENGE }

object ExamConstants {
    val boards = listOf("Bihar Board", "CBSE", "ICSE", "UP Board", "JEE", "NEET", "SSC", "Other")
    val classes = listOf("Class 9", "Class 10", "Class 11", "Class 12", "Dropper", "Competitive")
    val subjects = ExamPatterns.bsebAndCbseSubjects
}
