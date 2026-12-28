package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ByokSettings
import com.example.data.AppCopy
import com.example.data.CachedTest
import com.example.data.ExamConstants
import com.example.data.ExamPatterns
import com.example.data.ExtractionProgress
import com.example.data.MergeResult
import com.example.data.QuestionItem
import com.example.data.SmartDuplicateMerger
import com.example.ui.components.BentoCard
import com.example.ui.components.MicroPill
import com.example.ui.components.RoyalGradientButton
import com.example.ui.components.VviRepeatBadge
import com.example.ui.theme.MahaTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatorScreen(
    copy: AppCopy,
    defaultBoard: String,
    defaultClass: String,
    defaultMedium: String,
    byokSettings: ByokSettings,
    progress: ExtractionProgress,
    draftMerge: MergeResult?,
    isSaving: Boolean,
    onExtract: (
        urls: String,
        sourceText: String,
        title: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        examPattern: String,
        bypassCache: Boolean,
    ) -> Unit,
    onGenerateTopicFallback: (
        title: String,
        board: String,
        classLevel: String,
        subject: String,
        medium: String,
        count: Int,
        examPattern: String,
    ) -> Unit,
    onParseFile: (fileName: String, mimeType: String, bytes: ByteArray, onText: (String) -> Unit) -> Unit,
    onOpenCachedHit: (CachedTest) -> Unit,
    onDismissCacheHit: () -> Unit,
    onUpdateQuestion: (QuestionItem) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onRerunMerge: () -> Unit,
    onSave: (publishNow: Boolean) -> Unit,
) {
    val c = MahaTheme.colors
    val context = LocalContext.current
    var urls by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var sourceText by remember { mutableStateOf("") }
    var selectedPattern by remember {
        mutableStateOf(ExamPatterns.inferFromBoardClass(defaultBoard, defaultClass))
    }
    var subject by remember { mutableStateOf("Physics") }
    var medium by remember { mutableStateOf(defaultMedium) }
    var topicCount by remember { mutableIntStateOf(20) }
    var sortVviFirst by remember { mutableStateOf(false) }
    var editingQuestion by remember { mutableStateOf<QuestionItem?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
                val name = uri.lastPathSegment?.substringAfterLast("/") ?: "notes.pdf"
                onParseFile(name, mime, bytes) { extracted ->
                    sourceText = if (sourceText.isBlank()) extracted else "$sourceText\n\n$extracted"
                }
            }
        }
    }

    val previewList = remember(draftMerge, sortVviFirst) {
        val list = draftMerge?.questions.orEmpty()
        if (sortVviFirst) list.sortedByDescending { it.repeatCount } else list.sortedBy { it.orderIndex }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = copy.createTest, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (copy.isHindi) {
                                "असली YouTube ट्रांसक्रिप्ट • PDF पार्सर • स्मार्ट मर्ज"
                            } else {
                                "Real YouTube transcript • PDF parser • Smart merge"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    MicroPill(
                        text = if (byokSettings.isByokActive) {
                            "BYOK: ${byokSettings.activeProvider.uppercase()}"
                        } else {
                            progress.quotaRemaining?.let { "Free AI • $it left" } ?: "Free Server AI"
                        },
                        bgColor = if (byokSettings.isByokActive) c.saffronSoft else c.primaryContainer,
                        textColor = if (byokSettings.isByokActive) c.saffronText else c.primary,
                    )
                }
            }

            // Duplicate video cache hit banner
            progress.cachedHitTest?.let { cached ->
                item {
                    BentoCard(
                        containerColor = c.successTint,
                        borderColor = c.success.copy(alpha = 0.5f),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = c.success)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (copy.isHindi) "कैश में मिल गया! 0 API खर्च" else "Instant Cache Hit! 0 API Cost",
                                style = MaterialTheme.typography.titleSmall.copy(color = c.success),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(text = cached.title, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RoyalGradientButton(
                                text = if (copy.isHindi) "तुरंत खोलें" else "Open Cached",
                                onClick = { onOpenCachedHit(cached) },
                                modifier = Modifier.weight(1f),
                                testTag = "open_cached_test_btn",
                            )
                            OutlinedButton(
                                onClick = {
                                    onDismissCacheHit()
                                    onExtract(
                                        urls,
                                        sourceText,
                                        title,
                                        selectedPattern.board,
                                        selectedPattern.classLevel,
                                        subject,
                                        medium,
                                        selectedPattern.id,
                                        true,
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(if (copy.isHindi) "नया बनाएँ" else "Re-extract")
                            }
                        }
                    }
                }
            }

            // Honest NO_CAPTIONS Fallback Banner (NEVER silently fakes questions!)
            if (progress.noCaptionsFound) {
                item {
                    BentoCard(
                        containerColor = c.saffronSoft,
                        borderColor = c.saffron.copy(alpha = 0.6f),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = c.saffronText)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (copy.isHindi) "इस वीडियो में कैप्शन नहीं मिले" else "No Captions Found on This Video",
                                style = MaterialTheme.typography.titleSmall.copy(color = c.saffronText),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (copy.isHindi) {
                                "हम नकली प्रश्न नहीं बनाते। PDF/TXT अपलोड करें, ट्रांसक्रिप्ट पेस्ट करें, या नीचे से विषय-आधारित प्रैक्टिस सेट बनाएँ।"
                            } else {
                                "We never silently invent fake marathon questions. Upload a PDF/TXT, paste notes below, or explicitly generate a topic practice set."
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 30, 40).forEach { cnt ->
                                SelectChip(label = "$cnt Qs", selected = topicCount == cnt, onClick = { topicCount = cnt })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { filePicker.launch(arrayOf("application/pdf", "text/plain")) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(if (copy.isHindi) "PDF अपलोड" else "Upload PDF")
                            }
                            RoyalGradientButton(
                                text = if (copy.isHindi) "टॉपिक से बनाएँ" else "Topic AI Set",
                                onClick = {
                                    onDismissCacheHit()
                                    onGenerateTopicFallback(
                                        title.ifBlank { urls.ifBlank { "${selectedPattern.labelEn} $subject" } },
                                        selectedPattern.board,
                                        selectedPattern.classLevel,
                                        subject,
                                        medium,
                                        topicCount,
                                        selectedPattern.id,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "topic_fallback_button",
                            )
                        }
                    }
                }
            }

            // Input Form Card
            item {
                BentoCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = if (copy.isHindi) "YouTube मैराथन लिंक (एक या ज़्यादा)" else "YouTube Marathon Links (one per line)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = urls,
                        onValueChange = { urls = it },
                        placeholder = { Text("https://youtu.be/... or youtube.com/live/...") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.primary,
                            unfocusedBorderColor = c.outline,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("creator_urls_input"),
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (copy.isHindi) "टेस्ट शीर्षक / विषय" else "Test Title / Chapter",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(160) },
                        placeholder = { Text(if (copy.isHindi) "जैसे बिहार बोर्ड 12वीं भौतिकी महामैराथन" else "e.g. BSEB 12th Electrostatics Marathon") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.primary,
                            unfocusedBorderColor = c.outline,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("creator_title_input"),
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (copy.isHindi) "ट्रांसक्रिप्ट / PDF / नोट्स" else "Transcript / PDF / Notes",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(
                            onClick = { filePicker.launch(arrayOf("application/pdf", "text/plain", "text/*")) },
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (copy.isHindi) "PDF / TXT चुनें" else "Load PDF / TXT", color = c.primary)
                        }
                    }
                    OutlinedTextField(
                        value = sourceText,
                        onValueChange = { sourceText = it },
                        placeholder = {
                            Text(
                                if (copy.isHindi) {
                                    "वैकल्पिक: YouTube लिंक खाली होने पर नोट्स पेस्ट करें या PDF अपलोड करें।"
                                } else {
                                    "Optional when YouTube link is pasted — auto-fetches real captions."
                                },
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.primary,
                            unfocusedBorderColor = c.outline,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("creator_transcript_input"),
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (copy.isHindi) "परीक्षा पैटर्न (BSEB / CBSE / JEE / NEET)" else "Exam Pattern (Marking & Timer)",
                        style = MaterialTheme.typography.labelMedium.copy(color = c.textSecondary),
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExamPatterns.all.forEach { p ->
                            SelectChip(
                                label = "${if (copy.isHindi) p.labelHi else p.labelEn} (${p.markingLabel})",
                                selected = selectedPattern.id == p.id,
                                onClick = { selectedPattern = p },
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (copy.isHindi) "विषय" else "Subject",
                        style = MaterialTheme.typography.labelMedium.copy(color = c.textSecondary),
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExamConstants.subjects.take(10).forEach { s ->
                            SelectChip(label = s, selected = subject == s, onClick = { subject = s })
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    RoyalGradientButton(
                        text = if (copy.isHindi) "सभी प्रश्न निकालें व मर्ज करें" else "Extract All & Smart Merge",
                        onClick = {
                            onExtract(
                                urls,
                                sourceText,
                                title,
                                selectedPattern.board,
                                selectedPattern.classLevel,
                                subject,
                                medium,
                                selectedPattern.id,
                                false,
                            )
                        },
                        isLoading = progress.isRunning,
                        icon = Icons.Filled.AutoAwesome,
                        testTag = "creator_extract_button",
                    )
                }
            }

            // Live Progress Stream
            if (progress.isRunning) {
                item {
                    BentoCard(containerColor = c.primaryContainer, borderColor = c.primary.copy(alpha = 0.35f)) {
                        Text(
                            text = progress.statusMessage.ifBlank { "Parsing..." },
                            style = MaterialTheme.typography.titleSmall.copy(color = c.primary),
                        )
                        Spacer(Modifier.height(8.dp))
                        if (progress.totalChunks > 0) {
                            LinearProgressIndicator(
                                progress = { progress.currentChunk.toFloat() / progress.totalChunks.coerceAtLeast(1) },
                                modifier = Modifier.fillMaxWidth(),
                                color = c.primary,
                                trackColor = c.surface,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = c.primary,
                                trackColor = c.surface,
                            )
                        }
                        if (progress.rawFound > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = SmartDuplicateMerger.formatSummary(
                                    progress.rawFound,
                                    progress.uniqueCount.takeIf { it > 0 } ?: progress.rawFound,
                                    progress.duplicatesMerged,
                                    copy.isHindi,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(color = c.primary),
                            )
                        }
                    }
                }
            }

            if (progress.error != null && !progress.noCaptionsFound) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.dangerTint,
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = progress.error.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium.copy(color = c.danger),
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // Dedup Summary & Question Editor
            if (draftMerge != null && draftMerge.questions.isNotEmpty()) {
                item {
                    BentoCard(containerColor = c.saffronSoft, borderColor = c.saffron.copy(alpha = 0.45f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.MergeType, contentDescription = null, tint = c.saffronText)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = SmartDuplicateMerger.formatSummary(
                                        draftMerge.rawCount,
                                        draftMerge.uniqueCount,
                                        draftMerge.duplicatesMergedCount,
                                        copy.isHindi,
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = c.saffronText,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                            TextButton(onClick = onRerunMerge) {
                                Text(if (copy.isHindi) "री-मर्ज" else "Re-merge", color = c.saffronText)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectChip(label = copy.lectureOrder, selected = !sortVviFirst, onClick = { sortVviFirst = false })
                            SelectChip(label = copy.vviFirst, selected = sortVviFirst, onClick = { sortVviFirst = true })
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onSave(false) },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(copy.saveDraft)
                            }
                            RoyalGradientButton(
                                text = copy.saveAndPublish,
                                onClick = { onSave(true) },
                                isLoading = isSaving,
                                modifier = Modifier.weight(1f),
                                testTag = "creator_publish_button",
                            )
                        }
                    }
                }

                itemsIndexed(previewList, key = { _, q -> q.id }) { index, q ->
                    BentoCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                MicroPill(text = "Q${index + 1}")
                                MicroPill(
                                    text = if (q.type == "objective") "MCQ" else "Subjective",
                                    bgColor = c.surfaceVariant,
                                    textColor = c.textSecondary,
                                )
                                VviRepeatBadge(q.repeatCount)
                            }
                            Row {
                                IconButton(onClick = { editingQuestion = q }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit question", tint = c.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteQuestion(q.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete question", tint = c.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(text = q.questionText, style = MaterialTheme.typography.bodyLarge)
                        if (q.options.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            q.options.forEachIndexed { oi, opt ->
                                val letter = ('A' + oi).toString()
                                val isCorrect = q.correctOption.equals(letter, true)
                                Text(
                                    text = "$letter) $opt",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (isCorrect) c.success else c.textSecondary,
                                        fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                )
                            }
                        } else if (q.modelAnswer.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Ans: ${q.modelAnswer}",
                                style = MaterialTheme.typography.bodyMedium.copy(color = c.success),
                            )
                        }
                        if (q.timestamps.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "\u23F1 ${q.timestamps.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall.copy(color = c.primary),
                            )
                        }
                    }
                }
            }
        }
    }

    editingQuestion?.let { q ->
        var text by remember(q.id) { mutableStateOf(q.questionText) }
        var ans by remember(q.id) { mutableStateOf(q.correctOption) }
        AlertDialog(
            onDismissRequest = { editingQuestion = null },
            containerColor = c.surface,
            title = { Text("Edit Question", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Question") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (q.type == "objective") {
                        OutlinedTextField(
                            value = ans,
                            onValueChange = { ans = it.uppercase().take(1) },
                            label = { Text("Correct Option (A/B/C/D)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateQuestion(q.copy(questionText = text.trim(), correctOption = ans))
                    editingQuestion = null
                }) { Text("Save", color = c.primary) }
            },
            dismissButton = {
                TextButton(onClick = { editingQuestion = null }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }
}
