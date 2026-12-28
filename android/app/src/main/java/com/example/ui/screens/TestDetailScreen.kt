package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.PdfExportService
import com.example.data.AppCopy
import com.example.data.CachedTest
import com.example.data.ExamPatterns
import com.example.data.QuestionItem
import com.example.data.SmartDuplicateMerger
import com.example.data.TestMode
import com.example.ui.components.BentoCard
import com.example.ui.components.MicroPill
import com.example.ui.components.VerifiedPill
import com.example.ui.theme.MahaTheme

@Composable
fun TestDetailScreen(
    copy: AppCopy,
    test: CachedTest,
    questions: List<QuestionItem>,
    isLoading: Boolean,
    isSavedOffline: Boolean = false,
    hasResumeDraft: Boolean = false,
    onSaveOffline: () -> Unit = {},
    onBack: () -> Unit,
    onStartMode: (TestMode) -> Unit,
) {
    BackHandler { onBack() }
    val c = MahaTheme.colors
    val context = LocalContext.current
    val pattern = ExamPatterns.byId(test.examPattern)

    val objCount = questions.count { it.type == "objective" }
    val subjCount = questions.count { it.type == "subjective" }
    val vviCount = questions.count { it.repeatCount >= 2L }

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
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("test_detail_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.primary)
                }
                Text(
                    text = if (copy.isHindi) "टेस्ट विवरण" else "Test Details",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            BentoCard {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    MicroPill(test.board)
                    MicroPill(test.subject, bgColor = c.surfaceVariant, textColor = c.textSecondary)
                    MicroPill(pattern.markingLabel, bgColor = c.saffronSoft, textColor = c.saffronText)
                    if (test.verified) VerifiedPill()
                }
                Spacer(Modifier.height(10.dp))
                Text(text = test.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "By ${test.creatorName} • ${test.playsCount} plays • ${pattern.durationMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (test.duplicatesMergedCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    MicroPill(
                        text = SmartDuplicateMerger.formatSummary(
                            test.rawCount.toInt(),
                            test.uniqueCount.toInt(),
                            test.duplicatesMergedCount.toInt(),
                            copy.isHindi,
                        ),
                        bgColor = c.saffronSoft,
                        textColor = c.saffronText,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = c.primary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = copy.omrLockNote,
                        style = MaterialTheme.typography.labelMedium.copy(color = c.primary),
                    )
                }

                if (questions.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onSaveOffline,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (isSavedOffline) c.success else c.primary),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (isSavedOffline) Icons.Filled.CloudDone else Icons.Filled.Download,
                                contentDescription = null,
                                tint = if (isSavedOffline) c.success else c.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isSavedOffline) "Saved Offline" else "Save Offline",
                                color = if (isSavedOffline) c.success else c.primary,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                PdfExportService.exportAndShare(context, test, questions, includeAnswerKey = true, isHindi = copy.isHindi)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, c.primary),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export PDF", color = c.primary)
                        }
                    }
                }
            }

            if (hasResumeDraft && !isLoading) {
                BentoCard(
                    onClick = { onStartMode(TestMode.OBJECTIVE_OMR) },
                    containerColor = c.primaryContainer,
                    borderColor = c.primary.copy(alpha = 0.4f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = c.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (copy.isHindi) "अधूरा टेस्ट वहीं से जारी रखें" else "Resume In-Progress OMR Attempt",
                            style = MaterialTheme.typography.titleSmall.copy(color = c.primary),
                        )
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = c.primary)
                }
            } else {
                Text(
                    text = if (copy.isHindi) "मोड चुनें" else "Choose Mode",
                    style = MaterialTheme.typography.titleMedium,
                )

                if (objCount > 0) {
                    ModeCard(
                        icon = Icons.Filled.CheckCircleOutline,
                        title = if (copy.isHindi) "ऑब्जेक्टिव OMR मोड" else "Objective OMR Arena",
                        subtitle = "$objCount MCQs • ${pattern.markingLabel} • Strict post-submit lock",
                        accent = c.primary,
                        bg = c.primaryContainer,
                        onClick = { onStartMode(TestMode.OBJECTIVE_OMR) },
                        testTag = "mode_omr_button",
                    )
                }
                if (subjCount > 0) {
                    ModeCard(
                        icon = Icons.Filled.Flip,
                        title = if (copy.isHindi) "सब्जेक्टिव फ़्लिप-कार्ड" else "Subjective Flip-Cards",
                        subtitle = "$subjCount theory questions • Tap to flip answer",
                        accent = c.primary,
                        bg = c.primaryContainer,
                        onClick = { onStartMode(TestMode.SUBJECTIVE_FLIP) },
                        testTag = "mode_flip_button",
                    )
                }
                if (vviCount > 0) {
                    ModeCard(
                        icon = Icons.Filled.LocalFireDepartment,
                        title = if (copy.isHindi) "केवल VVI दोहराए प्रश्न" else "VVI Repeated Only",
                        subtitle = "$vviCount questions asked 2+ times",
                        accent = c.saffronText,
                        bg = c.saffronSoft,
                        onClick = { onStartMode(TestMode.VVI_REPEATED) },
                        testTag = "mode_vvi_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    bg: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    BentoCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(testTag),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
