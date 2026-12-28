package com.example.data

import com.example.core.OperationType
import com.example.core.YouTubeUtils
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val QUESTIONS_PER_CHUNK = 40

class MahaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    // --- 1. User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }

    suspend fun saveUserProfile(
        displayName: String,
        board: String,
        classLevel: String,
        medium: String,
        preferredLang: String,
        photoUrl: String? = null,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName.trim().take(60).ifEmpty { "Student" },
                    "board" to board,
                    "classLevel" to classLevel,
                    "medium" to medium,
                    "preferredLang" to preferredLang,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!photoUrl.isNullOrBlank()) updates["photoUrl"] = photoUrl.take(500)
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to displayName.trim().take(60).ifEmpty { "Student" },
                    "board" to board,
                    "classLevel" to classLevel,
                    "medium" to medium,
                    "preferredLang" to preferredLang,
                    "streakDays" to 1L,
                    "testsCompleted" to 0L,
                    "totalXp" to 0L,
                    "badges" to listOf("Marathon Starter"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!photoUrl.isNullOrBlank()) payload["photoUrl"] = photoUrl.take(500)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLang(lang: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("users").document(uid).update(
                mapOf("preferredLang" to lang, "updatedAt" to FieldValue.serverTimestamp()),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- 2. Cached Tests & Unlimited Chunked Questions ---
    fun observePublishedTests(): Flow<List<CachedTest>> =
        db.collection("cached_tests")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(CachedTest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<CachedTest> { it.pinned }.thenByDescending { it.playsCount })
            }

    fun observeMyTests(userId: String): Flow<List<CachedTest>> =
        db.collection("cached_tests")
            .whereEqualTo("creatorId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CachedTest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun checkDuplicateVideoCache(youtubeUrlOrId: String): CachedTest? {
        val videoId = YouTubeUtils.extractVideoId(youtubeUrlOrId) ?: return null
        return try {
            val snap = db.collection("cached_tests").document(videoId).get().await()
            if (snap.exists()) {
                snap.toObject(CachedTest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Non-owner unpublished doc may throw PERMISSION_DENIED — treat as cache miss
            null
        }
    }

    suspend fun saveCachedTest(
        title: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        sourceUrls: List<String>,
        youtubeVideoId: String?,
        mergeResult: MergeResult,
        creatorName: String,
        publishNow: Boolean,
        examPattern: String = ExamPatterns.inferFromBoardClass(board, classLevel).id,
        sourceType: String = "youtube",
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanVid = youtubeVideoId?.takeIf { it.matches(Regex("^[A-Za-z0-9_-]{11}$")) }
        val testId = cleanVid ?: "test_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "cached_tests/$testId"
        return try {
            val normalizedUrls = sourceUrls.map { YouTubeUtils.normalizeUrl(it) }.filter { it.isNotBlank() }.take(15)
            val objCount = mergeResult.questions.count { it.type == "objective" }.toLong()
            val subjCount = mergeResult.questions.count { it.type == "subjective" }.toLong()
            val pattern = ExamPatterns.byId(examPattern)

            val payload = mutableMapOf<String, Any>(
                "creatorId" to uid,
                "creatorName" to creatorName.trim().take(60).ifEmpty { "Student" },
                "sourceUrls" to normalizedUrls,
                "title" to title.trim().take(180).ifEmpty { "Untitled Marathon" },
                "board" to board,
                "classLevel" to classLevel,
                "subject" to subject,
                "medium" to medium,
                "rawCount" to mergeResult.rawCount.toLong(),
                "uniqueCount" to mergeResult.uniqueCount.toLong(),
                "duplicatesMergedCount" to mergeResult.duplicatesMergedCount.toLong(),
                "objCount" to objCount,
                "subjCount" to subjCount,
                "published" to publishNow,
                "verified" to false,
                "pinned" to false,
                "playsCount" to 0L,
                "examPattern" to pattern.id,
                "negativeMarking" to pattern.negativeMarking,
                "positiveMarks" to pattern.positiveMarks,
                "durationMinutes" to pattern.durationMinutes.toLong(),
                "sourceType" to sourceType,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!cleanVid.isNullOrBlank()) payload["youtubeVideoId"] = cleanVid

            val batch = db.batch()
            val testRef = db.collection("cached_tests").document(testId)
            batch.set(testRef, payload)

            val chunks = mergeResult.questions.chunked(QUESTIONS_PER_CHUNK)
            chunks.forEachIndexed { idx, chunkItems ->
                val chunkRef = testRef.collection("chunks").document("chunk_$idx")
                batch.set(
                    chunkRef,
                    mapOf(
                        "creatorId" to uid,
                        "published" to publishNow,
                        "chunkIndex" to idx.toLong(),
                        "questions" to chunkItems.map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()

            if (publishNow) {
                updateCreatorLeaderboardEntry(uid, creatorName, board)
            }
            Result.success(testId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePublishTest(test: CachedTest, publish: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val testRef = db.collection("cached_tests").document(test.id)
            val chunksSnap = testRef.collection("chunks")
                .whereEqualTo("creatorId", uid)
                .get()
                .await()
            val batch = db.batch()
            batch.update(testRef, mapOf("published" to publish, "updatedAt" to FieldValue.serverTimestamp()))
            chunksSnap.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("published" to publish, "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "cached_tests/${test.id}")
            Result.failure(e)
        }
    }

    suspend fun loadTestQuestions(test: CachedTest): Result<List<QuestionItem>> {
        val path = "cached_tests/${test.id}/chunks"
        return try {
            val query = if (test.published) {
                db.collection("cached_tests").document(test.id).collection("chunks")
                    .whereEqualTo("published", true)
            } else {
                val uid = requireUserId()
                db.collection("cached_tests").document(test.id).collection("chunks")
                    .whereEqualTo("creatorId", uid)
            }
            val snap = query.get().await()
            val all = mutableListOf<QuestionItem>()
            snap.documents
                .sortedBy { it.getLong("chunkIndex") ?: 0L }
                .forEach { doc ->
                    @Suppress("UNCHECKED_CAST")
                    val list = doc.get("questions") as? List<Map<String, Any?>> ?: emptyList()
                    list.forEach { all.add(QuestionItem.fromMap(it)) }
                }
            Result.success(all.sortedBy { it.orderIndex })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun incrementTestPlays(testId: String): Result<Unit> = try {
        db.collection("cached_tests").document(testId).update(
            mapOf("playsCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp()),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "cached_tests/$testId")
        Result.failure(e)
    }

    // --- 3. Attempts & First-Attempt-Only Leaderboard ---
    fun observeMyAttempts(userId: String): Flow<List<TestAttempt>> =
        db.collection("test_attempts")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(TestAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.submittedAt?.seconds ?: 0L }
            }

    suspend fun submitAttempt(
        profile: UserProfile,
        test: CachedTest,
        answers: Map<String, String>,
        questions: List<QuestionItem>,
        timeSeconds: Int,
        isRevengeMode: Boolean,
        markedForReviewIds: List<String> = emptyList(),
    ): Result<TestAttempt> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val prevAttempts = db.collection("test_attempts")
                .whereEqualTo("userId", uid)
                .whereEqualTo("testId", test.id)
                .get()
                .await()
            val attemptNumber = (prevAttempts.size() + 1).toLong()

            val pattern = ExamPatterns.byId(test.examPattern)
            val breakdown = ExamPatterns.computeScore(questions, answers, pattern)
            val objQuestions = questions.filter { it.type == "objective" }
            val wrongIds = objQuestions.filter { q ->
                val chosen = answers[q.id]?.uppercase().orEmpty()
                chosen.isBlank() || chosen != q.correctOption.uppercase()
            }.map { it.id }

            val correctCount = breakdown.correctCount.toLong()
            val maxScore = objQuestions.size.toLong().coerceAtLeast(1L)
            val accuracy = breakdown.accuracyPercent.coerceIn(0.0, 100.0)
            val weekKey = YouTubeUtils.currentWeekKey()
            val attemptId = "att_${UUID.randomUUID().toString().replace("-", "").take(16)}"

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "userName" to profile.displayName.ifBlank { "Student" },
                "testId" to test.id,
                "testTitle" to test.title.take(180),
                "board" to test.board,
                "attemptNumber" to attemptNumber,
                "answers" to answers,
                "score" to correctCount,
                "maxScore" to maxScore,
                "accuracy" to accuracy,
                "timeSeconds" to timeSeconds.toLong().coerceAtLeast(1L),
                "wrongQuestionIds" to wrongIds.take(2000),
                "markedForReviewIds" to markedForReviewIds.take(2000),
                "examPattern" to pattern.id,
                "negativeMarks" to breakdown.negativeMarksDeducted,
                "correctCount" to breakdown.correctCount.toLong(),
                "wrongCount" to breakdown.wrongCount.toLong(),
                "skippedCount" to breakdown.skippedCount.toLong(),
                "netScore" to breakdown.netScore,
                "weekKey" to weekKey,
                "submittedAt" to FieldValue.serverTimestamp(),
            )
            profile.squadId?.takeIf { it.isNotBlank() }?.let { payload["squadId"] = it }

            db.collection("test_attempts").document(attemptId).set(payload).await()

            // Increment plays & profile stats
            if (test.published) {
                incrementTestPlays(test.id)
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "testsCompleted" to FieldValue.increment(1),
                    "totalXp" to FieldValue.increment(correctCount * 10L + 20L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()

            // Save wrong questions automatically to Revision Bank as "mistake"
            val mistakeBatch = db.batch()
            questions.filter { it.id in wrongIds }.take(40).forEach { q ->
                val bId = "m_${test.id}_${q.id}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
                val bRef = db.collection("users").document(uid).collection("bookmarks").document(bId)
                mistakeBatch.set(
                    bRef,
                    mapOf(
                        "testId" to test.id,
                        "testTitle" to test.title.take(180),
                        "questionId" to q.id,
                        "questionText" to q.questionText.take(2000),
                        "kind" to "mistake",
                        "subject" to test.subject.take(60),
                        "correctOption" to q.correctOption.take(10),
                        "modelAnswer" to q.modelAnswer.take(4000),
                        "repeatCount" to q.repeatCount.coerceAtLeast(1L),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            if (wrongIds.isNotEmpty()) mistakeBatch.commit().await()

            // Only attemptNumber == 1 counts toward Weekly Leaderboard (anti-farming invariant!)
            if (attemptNumber == 1L && !isRevengeMode) {
                updateTopperLeaderboardEntry(
                    userId = uid,
                    displayName = profile.displayName.ifBlank { "Student" },
                    board = profile.board,
                    accuracy = accuracy,
                    timeSeconds = timeSeconds.toLong(),
                )
                profile.squadId?.takeIf { it.isNotBlank() }?.let { sqId ->
                    updateSquadScoreAfterAttempt(sqId, uid, accuracy)
                }
            }

            Result.success(
                TestAttempt(
                    id = attemptId,
                    userId = uid,
                    userName = profile.displayName,
                    testId = test.id,
                    testTitle = test.title,
                    board = test.board,
                    squadId = profile.squadId,
                    attemptNumber = attemptNumber,
                    answers = answers,
                    score = correctCount,
                    maxScore = maxScore,
                    accuracy = accuracy,
                    timeSeconds = timeSeconds.toLong(),
                    wrongQuestionIds = wrongIds,
                    markedForReviewIds = markedForReviewIds,
                    examPattern = pattern.id,
                    negativeMarks = breakdown.negativeMarksDeducted,
                    correctCount = breakdown.correctCount.toLong(),
                    wrongCount = breakdown.wrongCount.toLong(),
                    skippedCount = breakdown.skippedCount.toLong(),
                    netScore = breakdown.netScore,
                    weekKey = weekKey,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "test_attempts")
            Result.failure(e)
        }
    }

    // --- 4. Revision Bank (Mistakes & Bookmarks) ---
    fun observeBookmarks(userId: String): Flow<List<BookmarkItem>> =
        db.collection("users").document(userId).collection("bookmarks")
            .snapshots()
            .map { snap ->
                snap.toObjects(BookmarkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun toggleBookmark(test: CachedTest, q: QuestionItem): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val bId = "b_${test.id}_${q.id}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
        return try {
            val ref = db.collection("users").document(uid).collection("bookmarks").document(bId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "testId" to test.id,
                        "testTitle" to test.title.take(180),
                        "questionId" to q.id,
                        "questionText" to q.questionText.take(2000),
                        "kind" to "bookmark",
                        "subject" to test.subject.take(60),
                        "correctOption" to q.correctOption.take(10),
                        "modelAnswer" to q.modelAnswer.take(4000),
                        "repeatCount" to q.repeatCount.coerceAtLeast(1L),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/bookmarks/$bId")
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(bookmarkId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("users").document(uid).collection("bookmarks").document(bookmarkId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/bookmarks/$bookmarkId")
            Result.failure(e)
        }
    }

    // --- 5. Squads & Jagao Nudges ---
    fun observeMySquads(userId: String): Flow<List<Squad>> =
        db.collection("squads")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Squad::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeSquadMembers(squadId: String, currentUserId: String): Flow<List<SquadMember>> =
        db.collection("squads").document(squadId).collection("members")
            .whereArrayContains("memberUids", currentUserId)
            .snapshots()
            .map { snap ->
                snap.toObjects(SquadMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.firstAttemptScore }
            }

    fun observeSquadNudges(squadId: String, currentUserId: String): Flow<List<SquadNudge>> =
        db.collection("squads").document(squadId).collection("nudges")
            .whereArrayContains("memberUids", currentUserId)
            .snapshots()
            .map { snap ->
                snap.toObjects(SquadNudge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun createSquad(profile: UserProfile, name: String, maxMembers: Int, board: String): Result<Squad> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val clampedMax = if (maxMembers == 4) 4L else 5L
        val inviteCode = YouTubeUtils.generateInviteCode()
        val squadId = "sq_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val batch = db.batch()
            val squadRef = db.collection("squads").document(squadId)
            batch.set(
                squadRef,
                mapOf(
                    "name" to name.trim().take(60),
                    "inviteCode" to inviteCode,
                    "maxMembers" to clampedMax,
                    "board" to board,
                    "streakDays" to 1L,
                    "createdBy" to uid,
                    "memberUids" to listOf(uid),
                    "avgFirstAttemptScore" to 0.0,
                    "completionRatio" to 0.0,
                    "weeklyPoints" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                db.collection("squad_codes").document(inviteCode),
                mapOf(
                    "squadId" to squadId,
                    "squadName" to name.trim().take(60),
                    "board" to board,
                    "maxMembers" to clampedMax,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                squadRef.collection("members").document(uid),
                mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "Leader" },
                    "role" to "leader",
                    "memberUids" to listOf(uid),
                    "firstAttemptScore" to 0.0,
                    "completedTestsCount" to 0L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf("squadId" to squadId, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(
                Squad(
                    id = squadId,
                    name = name.trim(),
                    inviteCode = inviteCode,
                    maxMembers = clampedMax,
                    board = board,
                    streakDays = 1L,
                    createdBy = uid,
                    memberUids = listOf(uid),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "squads/$squadId")
            Result.failure(e)
        }
    }

    suspend fun joinSquadByCode(profile: UserProfile, rawCode: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character code"))
        }
        return try {
            val codeSnap = db.collection("squad_codes").document(code).get().await()
            if (!codeSnap.exists()) return Result.failure(IllegalArgumentException("Invite code not found"))
            val squadId = codeSnap.getString("squadId") ?: return Result.failure(IllegalArgumentException("Invalid invite code"))
            val squadRef = db.collection("squads").document(squadId)
            val squadSnap = squadRef.get().await()
            val squad = squadSnap.toObject(Squad::class.java)
                ?: return Result.failure(IllegalArgumentException("Squad no longer exists"))
            if (uid in squad.memberUids) return Result.success(squadId)
            if (squad.memberUids.size >= squad.maxMembers) {
                return Result.failure(IllegalStateException("Squad is full (${squad.maxMembers}/${squad.maxMembers})"))
            }
            val updatedUids = (squad.memberUids + uid).distinct()
            val batch = db.batch()
            batch.update(squadRef, mapOf("memberUids" to updatedUids, "updatedAt" to FieldValue.serverTimestamp()))
            batch.set(
                squadRef.collection("members").document(uid),
                mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "Member" },
                    "role" to "member",
                    "memberUids" to updatedUids,
                    "firstAttemptScore" to 0.0,
                    "completedTestsCount" to 0L,
                    "joinedAt" to FieldValue.serverTimestamp(),
                ),
            )
            // Update denormalized memberUids on existing members
            squad.memberUids.forEach { existingUid ->
                batch.update(
                    squadRef.collection("members").document(existingUid),
                    mapOf("memberUids" to updatedUids),
                )
            }
            batch.update(
                db.collection("users").document(uid),
                mapOf("squadId" to squadId, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(squadId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "squad_codes/$code")
            Result.failure(e)
        }
    }

    suspend fun sendJagaoNudge(squad: Squad, fromProfile: UserProfile, toMember: SquadMember, message: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val nudgeId = "n_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            val batch = db.batch()
            batch.set(
                db.collection("squads").document(squad.id).collection("nudges").document(nudgeId),
                mapOf(
                    "fromUserId" to uid,
                    "fromUserName" to fromProfile.displayName.ifBlank { "Squad Mate" },
                    "toUserId" to toMember.userId,
                    "message" to message.trim().take(160),
                    "memberUids" to squad.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                db.collection("users").document(toMember.userId).collection("inbox").document("j_$nudgeId"),
                mapOf(
                    "kind" to "jagao",
                    "title" to "Jagao from ${fromProfile.displayName.ifBlank { "Squad" }}",
                    "body" to message.trim().take(300),
                    "fromName" to fromProfile.displayName.ifBlank { "Squad Mate" },
                    "squadId" to squad.id,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "squads/${squad.id}/nudges/$nudgeId")
            Result.failure(e)
        }
    }

    private suspend fun updateSquadScoreAfterAttempt(squadId: String, userId: String, accuracy: Double) {
        try {
            val squadRef = db.collection("squads").document(squadId)
            val squadSnap = squadRef.get().await()
            val squad = squadSnap.toObject(Squad::class.java) ?: return
            val memRef = squadRef.collection("members").document(userId)
            val memSnap = memRef.get().await()
            val prevCount = memSnap.getLong("completedTestsCount") ?: 0L
            val prevAvg = memSnap.getDouble("firstAttemptScore") ?: 0.0
            val newAvg = ((prevAvg * prevCount) + accuracy) / (prevCount + 1)
            memRef.update(
                mapOf(
                    "firstAttemptScore" to newAvg,
                    "completedTestsCount" to prevCount + 1,
                ),
            ).await()

            val allMembers = squadRef.collection("members")
                .whereArrayContains("memberUids", userId)
                .get()
                .await()
                .toObjects(SquadMember::class.java)
            val activeMembers = allMembers.filter { it.completedTestsCount > 0L }
            val squadAvg = if (activeMembers.isNotEmpty()) activeMembers.map { it.firstAttemptScore }.average() else 0.0
            val ratio = (activeMembers.size.toDouble() / squad.maxMembers.toDouble().coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
            val weeklyPoints = squadAvg * ratio
            squadRef.update(
                mapOf(
                    "avgFirstAttemptScore" to squadAvg,
                    "completionRatio" to ratio,
                    "weeklyPoints" to weeklyPoints,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()

            val weekKey = YouTubeUtils.currentWeekKey()
            val lbId = "squad_${squadId}_$weekKey"
            val lbRef = db.collection("leaderboard_entries").document(lbId)
            val existingLb = lbRef.get().await()
            val ownerId = existingLb.getString("ownerId") ?: squad.createdBy
            if (ownerId == userId) {
                lbRef.set(
                    mapOf(
                        "entryType" to "squad",
                        "entityId" to squadId,
                        "ownerId" to ownerId,
                        "displayName" to squad.name,
                        "board" to squad.board,
                        "weekKey" to weekKey,
                        "points" to weeklyPoints,
                        "accuracy" to squadAvg,
                        "avgTimeSeconds" to 0L,
                        "completionRatio" to ratio,
                        "publishedTests" to 0L,
                        "totalPlays" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
        } catch (_: Exception) {
            // Non-fatal rollup
        }
    }

    // --- 6. Weekly Leaderboards ---
    fun observeLeaderboard(weekKey: String, entryType: String): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboard_entries")
            .whereEqualTo("weekKey", weekKey)
            .whereEqualTo("entryType", entryType)
            .snapshots()
            .map { snap ->
                snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<LeaderboardEntry> { it.points }.thenBy { it.avgTimeSeconds })
            }

    private suspend fun updateTopperLeaderboardEntry(
        userId: String,
        displayName: String,
        board: String,
        accuracy: Double,
        timeSeconds: Long,
    ) {
        val weekKey = YouTubeUtils.currentWeekKey()
        val id = "topper_${userId}_$weekKey"
        try {
            val ref = db.collection("leaderboard_entries").document(id)
            val snap = ref.get().await()
            val prevPts = snap.getDouble("points") ?: 0.0
            val speedBonus = (300 - timeSeconds.coerceIn(10, 300)) * 0.1
            val newPts = prevPts + accuracy + speedBonus
            ref.set(
                mapOf(
                    "entryType" to "topper",
                    "entityId" to userId,
                    "ownerId" to userId,
                    "displayName" to displayName.take(60),
                    "board" to board,
                    "weekKey" to weekKey,
                    "points" to newPts,
                    "accuracy" to accuracy.coerceIn(0.0, 100.0),
                    "avgTimeSeconds" to timeSeconds.coerceAtLeast(1L),
                    "completionRatio" to 1.0,
                    "publishedTests" to 0L,
                    "totalPlays" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (_: Exception) {}
    }

    private suspend fun updateCreatorLeaderboardEntry(userId: String, displayName: String, board: String) {
        val weekKey = YouTubeUtils.currentWeekKey()
        val id = "creator_${userId}_$weekKey"
        try {
            val myPub = db.collection("cached_tests")
                .whereEqualTo("creatorId", userId)
                .get()
                .await()
                .toObjects(CachedTest::class.java)
                .filter { it.published }
            val verifiedCount = myPub.count { it.verified }.toLong()
            val totalPlays = myPub.sumOf { it.playsCount }
            val pts = myPub.size * 20.0 + verifiedCount * 50.0 + totalPlays * 2.0
            db.collection("leaderboard_entries").document(id).set(
                mapOf(
                    "entryType" to "creator",
                    "entityId" to userId,
                    "ownerId" to userId,
                    "displayName" to displayName.ifBlank { "Creator" }.take(60),
                    "board" to board,
                    "weekKey" to weekKey,
                    "points" to pts,
                    "accuracy" to 100.0,
                    "avgTimeSeconds" to 0L,
                    "completionRatio" to 1.0,
                    "publishedTests" to myPub.size.toLong(),
                    "totalPlays" to totalPlays,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            ).await()
        } catch (_: Exception) {}
    }

    // --- 7. Inbox & Broadcast Alerts ---
    fun observeInbox(userId: String): Flow<List<InboxAlert>> =
        db.collection("users").document(userId).collection("inbox")
            .snapshots()
            .map { snap ->
                snap.toObjects(InboxAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun markInboxRead(userId: String, alertId: String): Result<Unit> = try {
        db.collection("users").document(userId).collection("inbox").document(alertId)
            .update("read", true).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeBroadcastAlerts(): Flow<List<BroadcastAlert>> =
        db.collection("broadcast_alerts")
            .whereGreaterThanOrEqualTo("boardFilter", "")
            .snapshots()
            .map { snap ->
                snap.toObjects(BroadcastAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    // --- 8. Admin Actions ---
    suspend fun adminSetVerified(testId: String, verified: Boolean): Result<Unit> = try {
        db.collection("cached_tests").document(testId).update(
            mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp()),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "cached_tests/$testId")
        Result.failure(e)
    }

    suspend fun adminSetPinned(testId: String, pinned: Boolean): Result<Unit> = try {
        db.collection("cached_tests").document(testId).update(
            mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp()),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "cached_tests/$testId")
        Result.failure(e)
    }

    suspend fun adminSendBroadcast(title: String, body: String, boardFilter: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val id = "bc_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            db.collection("broadcast_alerts").document(id).set(
                mapOf(
                    "title" to title.trim().take(100),
                    "body" to body.trim().take(300),
                    "boardFilter" to boardFilter,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "broadcast_alerts/$id")
            Result.failure(e)
        }
    }

    suspend fun adminDeleteTest(testId: String): Result<Unit> = try {
        db.collection("cached_tests").document(testId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "cached_tests/$testId")
        Result.failure(e)
    }
}

fun Throwable.unwrapFirestoreError(): Throwable =
    generateSequence(this) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull() ?: this
