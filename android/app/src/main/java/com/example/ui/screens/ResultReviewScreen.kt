package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.PdfExportService
import com.example.core.YouTubeUtils
import com.example.data.ApiDoubtResult
import com.example.data.AppCopy
import com.example.data.CachedTest
import com.example.data.ExamPatterns
import com.example.data.QuestionItem
import com.example.data.TestAttempt
import com.example.ui.components.BentoCard
import com.example.ui.components.MicroPill
import com.example.ui.components.RoyalGradientButton
import com.example.ui.components.VviRepeatBadge
import com.example.ui.theme.MahaTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultReviewScreen(
    copy: AppCopy,
    test: CachedTest,
    attempt: TestAttempt,
    questions: List<QuestionItem>,
    doubtAnswers: Map<String, ApiDoubtResult> = emptyMap(),
    doubtLoadingId: String? = null,
    onAskDoubt: (QuestionItem, String) -> Unit = { _, _ -> },
    onBackHome: () -> Unit,
    onRevengeMode: (wrongIds: List<String>) -> Unit,
) {
    BackHandler { onBackHome() }
    val c = MahaTheme.colors
    val context = LocalContext.current
    val pct = attempt.accuracy.toInt().coerceIn(0, 100)
    val pattern = ExamPatterns.byId(attempt.examPattern.ifBlank { test.examPattern })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBackHome) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back Home", tint = c.primary)
                        }
                        Text(
                            text = if (copy.isHindi) "परिणाम व उत्तर कुंजी" else "Result & Answer Key",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            PdfExportService.exportAndShare(context, test, questions, includeAnswerKey = true, isHindi = copy.isHindi)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.primary),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export PDF", tint = c.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", color = c.primary)
                    }
                }
            }

            // Score Card with Accuracy Ring + Negative Marking Breakdown
            item {
                BentoCard(contentPadding = PaddingValues(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(96.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = c.primaryContainer,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke,
                                )
                                drawArc(
                                    color = if (pct >= 70) c.success else c.saffron,
                                    startAngle = -90f,
                                    sweepAngle = 3.6f * pct,
                                    useCenter = false,
                                    style = stroke,
                                )
                            }
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = c.textPrimary),
                            )
                        }
                        Spacer(Modifier.width(18.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${attempt.netScore} Net  (${pattern.markingLabel})",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "\u23F1 ${YouTubeUtils.formatDuration(attempt.timeSeconds.toInt())} • Attempt #${attempt.attemptNumber}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MicroPill(text = "+${attempt.correctCount} ✓", bgColor = c.successTint, textColor = c.success)
                                MicroPill(text = "${attempt.wrongCount} ✗ (-${attempt.negativeMarks})", bgColor = c.dangerTint, textColor = c.danger)
                                MicroPill(text = "${attempt.skippedCount} Skip", bgColor = c.surfaceVariant, textColor = c.textSecondary)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (attempt.wrongQuestionIds.isNotEmpty()) {
                            RoyalGradientButton(
                                text = "${copy.revengeMode} (${attempt.wrongQuestionIds.size})",
                                onClick = { onRevengeMode(attempt.wrongQuestionIds) },
                                icon = Icons.Filled.Replay,
                                modifier = Modifier.weight(1f),
                                testTag = "revenge_mode_button",
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val msg = "I scored ${attempt.netScore} ($pct%) on '${test.title}' in MahaGyani by Lumopus! Time: ${YouTubeUtils.formatDuration(attempt.timeSeconds.toInt())}"
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(Intent.createChooser(send, "Share Challenge Poster"))
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, c.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("share_challenge_button"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(copy.shareChallenge, color = c.primary, maxLines = 1)
                        }
                    }
                }
            }

            item {
                Text(text = copy.answerKey, style = MaterialTheme.typography.titleMedium)
            }

            itemsIndexed(questions, key = { _, q -> "rev_${q.id}" }) { idx, q ->
                val userAns = attempt.answers[q.id]?.uppercase().orEmpty()
                val correct = q.correctOption.uppercase()
                val isCorrect = q.type == "objective" && userAns == correct
                val doubt = doubtAnswers[q.id]
                val isDoubtLoading = doubtLoadingId == q.id

                BentoCard(
                    borderColor = when {
                        q.type != "objective" -> c.outline
                        isCorrect -> c.success.copy(alpha = 0.5f)
                        else -> c.danger.copy(alpha = 0.45f)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            MicroPill(text = "Q${idx + 1}")
                            VviRepeatBadge(q.repeatCount)
                        }
                        if (q.type == "objective") {
                            Icon(
                                imageVector = if (isCorrect) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                                contentDescription = if (isCorrect) "Correct" else "Wrong",
                                tint = if (isCorrect) c.success else c.danger,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(text = q.questionText, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(6.dp))

                    if (q.type == "objective") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MicroPill(
                                text = "You: ${userAns.ifBlank { "Skipped" }}",
                                bgColor = if (isCorrect) c.successTint else c.dangerTint,
                                textColor = if (isCorrect) c.success else c.danger,
                            )
                            MicroPill(
                                text = "Correct: $correct",
                                bgColor = c.successTint,
                                textColor = c.success,
                            )
                        }
                    }
                    if (q.modelAnswer.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(text = q.modelAnswer, style = MaterialTheme.typography.bodyMedium)
                    }

                    // Action Chips: Clickable YouTube Timestamp Jump + AI Doubt Solver
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!test.youtubeVideoId.isNullOrBlank()) {
                            q.timestamps.forEach { ts ->
                                Surface(
                                    onClick = {
                                        YouTubeUtils.buildTimestampWatchUrl(test.youtubeVideoId, ts)?.let { url ->
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = c.saffronSoft,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = c.saffronText, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Jump $ts",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = c.saffronText,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = { onAskDoubt(q, userAns) },
                            shape = RoundedCornerShape(50),
                            color = c.primaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isDoubtLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = c.primary)
                                } else {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = c.primary, modifier = Modifier.size(14.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (copy.isHindi) "AI हल / हिंट" else "AI Doubt Solver",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = c.primary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                        }
                    }

                    // Expanded AI Explanation
                    doubt?.let { ans ->
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (copy.isHindi) "💡 हिंट: ${ans.hint}" else "💡 Hint: ${ans.hint}",
                                    style = MaterialTheme.typography.labelMedium.copy(color = c.primary),
                                )
                                Text(
                                    text = ans.explanation,
                                    style = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                                )
                                if (ans.keyFormulaOrFact.isNotBlank()) {
                                    Text(
                                        text = "📌 ${ans.keyFormulaOrFact}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = c.saffronText, fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
