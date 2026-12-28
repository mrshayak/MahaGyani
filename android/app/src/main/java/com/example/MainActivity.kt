package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ByokPreferences
import com.example.core.MahaNotificationChannels
import com.example.core.configureAppCheck
import com.example.data.AiExtractionService
import com.example.data.ExtractionApiClient
import com.example.data.MahaRepository
import com.example.data.appCopy
import com.example.data.local.MahaDatabase
import com.example.ui.components.DockTab
import com.example.ui.components.FloatingPillBottomDock
import com.example.ui.components.signOutUser
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ByokSetupScreen
import com.example.ui.screens.CreatorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MyPublishedTestsScreen
import com.example.ui.screens.OmrArenaScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ResultReviewScreen
import com.example.ui.screens.RevisionBankScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SquadHubScreen
import com.example.ui.screens.TestDetailScreen
import com.example.ui.theme.MahaMarathonTheme
import com.example.ui.theme.MahaTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        MahaNotificationChannels.ensureAll(this)

        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { ByokPreferences(context.applicationContext) }
            val byok by prefs.settings.collectAsStateWithLifecycle(initialValue = com.example.core.ByokSettings())
            val isHindi = byok.preferredLang == "hi"
            val themeMode = ThemeMode.fromKey(byok.themeMode)
            val scope = rememberCoroutineScope()

            var showSplash by remember { mutableStateOf(true) }
            var revealProgress by remember { mutableFloatStateOf(0f) }
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            MahaMarathonTheme(isHindi = isHindi, themeMode = themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Underlying destination settles smoothly in sync with the shared-element wave reveal
                    val underProgress = if (showSplash) revealProgress else 1f
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (showSplash) {
                                    val eased = underProgress.coerceIn(0f, 1f)
                                    alpha = (eased * 1.15f).coerceIn(0f, 1f)
                                    val s = 0.96f + 0.04f * eased
                                    scaleX = s
                                    scaleY = s
                                    translationY = (1f - eased) * 28.dp.toPx()
                                }
                            },
                    ) {
                        if (currentUser == null) {
                            AuthScreen(
                                isHindi = isHindi,
                                onToggleLang = {
                                    scope.launch { prefs.saveLanguage(if (isHindi) "en" else "hi") }
                                },
                                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                            )
                        } else {
                            val user = currentUser!!
                            key(user.uid) {
                                AuthenticatedAppShell(
                                    currentUserId = user.uid,
                                    currentUserEmail = user.email,
                                    initialName = user.displayName.orEmpty(),
                                )
                            }
                        }
                    }

                    if (showSplash) {
                        SplashScreen(
                            isHindi = isHindi,
                            onRevealProgress = { revealProgress = it },
                            onFinished = {
                                revealProgress = 1f
                                showSplash = false
                            },
                        )
                    }
                }
            }
        }
    }
}

private enum class SubScreen {
    NONE, TEST_DETAIL, OMR_ARENA, RESULT_REVIEW, REVISION_BANK, LEADERBOARD, INBOX, MY_TESTS, BYOK, ADMIN
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    currentUserEmail: String?,
    initialName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val roomDao = MahaDatabase.getInstance(app.applicationContext).dao()
                MainViewModel(
                    repository = MahaRepository(db),
                    aiService = AiExtractionService(),
                    apiClient = ExtractionApiClient(),
                    dao = roomDao,
                    byokPrefs = ByokPreferences(app.applicationContext),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    initialDisplayName = initialName,
                )
            }
        },
    )

    val byok by viewModel.byokSettings.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val profileLoaded by viewModel.profileLoaded.collectAsStateWithLifecycle()
    val publishedTests by viewModel.publishedTests.collectAsStateWithLifecycle()
    val myTests by viewModel.myTests.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val inbox by viewModel.inboxAlerts.collectAsStateWithLifecycle()
    val broadcasts by viewModel.broadcastAlerts.collectAsStateWithLifecycle()
    val squads by viewModel.mySquads.collectAsStateWithLifecycle()
    val squadMembers by viewModel.activeSquadMembers.collectAsStateWithLifecycle()
    val squadNudges by viewModel.activeSquadNudges.collectAsStateWithLifecycle()
    val topSquads by viewModel.topSquadsLeaderboard.collectAsStateWithLifecycle()
    val toppers by viewModel.toppersLeaderboard.collectAsStateWithLifecycle()
    val creators by viewModel.creatorsLeaderboard.collectAsStateWithLifecycle()
    val extractionProgress by viewModel.extractionProgress.collectAsStateWithLifecycle()
    val draftMerge by viewModel.draftMergeResult.collectAsStateWithLifecycle()
    val selectedTest by viewModel.selectedTest.collectAsStateWithLifecycle()
    val activeQuestions by viewModel.activeQuestions.collectAsStateWithLifecycle()
    val arenaQuestions by viewModel.arenaQuestions.collectAsStateWithLifecycle()
    val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
    val isLoadingQ by viewModel.isLoadingQuestions.collectAsStateWithLifecycle()
    val lastAttempt by viewModel.lastAttempt.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isAdminClaim by viewModel.isAdminClaim.collectAsStateWithLifecycle()
    val offlineTestIds by viewModel.offlineTestIds.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val resumedDraft by viewModel.resumedOmrDraft.collectAsStateWithLifecycle()
    val doubtAnswers by viewModel.doubtAnswers.collectAsStateWithLifecycle()
    val doubtLoadingId by viewModel.doubtLoadingId.collectAsStateWithLifecycle()
    val weakSubjects by viewModel.weakSubjects.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()

    val isHindi = (profile?.preferredLang ?: byok.preferredLang) == "hi"
    val themeMode = ThemeMode.fromKey(byok.themeMode)
    val copy = appCopy(isHindi)

    var activeTab by remember { mutableStateOf(DockTab.HOME) }
    var subScreen by remember { mutableStateOf(SubScreen.NONE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toast) {
        if (!toast.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toast.orEmpty())
            viewModel.clearToast()
        }
    }

    // Wait briefly for profile doc, show Quick Onboarding if new user
    if (profileLoaded && profile == null) {
        OnboardingScreen(
            initialName = initialName,
            isHindi = isHindi,
            onToggleLang = { viewModel.toggleLanguage() },
            isSaving = isSaving,
            onSave = { name, board, cls, med ->
                viewModel.saveOnboardingProfile(name, board, cls, med)
            },
        )
        return
    }

    val safeProfile = profile ?: com.example.data.UserProfile(
        userId = currentUserId,
        displayName = initialName.ifBlank { "Student" },
    )

    Scaffold(
        containerColor = MahaTheme.colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            when (subScreen) {
                SubScreen.TEST_DETAIL -> {
                    val t = selectedTest
                    if (t != null) {
                        TestDetailScreen(
                            copy = copy,
                            test = t,
                            questions = activeQuestions,
                            isLoading = isLoadingQ,
                            isSavedOffline = t.id in offlineTestIds,
                            hasResumeDraft = resumedDraft?.testId == t.id,
                            onSaveOffline = { viewModel.saveTestOffline(t, activeQuestions) },
                            onBack = { subScreen = SubScreen.NONE },
                            onStartMode = { mode ->
                                viewModel.startArena(mode)
                                subScreen = SubScreen.OMR_ARENA
                            },
                        )
                    }
                }
                SubScreen.OMR_ARENA -> {
                    val t = selectedTest
                    if (t != null) {
                        OmrArenaScreen(
                            copy = copy,
                            test = t,
                            questions = arenaQuestions,
                            mode = activeMode,
                            resumedDraft = resumedDraft?.takeIf { it.testId == t.id },
                            isSubmitting = isSaving,
                            onBack = { subScreen = SubScreen.TEST_DETAIL },
                            onBookmark = { viewModel.toggleBookmark(t, it) },
                            onPersistDraft = { ans, marked, idx, sec ->
                                viewModel.persistOmrDraft(t.id, ans, marked, idx, sec)
                            },
                            onConfirmSubmit = { answers, secs, markedIds ->
                                viewModel.submitArenaAttempt(answers, secs, markedIds) {
                                    subScreen = SubScreen.RESULT_REVIEW
                                }
                            },
                        )
                    }
                }
                SubScreen.RESULT_REVIEW -> {
                    val t = selectedTest
                    val a = lastAttempt
                    if (t != null && a != null) {
                        ResultReviewScreen(
                            copy = copy,
                            test = t,
                            attempt = a,
                            questions = arenaQuestions,
                            doubtAnswers = doubtAnswers,
                            doubtLoadingId = doubtLoadingId,
                            onAskDoubt = { q, picked -> viewModel.askDoubtSolver(t, q, picked) },
                            onBackHome = {
                                subScreen = SubScreen.NONE
                                activeTab = DockTab.HOME
                            },
                            onRevengeMode = { wrongIds ->
                                viewModel.startArena(com.example.data.TestMode.MISTAKES_REVENGE, wrongIds)
                                subScreen = SubScreen.OMR_ARENA
                            },
                        )
                    }
                }
                SubScreen.REVISION_BANK -> RevisionBankScreen(
                    copy = copy,
                    bookmarks = bookmarks,
                    flashcardSchedules = flashcards,
                    onReviewFlashcard = { id, q -> viewModel.reviewFlashcard(id, q) },
                    onBack = { subScreen = SubScreen.NONE },
                    onDelete = { viewModel.deleteBookmark(it) },
                    onOpenLibrary = {
                        subScreen = SubScreen.NONE
                        activeTab = DockTab.LIBRARY
                    },
                )
                SubScreen.LEADERBOARD -> LeaderboardScreen(
                    copy = copy,
                    topSquads = topSquads,
                    toppers = toppers,
                    creators = creators,
                    onBack = { subScreen = SubScreen.NONE },
                )
                SubScreen.INBOX -> InboxScreen(
                    copy = copy,
                    alerts = inbox,
                    onBack = { subScreen = SubScreen.NONE },
                    onMarkRead = { viewModel.markInboxRead(it) },
                )
                SubScreen.MY_TESTS -> MyPublishedTestsScreen(
                    copy = copy,
                    tests = myTests,
                    onBack = { subScreen = SubScreen.NONE },
                    onTogglePublish = { viewModel.togglePublish(it) },
                    onOpenTest = { t ->
                        viewModel.openTest(t)
                        subScreen = SubScreen.TEST_DETAIL
                    },
                )
                SubScreen.BYOK -> ByokSetupScreen(
                    copy = copy,
                    settings = byok,
                    onBack = { subScreen = SubScreen.NONE },
                    onSave = { p, g, o, a -> viewModel.saveByokConfig(p, g, o, a) },
                )
                SubScreen.ADMIN -> AdminPortalScreen(
                    isAdminClaim = isAdminClaim,
                    tests = (publishedTests + myTests).distinctBy { it.id },
                    squads = squads,
                    onToggleVerified = { viewModel.adminToggleVerified(it) },
                    onTogglePinned = { viewModel.adminTogglePinned(it) },
                    onDeleteTest = { viewModel.adminDeleteTest(it) },
                    onSendBroadcast = { t, b, bf -> viewModel.adminSendBroadcast(t, b, bf) },
                    onBack = { subScreen = SubScreen.NONE },
                )
                SubScreen.NONE -> {
                    AnimatedContent(targetState = activeTab, label = "tabs") { tab ->
                        when (tab) {
                            DockTab.HOME -> HomeScreen(
                                profile = safeProfile,
                                copy = copy,
                                publishedTests = publishedTests,
                                broadcastAlerts = broadcasts,
                                unreadInboxCount = inbox.count { !it.read },
                                onToggleLang = { viewModel.toggleLanguage() },
                                onOpenCreator = { activeTab = DockTab.CREATE },
                                onOpenLibrary = { activeTab = DockTab.LIBRARY },
                                onOpenRevisionBank = { subScreen = SubScreen.REVISION_BANK },
                                onOpenSquad = { activeTab = DockTab.SQUAD },
                                onOpenLeaderboard = { subScreen = SubScreen.LEADERBOARD },
                                onOpenInbox = { subScreen = SubScreen.INBOX },
                                onSelectTest = { t ->
                                    viewModel.openTest(t)
                                    subScreen = SubScreen.TEST_DETAIL
                                },
                            )
                            DockTab.LIBRARY -> LibraryScreen(
                                copy = copy,
                                tests = publishedTests,
                                offlineTestIds = offlineTestIds,
                                onSelectTest = { t ->
                                    viewModel.openTest(t)
                                    subScreen = SubScreen.TEST_DETAIL
                                },
                                onOpenCreator = { activeTab = DockTab.CREATE },
                            )
                            DockTab.CREATE -> CreatorScreen(
                                copy = copy,
                                defaultBoard = safeProfile.board,
                                defaultClass = safeProfile.classLevel,
                                defaultMedium = safeProfile.medium,
                                byokSettings = byok,
                                progress = extractionProgress,
                                draftMerge = draftMerge,
                                isSaving = isSaving,
                                onExtract = { u, st, ti, b, c, s, m, pat, bypass ->
                                    viewModel.checkCacheAndExtract(u, st, ti, b, c, s, m, pat, bypass)
                                },
                                onGenerateTopicFallback = { ti, b, c, s, m, cnt, pat ->
                                    viewModel.generatePracticeFromTopic(ti, b, c, s, m, cnt, pat)
                                },
                                onParseFile = { name, mime, bytes, cb ->
                                    viewModel.parseUploadedFile(name, mime, bytes, cb)
                                },
                                onOpenCachedHit = { cached ->
                                    viewModel.clearCachedHitBanner()
                                    viewModel.openTest(cached)
                                    subScreen = SubScreen.TEST_DETAIL
                                },
                                onDismissCacheHit = { viewModel.clearCachedHitBanner() },
                                onUpdateQuestion = { viewModel.updateDraftQuestion(it) },
                                onDeleteQuestion = { viewModel.deleteDraftQuestion(it) },
                                onRerunMerge = { viewModel.rerunSmartMerge() },
                                onSave = { pub ->
                                    viewModel.saveDraftOrPublish(pub) {
                                        activeTab = if (pub) DockTab.LIBRARY else DockTab.PROFILE
                                    }
                                },
                            )
                            DockTab.SQUAD -> SquadHubScreen(
                                copy = copy,
                                profile = safeProfile,
                                squads = squads,
                                members = squadMembers,
                                nudges = squadNudges,
                                isSaving = isSaving,
                                onCreateSquad = { n, m, b -> viewModel.createSquad(n, m, b) {} },
                                onJoinSquad = { c -> viewModel.joinSquad(c) {} },
                                onSendJagao = { mem, msg -> viewModel.sendJagaoNudge(mem, msg) },
                            )
                            DockTab.PROFILE -> ProfileScreen(
                                copy = copy,
                                profile = safeProfile,
                                isAdminClaim = isAdminClaim,
                                themeMode = themeMode,
                                weakSubjects = weakSubjects,
                                myTests = myTests,
                                inbox = inbox,
                                onToggleLang = { viewModel.toggleLanguage() },
                                onChangeTheme = { viewModel.saveThemeMode(it) },
                                onOpenRevisionBank = { subScreen = SubScreen.REVISION_BANK },
                                onOpenLeaderboard = { subScreen = SubScreen.LEADERBOARD },
                                onOpenInbox = { subScreen = SubScreen.INBOX },
                                onOpenByok = { subScreen = SubScreen.BYOK },
                                onOpenMyTests = { subScreen = SubScreen.MY_TESTS },
                                onOpenAdmin = { subScreen = SubScreen.ADMIN },
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                },
                            )
                        }
                    }

                    FloatingPillBottomDock(
                        activeTab = activeTab,
                        copy = copy,
                        onSelect = { activeTab = it },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}
