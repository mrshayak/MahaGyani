package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.YouTubeUtils
import com.example.data.AppCopy
import com.example.data.CachedTest
import com.example.data.ExamPatterns
import com.example.data.QuestionItem
import com.example.data.TestMode
import com.example.data.local.OmrDraftEntity
import com.example.ui.components.BentoCard
import com.example.ui.components.MicroPill
import com.example.ui.components.RoyalGradientButton
import com.example.ui.components.VviRepeatBadge
import com.example.ui.theme.MahaTheme
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/**
 * STRICT POST-SUBMIT LOCKED OMR ARENA + SUBJECTIVE FLIP-CARD MODE.
 * Supports Exam Pattern marking (+4/-1, +1/0), Countdown Timer, Mark for Review,
 * and Room Auto-Save / Resume.
 * ZERO green/red correctness feedback is ever revealed until Final Submit!
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OmrArenaScreen(
    copy: AppCopy,
    test: CachedTest,
    questions: List<QuestionItem>,
    mode: TestMode,
    resumedDraft: OmrDraftEntity? = null,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onBookmark: (QuestionItem) -> Unit,
    onPersistDraft: (answers: Map<String, String>, marked: Set<String>, idx: Int, elapsedSec: Int) -> Unit = { _, _, _, _ -> },
    onConfirmSubmit: (answers: Map<String, String>, elapsedSeconds: Int, markedIds: List<String>) -> Unit,
) {
    BackHandler { onBack() }
    val c = MahaTheme.colors

    if (questions.isEmpty()) {
        Box(Modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) {
            Text("No questions available in this mode.", color = c.textPrimary)
        }
        return
    }

    val pattern = remember(test.examPattern) { ExamPatterns.byId(test.examPattern) }
    val totalAllowedSec = (pattern.durationMinutes.coerceAtLeast(10)) * 60

    var currentIndex by remember {
        mutableIntStateOf((resumedDraft?.currentIndex ?: 0).coerceIn(0, questions.lastIndex))
    }
    val selectedAnswers = remember {
        mutableStateMapOf<String, String>().apply {
            resumedDraft?.answersJson?.let { raw ->
                runCatching {
                    val obj = JSONObject(raw)
                    obj.keys().forEach { k -> put(k, obj.getString(k)) }
                }
            }
        }
    }
    var markedForReview by remember {
        mutableStateOf(
            resumedDraft?.markedForReviewJson?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    buildSet { for (i in 0 until arr.length()) add(arr.optString(i)) }
                }.getOrDefault(emptySet())
            } ?: emptySet()
        )
    }
    var elapsedSeconds by remember { mutableIntStateOf(resumedDraft?.elapsedSeconds ?: 0) }
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var flipped by remember(currentIndex) { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsedSeconds++
            if (elapsedSeconds % 5 == 0) {
                onPersistDraft(selectedAnswers.toMap(), markedForReview, currentIndex, elapsedSeconds)
            }
        }
    }

    val remainingSec = (totalAllowedSec - elapsedSeconds).coerceAtLeast(0)
    val timerWarning = remainingSec <= 300
    val currentQ = questions[currentIndex]
    val isMarked = currentQ.id in markedForReview
    val answeredCount = selectedAnswers.size

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
        ) {
            // Top Bar with Countdown + Pattern Badge + Mark for Review
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = {
                        onPersistDraft(selectedAnswers.toMap(), markedForReview, currentIndex, elapsedSeconds)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.primary)
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (timerWarning) c.saffronSoft else c.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Timer,
                                contentDescription = null,
                                tint = if (timerWarning) c.saffronText else c.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = YouTubeUtils.formatDuration(remainingSec),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (timerWarning) c.saffronText else c.primary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                    MicroPill(
                        text = pattern.markingLabel,
                        bgColor = c.surfaceVariant,
                        textColor = c.textSecondary,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        markedForReview = if (isMarked) markedForReview - currentQ.id else markedForReview + currentQ.id
                        onPersistDraft(selectedAnswers.toMap(), markedForReview, currentIndex, elapsedSeconds)
                    }) {
                        Icon(
                            imageVector = if (isMarked) Icons.Filled.Flag else Icons.Outlined.Flag,
                            contentDescription = "Mark for review",
                            tint = if (isMarked) c.reviewPurple else c.textSecondary,
                        )
                    }
                    IconButton(onClick = { onBookmark(currentQ) }) {
                        Icon(Icons.Filled.BookmarkBorder, contentDescription = "Bookmark", tint = c.primary)
                    }
                    IconButton(
                        onClick = { showPaletteSheet = true },
                        modifier = Modifier.testTag("omr_palette_button"),
                    ) {
                        Icon(Icons.Filled.GridView, contentDescription = "OMR palette", tint = c.primary)
                    }
                }
            }

            // Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        MicroPill(text = "Q ${currentIndex + 1} / ${questions.size}")
                        if (isMarked) {
                            MicroPill(
                                text = if (copy.isHindi) "रिव्यू" else "Review",
                                bgColor = c.reviewTint,
                                textColor = c.reviewPurple,
                            )
                        }
                        VviRepeatBadge(currentQ.repeatCount)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (copy.isHindi) "उत्तर लॉक" else "Locked",
                            style = MaterialTheme.typography.labelSmall.copy(color = c.textSecondary),
                        )
                    }
                }

                if (mode == TestMode.SUBJECTIVE_FLIP || currentQ.type == "subjective") {
                    BentoCard(
                        onClick = { flipped = !flipped },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subjective_flip_card"),
                        contentPadding = PaddingValues(22.dp),
                    ) {
                        AnimatedContent(targetState = flipped, label = "flip") { showAns ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                MicroPill(
                                    text = if (showAns) "MODEL ANSWER" else "QUESTION • TAP TO FLIP",
                                    bgColor = c.primaryContainer,
                                    textColor = c.primary,
                                )
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (showAns) currentQ.modelAnswer.ifBlank { "Refer to video timestamp explanation." } else currentQ.questionText,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        }
                    }
                } else {
                    BentoCard(contentPadding = PaddingValues(20.dp)) {
                        Text(
                            text = currentQ.questionText,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    // OMR Options — STRICT INDIGO ONLY (zero green/red correctness before submit!)
                    val chosen = selectedAnswers[currentQ.id]
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        currentQ.options.forEachIndexed { idx, optText ->
                            val letter = ('A' + idx).toString()
                            val isSelected = chosen == letter
                            Surface(
                                onClick = {
                                    selectedAnswers[currentQ.id] = letter
                                    onPersistDraft(selectedAnswers.toMap(), markedForReview, currentIndex, elapsedSeconds)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) c.primaryContainer else c.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) c.primary else c.outline,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("omr_option_$letter"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) c.primary else c.surfaceVariant),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = letter,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = if (isSelected) c.onPrimary else c.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = optText,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            color = if (isSelected) c.primary else c.textPrimary,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation Controls
            Surface(
                color = c.surface,
                border = BorderStroke(1.dp, c.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { if (currentIndex > 0) currentIndex-- },
                        enabled = currentIndex > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous", tint = c.primary)
                    }

                    if (currentIndex < questions.lastIndex) {
                        RoyalGradientButton(
                            text = if (copy.isHindi) "अगला" else "Next",
                            onClick = { currentIndex++ },
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            modifier = Modifier.weight(1f),
                            testTag = "omr_next_button",
                        )
                    } else {
                        RoyalGradientButton(
                            text = copy.submitTest,
                            onClick = { showConfirmSheet = true },
                            isLoading = isSubmitting,
                            modifier = Modifier.weight(1f),
                            testTag = "omr_submit_button",
                        )
                    }
                }
            }
        }
    }

    // 4-State OMR Question Palette (Unvisited / Answered / Review / Current — zero correctness leak!)
    if (showPaletteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPaletteSheet = false },
            containerColor = c.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "OMR Sheet • $answeredCount/${questions.size} Attempted • ${markedForReview.size} Review",
                    style = MaterialTheme.typography.titleMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    questions.forEachIndexed { idx, q ->
                        val isAnswered = selectedAnswers.containsKey(q.id)
                        val isFlagged = q.id in markedForReview
                        val isCurrent = idx == currentIndex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        isCurrent -> c.primary
                                        isFlagged -> c.reviewTint
                                        isAnswered -> c.primaryContainer
                                        else -> c.surfaceVariant
                                    },
                                )
                                .clickable {
                                    currentIndex = idx
                                    showPaletteSheet = false
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = when {
                                        isCurrent -> c.onPrimary
                                        isFlagged -> c.reviewPurple
                                        isAnswered -> c.primary
                                        else -> c.textSecondary
                                    },
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
                RoyalGradientButton(
                    text = copy.submitTest,
                    onClick = {
                        showPaletteSheet = false
                        showConfirmSheet = true
                    },
                    isLoading = isSubmitting,
                    testTag = "palette_submit_button",
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showConfirmSheet) {
        ModalBottomSheet(
            onDismissRequest = { showConfirmSheet = false },
            containerColor = c.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = copy.confirmSubmitTitle, style = MaterialTheme.typography.headlineSmall)
                Text(text = copy.confirmSubmitMsg, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MicroPill(text = "Attempted: $answeredCount")
                    MicroPill(
                        text = "Skipped: ${(questions.size - answeredCount).coerceAtLeast(0)}",
                        bgColor = c.surfaceVariant,
                        textColor = c.textSecondary,
                    )
                    if (markedForReview.isNotEmpty()) {
                        MicroPill(
                            text = "Review: ${markedForReview.size}",
                            bgColor = c.reviewTint,
                            textColor = c.reviewPurple,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                RoyalGradientButton(
                    text = copy.submitTest,
                    onClick = {
                        showConfirmSheet = false
                        onConfirmSubmit(selectedAnswers.toMap(), elapsedSeconds, markedForReview.toList())
                    },
                    isLoading = isSubmitting,
                    testTag = "confirm_final_submit_btn",
                )
                OutlinedButton(
                    onClick = { showConfirmSheet = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(if (copy.isHindi) "वापस जाएँ" else "Keep Attempting")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
