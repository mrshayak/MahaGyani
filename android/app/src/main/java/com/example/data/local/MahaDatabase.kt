package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "offline_tests")
data class OfflineTestEntity(
    @PrimaryKey val id: String,
    val title: String,
    val board: String,
    val classLevel: String,
    val subject: String,
    val medium: String,
    val examPattern: String,
    val youtubeVideoId: String?,
    val uniqueCount: Int,
    val savedAtMs: Long,
)

@Entity(tableName = "offline_questions", primaryKeys = ["testId", "questionId"])
data class OfflineQuestionEntity(
    val testId: String,
    val questionId: String,
    val type: String,
    val questionText: String,
    val optionsJson: String,
    val correctOption: String,
    val modelAnswer: String,
    val repeatCount: Long,
    val timestampsJson: String,
    val mergedSourcesJson: String,
    val orderIndex: Long,
)

@Entity(tableName = "omr_drafts")
data class OmrDraftEntity(
    @PrimaryKey val testId: String,
    val mode: String,
    val examPattern: String,
    val answersJson: String,
    val markedForReviewJson: String,
    val currentIndex: Int,
    val elapsedSeconds: Int,
    val updatedAtMs: Long,
)

@Entity(tableName = "flashcard_schedule")
data class FlashcardEntity(
    @PrimaryKey val bookmarkId: String,
    val easeFactor: Double,
    val intervalDays: Int,
    val repetitions: Int,
    val nextReviewEpochMs: Long,
)

@Dao
interface MahaDao {
    // Offline Tests
    @Query("SELECT * FROM offline_tests ORDER BY savedAtMs DESC")
    fun observeOfflineTests(): Flow<List<OfflineTestEntity>>

    @Query("SELECT id FROM offline_tests")
    fun observeOfflineTestIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflineTest(test: OfflineTestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflineQuestions(questions: List<OfflineQuestionEntity>)

    @Query("SELECT * FROM offline_questions WHERE testId = :testId ORDER BY orderIndex ASC")
    suspend fun getOfflineQuestions(testId: String): List<OfflineQuestionEntity>

    @Query("DELETE FROM offline_tests WHERE id = :testId")
    suspend fun deleteOfflineTest(testId: String)

    @Query("DELETE FROM offline_questions WHERE testId = :testId")
    suspend fun deleteOfflineQuestions(testId: String)

    // OMR Auto-Save & Resume
    @Query("SELECT * FROM omr_drafts WHERE testId = :testId LIMIT 1")
    suspend fun getOmrDraft(testId: String): OmrDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveOmrDraft(draft: OmrDraftEntity)

    @Query("DELETE FROM omr_drafts WHERE testId = :testId")
    suspend fun deleteOmrDraft(testId: String)

    // Spaced Repetition Flashcards (SM-2)
    @Query("SELECT * FROM flashcard_schedule")
    fun observeFlashcards(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcard_schedule WHERE bookmarkId = :id LIMIT 1")
    suspend fun getFlashcard(id: String): FlashcardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlashcard(card: FlashcardEntity)
}

@Database(
    entities = [
        OfflineTestEntity::class,
        OfflineQuestionEntity::class,
        OmrDraftEntity::class,
        FlashcardEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MahaDatabase : RoomDatabase() {
    abstract fun dao(): MahaDao

    companion object {
        @Volatile
        private var instance: MahaDatabase? = null

        fun getInstance(context: Context): MahaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MahaDatabase::class.java,
                    "mahagyani_offline.db",
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
