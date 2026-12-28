package com.example

import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ByokPreferences
import com.example.core.ByokSettings
import com.example.core.Sm2Scheduler
import com.example.core.Sm2State
import com.example.core.YouTubeUtils
import com.example.data.AiExtractionService
import com.example.data.ApiDoubtResult
import com.example.data.BookmarkItem
import com.example.data.BroadcastAlert
import com.example.data.CachedTest
import com.example.data.ExamPatterns
import com.example.data.ExtractionApiClient
import com.example.data.ExtractionProgress
import com.example.data.InboxAlert
import com.example.data.LeaderboardEntry
import com.example.data.MahaRepository
import com.example.data.MergeResult
import com.example.data.NoCaptionsException
import com.example.data.QuestionItem
import com.example.data.QuotaLimitException
import com.example.data.SmartDuplicateMerger
import com.example.data.Squad
import com.example.data.SquadMember
import com.example.data.SquadNudge
import com.example.data.TestAttempt
import com.example.data.TestMode
import com.example.data.UserProfile
import com.example.data.WeakSubjectInsight
import com.example.data.local.FlashcardEntity
import com.example.data.local.MahaDao
import com.example.data.local.OfflineQuestionEntity
import com.example.data.local.OfflineTestEntity
import com.example.data.local.OmrDraftEntity
import com.example.data.unwrapFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: MahaRepository,
    private val aiService: AiExtractionService,
    private val apiClient: ExtractionApiClient,
    private val dao: MahaDao?,
    private val byokPrefs: ByokPreferences,
    val currentUserId: String,
    val currentUserEmail: String?,
    val initialDisplayName: String,
) : ViewModel() {

    private val weekKey = YouTubeUtils.currentWeekKey()

    val byokSettings: StateFlow<ByokSettings> = byokPrefs.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ByokSettings())

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { e -> if (e is CancellationException && e.unwrapFirestoreError() is CancellationException) throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val profileLoaded = MutableStateFlow(false)

    private val _isAdminClaim = MutableStateFlow(false)
    val isAdminClaim: StateFlow<Boolean> = _isAdminClaim.asStateFlow()

    val offlineTestIds: StateFlow<List<String>> = (dao?.observeOfflineTestIds() ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val flashcards: StateFlow<List<FlashcardEntity>> = (dao?.observeFlashcards() ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val publishedTests: StateFlow<List<CachedTest>> = repository.observePublishedTests()
        .catch { e ->
            val root = e.unwrapFirestoreError()
            if (root is CancellationException) throw e
            _toastMessage.value = root.message ?: "Failed to load library"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myTests: StateFlow<List<CachedTest>> = repository.observeMyTests(currentUserId)
        .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myAttempts: StateFlow<List<TestAttempt>> = repository.observeMyAttempts(currentUserId)
        .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bookmarks: StateFlow<List<BookmarkItem>> = repository.observeBookmarks(currentUserId)
        .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val inboxAlerts: StateFlow<List<InboxAlert>> = repository.observeInbox(currentUserId)
        .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val broadcastAlerts: StateFlow<List<BroadcastAlert>> = repository.observeBroadcastAlerts()
        .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mySquads: StateFlow<List<Squad>> = repository.observeMySquads(currentUserId)
        .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeSquadMembers: StateFlow<List<SquadMember>> = mySquads.flatMapLatest { list ->
        val sq = list.firstOrNull()
        if (sq == null) flowOf(emptyList())
        else repository.observeSquadMembers(sq.id, currentUserId)
            .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeSquadNudges: StateFlow<List<SquadNudge>> = mySquads.flatMapLatest { list ->
        val sq = list.firstOrNull()
        if (sq == null) flowOf(emptyList())
        else repository.observeSquadNudges(sq.id, currentUserId)
            .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val topSquadsLeaderboard: StateFlow<List<LeaderboardEntry>> =
        repository.observeLeaderboard(weekKey, "squad")
            .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val toppersLeaderboard: StateFlow<List<LeaderboardEntry>> =
        repository.observeLeaderboard(weekKey, "topper")
            .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val creatorsLeaderboard: StateFlow<List<LeaderboardEntry>> =
        repository.observeLeaderboard(weekKey, "creator")
            .catch { e -> if (e.unwrapFirestoreError() is CancellationException) throw e }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    // Extraction & editor state
    private val _extractionProgress = MutableStateFlow(ExtractionProgress())
    val extractionProgress: StateFlow<ExtractionProgress> = _extractionProgress.asStateFlow()

    private val _draftMergeResult = MutableStateFlow<MergeResult?>(null)
    val draftMergeResult: StateFlow<MergeResult?> = _draftMergeResult.asStateFlow()

    private val _draftMeta = MutableStateFlow(DraftMeta())
    val draftMeta: StateFlow<DraftMeta> = _draftMeta.asStateFlow()

    // Active Test Arena state
    private val _selectedTest = MutableStateFlow<CachedTest?>(null)
    val selectedTest: StateFlow<CachedTest?> = _selectedTest.asStateFlow()

    private val _activeQuestions = MutableStateFlow<List<QuestionItem>>(emptyList())
    val activeQuestions: StateFlow<List<QuestionItem>> = _activeQuestions.asStateFlow()

    private val _arenaQuestions = MutableStateFlow<List<QuestionItem>>(emptyList())
    val arenaQuestions: StateFlow<List<QuestionItem>> = _arenaQuestions.asStateFlow()

    private val _activeMode = MutableStateFlow(TestMode.OBJECTIVE_OMR)
    val activeMode: StateFlow<TestMode> = _activeMode.asStateFlow()

    private val _resumedOmrDraft = MutableStateFlow<OmrDraftEntity?>(null)
    val resumedOmrDraft: StateFlow<OmrDraftEntity?> = _resumedOmrDraft.asStateFlow()

    private val _isLoadingQuestions = MutableStateFlow(false)
    val isLoadingQuestions: StateFlow<Boolean> = _isLoadingQuestions.asStateFlow()

    private val _lastAttempt = MutableStateFlow<TestAttempt?>(null)
    val lastAttempt: StateFlow<TestAttempt?> = _lastAttempt.asStateFlow()

    // AI Doubt Solver & Supabase Analytics
    private val _doubtAnswers = MutableStateFlow<Map<String, ApiDoubtResult>>(emptyMap())
    val doubtAnswers: StateFlow<Map<String, ApiDoubtResult>> = _doubtAnswers.asStateFlow()

    private val _doubtLoadingId = MutableStateFlow<String?>(null)
    val doubtLoadingId: StateFlow<String?> = _doubtLoadingId.asStateFlow()

    private val _weakSubjects = MutableStateFlow<List<WeakSubjectInsight>>(emptyList())
    val weakSubjects: StateFlow<List<WeakSubjectInsight>> = _weakSubjects.asStateFlow()

    init {
        viewModelScope.launch {
            userProfile.collect {
                profileLoaded.value = true
            }
        }
        refreshAdminClaim()
        refreshWeakSubjects()
    }

    private suspend fun getFirebaseIdToken(): String? = runCatching {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
    }.getOrNull()

    fun refreshAdminClaim() {
        viewModelScope.launch {
            val isAdmin = runCatching {
                val tokenResult = Firebase.auth.currentUser?.getIdToken(true)?.await()
                tokenResult?.claims?.get("admin") == true
            }.getOrDefault(false)
            _isAdminClaim.value = isAdmin
        }
    }

    fun refreshWeakSubjects() {
        viewModelScope.launch {
            val token = getFirebaseIdToken() ?: return@launch
            _weakSubjects.value = apiClient.fetchWeakSubjects(token)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val current = byokSettings.value.preferredLang
            val next = if (current == "hi") "en" else "hi"
            byokPrefs.saveLanguage(next)
            if (userProfile.value != null) {
                repository.updatePreferredLang(next)
            }
        }
    }

    fun saveThemeMode(mode: String) {
        viewModelScope.launch {
            byokPrefs.saveThemeMode(mode)
        }
    }

    fun saveOnboardingProfile(name: String, board: String, classLevel: String, medium: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val lang = byokSettings.value.preferredLang
            val res = repository.saveUserProfile(name, board, classLevel, medium, lang)
            _isSaving.value = false
            res.onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save profile" }
        }
    }

    fun saveByokConfig(provider: String, gemini: String, openai: String, anthropic: String) {
        viewModelScope.launch {
            byokPrefs.saveProviderConfig(provider, gemini, openai, anthropic)
            _toastMessage.value = "AI provider settings saved locally"
        }
    }

    /**
     * Parses a binary PDF or TXT file via the Vercel /api/parse-pdf endpoint.
     */
    fun parseUploadedFile(
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        onExtracted: (String) -> Unit,
    ) {
        viewModelScope.launch {
            if (mimeType.startsWith("text/")) {
                val txt = bytes.toString(Charsets.UTF_8).trim()
                if (txt.isNotEmpty()) onExtracted(txt)
                return@launch
            }
            _extractionProgress.value = ExtractionProgress(
                isRunning = true,
                statusMessage = "Parsing PDF: $fileName...",
            )
            try {
                val token = getFirebaseIdToken() ?: throw IllegalStateException("Please sign in first.")
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val text = apiClient.parsePdfOrText(token, fileName, mimeType, b64)
                _extractionProgress.value = ExtractionProgress(isRunning = false, statusMessage = "PDF ready (${text.length} chars)")
                onExtracted(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    error = e.localizedMessage ?: "Could not extract text from PDF.",
                )
            }
        }
    }

    /**
     * Real production extraction pipeline via Vercel API:
     *   1. Cache check (0 API cost if single YouTube URL already extracted)
     *   2. POST /api/extract/start -> fetches REAL Hindi/English/Hinglish YouTube captions
     *      (returns honest NO_CAPTIONS error if missing — NEVER silently fakes questions!)
     *   3. Loop POST /api/extract/chunk -> processes unlimited chunks safely
     *   4. POST /api/extract/finalize -> Smart Duplicate Merger + Supabase search indexing
     */
    fun checkCacheAndExtract(
        youtubeUrlsRaw: String,
        sourceTranscriptOrPdfText: String,
        title: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        examPattern: String = ExamPatterns.inferFromBoardClass(board, classLevel).id,
        bypassCache: Boolean = false,
    ) {
        if (_extractionProgress.value.isRunning) return
        val urls = youtubeUrlsRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val primaryVidId = urls.firstNotNullOfOrNull { YouTubeUtils.extractVideoId(it) }
        val sourceType = if (sourceTranscriptOrPdfText.isNotBlank()) "text" else "youtube"

        _draftMeta.value = DraftMeta(
            title = title.trim().ifBlank { "Marathon Practice Set" },
            board = board,
            classLevel = classLevel,
            subject = subject,
            medium = medium,
            sourceUrls = urls,
            youtubeVideoId = primaryVidId,
            examPattern = examPattern,
            sourceType = sourceType,
        )

        viewModelScope.launch {
            _extractionProgress.value = ExtractionProgress(
                isRunning = true,
                statusMessage = "Checking duplicate video cache...",
            )

            if (!bypassCache && primaryVidId != null && urls.size == 1 && sourceTranscriptOrPdfText.isBlank()) {
                val cached = repository.checkDuplicateVideoCache(primaryVidId)
                if (cached != null) {
                    _extractionProgress.value = ExtractionProgress(
                        isRunning = false,
                        cachedHitTest = cached,
                        statusMessage = "Found in cache! Zero API credits used.",
                    )
                    return@launch
                }
            }

            try {
                val token = getFirebaseIdToken() ?: throw IllegalStateException("Please sign in again to extract questions.")
                val start = apiClient.startExtraction(
                    idToken = token,
                    youtubeUrls = urls,
                    sourceText = sourceTranscriptOrPdfText,
                    title = title,
                    board = board,
                    classLevel = classLevel,
                    subject = subject,
                    medium = medium,
                    examPattern = examPattern,
                    byok = byokSettings.value,
                )

                _draftMeta.value = _draftMeta.value.copy(
                    title = title.trim().ifBlank { start.videoTitle.ifBlank { "Marathon Practice Set" } },
                )

                var done = false
                var rawSoFar = 0
                while (!done) {
                    val step = apiClient.processNextChunk(token, start.jobId, byokSettings.value)
                    rawSoFar += step.questionsInChunk
                    done = step.done
                    _extractionProgress.value = ExtractionProgress(
                        isRunning = true,
                        currentChunk = step.completedChunks,
                        totalChunks = step.totalChunks,
                        rawFound = rawSoFar,
                        statusMessage = "Chunk ${step.completedChunks}/${step.totalChunks} • $rawSoFar found",
                        activeJobId = start.jobId,
                        aiMode = start.aiMode,
                        quotaRemaining = step.quotaRemaining.takeIf { it >= 0 },
                    )
                }

                _extractionProgress.value = _extractionProgress.value.copy(
                    statusMessage = "Smart merging duplicates...",
                )
                val merged = apiClient.finalizeExtraction(
                    idToken = token,
                    jobId = start.jobId,
                    firebaseTestId = primaryVidId,
                    isPublished = false,
                )
                _draftMergeResult.value = merged
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    currentChunk = start.totalChunks,
                    totalChunks = start.totalChunks,
                    rawFound = merged.rawCount,
                    uniqueCount = merged.uniqueCount,
                    duplicatesMerged = merged.duplicatesMergedCount,
                    statusMessage = "Complete!",
                    aiMode = start.aiMode,
                    quotaRemaining = start.quotaRemaining.takeIf { it >= 0 },
                )
            } catch (e: NoCaptionsException) {
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    noCaptionsFound = true,
                    error = e.message ?: "No captions found for this video.",
                )
            } catch (e: QuotaLimitException) {
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    error = e.message ?: "Daily free quota reached. Add a BYOK key in Settings.",
                )
            } catch (e: TimeoutCancellationException) {
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    error = "Request timed out. Retry to continue safely.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    error = e.localizedMessage ?: "Extraction failed. Check connection or API config.",
                )
            }
        }
    }

    /**
     * Explicit opt-in Topic Practice Generator (ONLY called when user clicks the fallback button).
     */
    fun generatePracticeFromTopic(
        title: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        questionCount: Int,
        examPattern: String,
    ) {
        if (_extractionProgress.value.isRunning) return
        _draftMeta.value = DraftMeta(
            title = title.trim().ifBlank { "$board $subject Practice Set" },
            board = board,
            classLevel = classLevel,
            subject = subject,
            medium = medium,
            examPattern = examPattern,
            sourceType = "topic",
        )
        viewModelScope.launch {
            _extractionProgress.value = ExtractionProgress(
                isRunning = true,
                currentChunk = 1,
                totalChunks = 1,
                statusMessage = "Generating $questionCount practice questions...",
            )
            try {
                val merged = aiService.generateTopicMarathon(
                    topicTitle = _draftMeta.value.title,
                    sourceLabel = "AI Topic Practice",
                    board = board,
                    classLevel = classLevel,
                    subject = subject,
                    medium = medium,
                    questionCount = questionCount,
                    byok = byokSettings.value,
                )
                _draftMergeResult.value = merged
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    currentChunk = 1,
                    totalChunks = 1,
                    rawFound = merged.rawCount,
                    uniqueCount = merged.uniqueCount,
                    duplicatesMerged = merged.duplicatesMergedCount,
                    statusMessage = "Practice set ready!",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _extractionProgress.value = ExtractionProgress(
                    isRunning = false,
                    error = e.localizedMessage ?: "Topic generation failed.",
                )
            }
        }
    }

    fun clearCachedHitBanner() {
        _extractionProgress.value = _extractionProgress.value.copy(
            cachedHitTest = null,
            noCaptionsFound = false,
            error = null,
        )
    }

    fun updateDraftQuestion(updated: QuestionItem) {
        val cur = _draftMergeResult.value ?: return
        val newList = cur.questions.map { if (it.id == updated.id) updated else it }
        _draftMergeResult.value = cur.copy(questions = newList)
    }

    fun deleteDraftQuestion(questionId: String) {
        val cur = _draftMergeResult.value ?: return
        val newList = cur.questions.filterNot { it.id == questionId }
        _draftMergeResult.value = cur.copy(uniqueCount = newList.size, questions = newList)
    }

    fun rerunSmartMerge() {
        val cur = _draftMergeResult.value ?: return
        _draftMergeResult.value = SmartDuplicateMerger.merge(cur.questions)
        _toastMessage.value = "Smart duplicate check complete"
    }

    fun saveDraftOrPublish(publishNow: Boolean, onSaved: (String) -> Unit) {
        val merged = _draftMergeResult.value ?: return
        if (_isSaving.value) return
        if (merged.questions.isEmpty()) {
            _toastMessage.value = "Add at least one question before saving"
            return
        }
        val meta = _draftMeta.value
        val name = userProfile.value?.displayName ?: initialDisplayName
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.saveCachedTest(
                title = meta.title,
                board = meta.board,
                classLevel = meta.classLevel,
                subject = meta.subject,
                medium = meta.medium,
                sourceUrls = meta.sourceUrls,
                youtubeVideoId = meta.youtubeVideoId,
                mergeResult = merged,
                creatorName = name,
                publishNow = publishNow,
                examPattern = meta.examPattern,
                sourceType = meta.sourceType,
            )
            _isSaving.value = false
            res.onSuccess { id ->
                _draftMergeResult.value = null
                _extractionProgress.value = ExtractionProgress()
                _toastMessage.value = if (publishNow) "Published to Library!" else "Saved as Draft"
                onSaved(id)
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save test"
            }
        }
    }

    fun togglePublish(test: CachedTest) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.togglePublishTest(test, !test.published)
            _isSaving.value = false
            res.onSuccess {
                _toastMessage.value = if (!test.published) "Test Published" else "Moved to Drafts"
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Update failed"
            }
        }
    }

    // --- Offline Room Cache ---
    fun saveTestOffline(test: CachedTest, questions: List<QuestionItem>) {
        val localDao = dao ?: return
        viewModelScope.launch {
            localDao.upsertOfflineTest(
                OfflineTestEntity(
                    id = test.id,
                    title = test.title,
                    board = test.board,
                    classLevel = test.classLevel,
                    subject = test.subject,
                    medium = test.medium,
                    examPattern = test.examPattern,
                    youtubeVideoId = test.youtubeVideoId,
                    uniqueCount = questions.size,
                    savedAtMs = System.currentTimeMillis(),
                )
            )
            localDao.upsertOfflineQuestions(
                questions.map { q ->
                    OfflineQuestionEntity(
                        testId = test.id,
                        questionId = q.id,
                        type = q.type,
                        questionText = q.questionText,
                        optionsJson = JSONArray(q.options).toString(),
                        correctOption = q.correctOption,
                        modelAnswer = q.modelAnswer,
                        repeatCount = q.repeatCount,
                        timestampsJson = JSONArray(q.timestamps).toString(),
                        mergedSourcesJson = JSONArray(q.mergedSources).toString(),
                        orderIndex = q.orderIndex,
                    )
                }
            )
            _toastMessage.value = "Saved offline for Airplane Mode!"
        }
    }

    // --- Test Detail & Arena ---
    fun openTest(test: CachedTest, onReady: () -> Unit = {}) {
        _selectedTest.value = test
        _isLoadingQuestions.value = true
        viewModelScope.launch {
            val res = repository.loadTestQuestions(test)
            _isLoadingQuestions.value = false
            res.onSuccess { list ->
                _activeQuestions.value = list
                _resumedOmrDraft.value = dao?.getOmrDraft(test.id)
                onReady()
            }.onFailure {
                // Fallback to offline Room cache seamlessly!
                val offline = dao?.getOfflineQuestions(test.id).orEmpty().map { e ->
                    QuestionItem(
                        id = e.questionId,
                        type = e.type,
                        questionText = e.questionText,
                        options = jsonArrayToList(e.optionsJson),
                        correctOption = e.correctOption,
                        modelAnswer = e.modelAnswer,
                        repeatCount = e.repeatCount,
                        timestamps = jsonArrayToList(e.timestampsJson),
                        mergedSources = jsonArrayToList(e.mergedSourcesJson),
                        orderIndex = e.orderIndex,
                    )
                }
                if (offline.isNotEmpty()) {
                    _activeQuestions.value = offline
                    _resumedOmrDraft.value = dao?.getOmrDraft(test.id)
                    _toastMessage.value = "Opened from Offline Cache"
                    onReady()
                } else {
                    _activeQuestions.value = emptyList()
                    _toastMessage.value = it.localizedMessage ?: "Failed to load questions"
                }
            }
        }
    }

    fun startArena(mode: TestMode, revengeQuestionIds: List<String> = emptyList()) {
        val all = _activeQuestions.value
        val filtered = when (mode) {
            TestMode.OBJECTIVE_OMR -> all.filter { it.type == "objective" }.ifEmpty { all }
            TestMode.SUBJECTIVE_FLIP -> all.filter { it.type == "subjective" }.ifEmpty { all }
            TestMode.VVI_REPEATED -> all.filter { it.repeatCount >= 2L }.sortedByDescending { it.repeatCount }.ifEmpty { all }
            TestMode.MISTAKES_REVENGE -> all.filter { it.id in revengeQuestionIds }.ifEmpty { all }
        }
        _activeMode.value = mode
        _arenaQuestions.value = filtered
        _doubtAnswers.value = emptyMap()
    }

    fun persistOmrDraft(
        testId: String,
        answers: Map<String, String>,
        markedForReview: Set<String>,
        currentIndex: Int,
        elapsedSeconds: Int,
    ) {
        val localDao = dao ?: return
        viewModelScope.launch {
            localDao.saveOmrDraft(
                OmrDraftEntity(
                    testId = testId,
                    mode = _activeMode.value.name,
                    examPattern = _selectedTest.value?.examPattern ?: "CBSE_12",
                    answersJson = JSONObject(answers).toString(),
                    markedForReviewJson = JSONArray(markedForReview.toList()).toString(),
                    currentIndex = currentIndex,
                    elapsedSeconds = elapsedSeconds,
                    updatedAtMs = System.currentTimeMillis(),
                )
            )
        }
    }

    fun submitArenaAttempt(
        answers: Map<String, String>,
        timeSeconds: Int,
        markedForReviewIds: List<String> = emptyList(),
        onSubmitted: () -> Unit,
    ) {
        val test = _selectedTest.value ?: return
        val profile = userProfile.value ?: return
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.submitAttempt(
                profile = profile,
                test = test,
                answers = answers,
                questions = _arenaQuestions.value,
                timeSeconds = timeSeconds,
                isRevengeMode = _activeMode.value == TestMode.MISTAKES_REVENGE,
                markedForReviewIds = markedForReviewIds,
            )
            _isSaving.value = false
            res.onSuccess { attempt ->
                _lastAttempt.value = attempt
                dao?.deleteOmrDraft(test.id)
                _resumedOmrDraft.value = null
                // Fire analytics to Supabase asynchronously
                val token = getFirebaseIdToken()
                if (token != null) {
                    val pattern = ExamPatterns.byId(test.examPattern)
                    val breakdown = ExamPatterns.computeScore(_arenaQuestions.value, answers, pattern)
                    apiClient.recordAnalytics(
                        idToken = token,
                        testId = test.id,
                        board = test.board,
                        classLevel = test.classLevel,
                        subject = test.subject,
                        breakdown = breakdown,
                        elapsedSeconds = timeSeconds,
                        totalQuestions = _arenaQuestions.value.size,
                    )
                    refreshWeakSubjects()
                }
                onSubmitted()
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Submit failed"
            }
        }
    }

    // --- AI Doubt Solver ---
    fun askDoubtSolver(test: CachedTest, question: QuestionItem, selectedOption: String) {
        if (_doubtLoadingId.value == question.id) return
        viewModelScope.launch {
            _doubtLoadingId.value = question.id
            try {
                val token = getFirebaseIdToken() ?: throw IllegalStateException("Please sign in first.")
                val res = apiClient.solveDoubt(
                    idToken = token,
                    question = question,
                    selectedOption = selectedOption,
                    board = test.board,
                    subject = test.subject,
                    medium = byokSettings.value.preferredLang,
                    byok = byokSettings.value,
                )
                _doubtAnswers.value = _doubtAnswers.value + (question.id to res)
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage ?: "Doubt Solver unavailable"
            } finally {
                _doubtLoadingId.value = null
            }
        }
    }

    // --- Revision Bank & SM-2 Flashcards ---
    fun toggleBookmark(test: CachedTest, q: QuestionItem) {
        viewModelScope.launch {
            val res = repository.toggleBookmark(test, q)
            res.onSuccess { _toastMessage.value = "Revision bank updated" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Bookmark error" }
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch {
            repository.deleteBookmark(bookmarkId)
        }
    }

    fun reviewFlashcard(bookmarkId: String, quality: Int) {
        val localDao = dao ?: return
        viewModelScope.launch {
            val existing = localDao.getFlashcard(bookmarkId)
            val prevState = if (existing != null) {
                Sm2State(existing.easeFactor, existing.intervalDays, existing.repetitions, existing.nextReviewEpochMs)
            } else Sm2State()
            val next = Sm2Scheduler.review(prevState, quality)
            localDao.upsertFlashcard(
                FlashcardEntity(
                    bookmarkId = bookmarkId,
                    easeFactor = next.easeFactor,
                    intervalDays = next.intervalDays,
                    repetitions = next.repetitions,
                    nextReviewEpochMs = next.nextReviewEpochMs,
                )
            )
        }
    }

    // --- Squads ---
    fun createSquad(name: String, maxMembers: Int, board: String, onDone: () -> Unit) {
        val profile = userProfile.value ?: return
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.createSquad(profile, name, maxMembers, board)
            _isSaving.value = false
            res.onSuccess {
                _toastMessage.value = "Squad created! Code: ${it.inviteCode}"
                onDone()
            }.onFailure { _toastMessage.value = it.localizedMessage ?: "Could not create squad" }
        }
    }

    fun joinSquad(code: String, onDone: () -> Unit) {
        val profile = userProfile.value ?: return
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.joinSquadByCode(profile, code)
            _isSaving.value = false
            res.onSuccess {
                _toastMessage.value = "Joined squad!"
                onDone()
            }.onFailure { _toastMessage.value = it.localizedMessage ?: "Join failed" }
        }
    }

    fun sendJagaoNudge(toMember: SquadMember, message: String) {
        val squad = mySquads.value.firstOrNull() ?: return
        val profile = userProfile.value ?: return
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.sendJagaoNudge(squad, profile, toMember, message)
            _isSaving.value = false
            res.onSuccess { _toastMessage.value = "Jagao sent to ${toMember.displayName}!" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Nudge failed" }
        }
    }

    fun markInboxRead(alertId: String) {
        viewModelScope.launch {
            repository.markInboxRead(currentUserId, alertId)
        }
    }

    // --- Admin Controls (strictly Firebase custom claim admin == true) ---
    fun adminToggleVerified(test: CachedTest) {
        viewModelScope.launch {
            repository.adminSetVerified(test.id, !test.verified)
                .onSuccess { _toastMessage.value = if (!test.verified) "Test verified" else "Verification removed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Admin action denied" }
        }
    }

    fun adminTogglePinned(test: CachedTest) {
        viewModelScope.launch {
            repository.adminSetPinned(test.id, !test.pinned)
                .onSuccess { _toastMessage.value = if (!test.pinned) "Pinned to Home" else "Unpinned" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Admin action denied" }
        }
    }

    fun adminSendBroadcast(title: String, body: String, boardFilter: String) {
        viewModelScope.launch {
            repository.adminSendBroadcast(title, body, boardFilter)
                .onSuccess { _toastMessage.value = "Broadcast alert sent!" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Broadcast denied" }
        }
    }

    fun adminDeleteTest(testId: String) {
        viewModelScope.launch {
            repository.adminDeleteTest(testId)
                .onSuccess { _toastMessage.value = "Test removed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete denied" }
        }
    }

    private fun jsonArrayToList(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { arr.optString(it) }
    }.getOrDefault(emptyList())
}

data class DraftMeta(
    val title: String = "",
    val board: String = "Bihar Board",
    val classLevel: String = "Class 12",
    val subject: String = "Physics",
    val medium: String = "hi",
    val sourceUrls: List<String> = emptyList(),
    val youtubeVideoId: String? = null,
    val examPattern: String = "BSEB_12",
    val sourceType: String = "youtube",
)
