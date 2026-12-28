package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppCopy
import com.example.data.BookmarkItem
import com.example.data.local.FlashcardEntity
import com.example.ui.components.BentoCard
import com.example.ui.components.EmptyStateBento
import com.example.ui.components.MicroPill
import com.example.ui.components.VviRepeatBadge
import com.example.ui.theme.MahaTheme

@Composable
fun RevisionBankScreen(
    copy: AppCopy,
    bookmarks: List<BookmarkItem>,
    flashcardSchedules: List<FlashcardEntity> = emptyList(),
    onReviewFlashcard: (bookmarkId: String, quality: Int) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onDelete: (String) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    BackHandler { onBack() }
    val c = MahaTheme.colors
    var tab by remember { mutableStateOf("mistake") } // mistake | bookmark | flashcards
    val now = System.currentTimeMillis()
    val scheduleMap = remember(flashcardSchedules) { flashcardSchedules.associateBy { it.bookmarkId } }
    val dueCards = remember(bookmarks, scheduleMap) {
        bookmarks.filter { (scheduleMap[it.id]?.nextReviewEpochMs ?: 0L) <= now }
    }
    var cardIndex by remember { mutableIntStateOf(0) }
    var cardFlipped by remember(cardIndex) { mutableStateOf(false) }

    val filtered = remember(bookmarks, tab) { bookmarks.filter { it.kind == tab } }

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
                .widthIn(max = 700.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.primary)
                }
                Text(text = copy.revisionBank, style = MaterialTheme.typography.headlineSmall)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(
                    label = "${copy.mistakes} (${bookmarks.count { it.kind == "mistake" }})",
                    selected = tab == "mistake",
                    onClick = { tab = "mistake" },
                    modifier = Modifier.weight(1f),
                )
                SelectChip(
                    label = "${copy.bookmarks} (${bookmarks.count { it.kind == "bookmark" }})",
                    selected = tab == "bookmark",
                    onClick = { tab = "bookmark" },
                    modifier = Modifier.weight(1f),
                )
                SelectChip(
                    label = if (copy.isHindi) "कार्ड्स (${dueCards.size})" else "Cards (${dueCards.size})",
                    selected = tab == "flashcards",
                    onClick = { tab = "flashcards"; cardIndex = 0 },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))

            if (tab == "flashcards") {
                if (dueCards.isEmpty()) {
                    BentoCard(contentPadding = PaddingValues(24.dp)) {
                        Text(
                            text = if (copy.isHindi) "आज के सभी फ्लैशकार्ड पूरे हुए! 🎉" else "All spaced repetition cards due today are complete! 🎉",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (copy.isHindi) "गलतियों और बुकमार्क्स का स्मार्ट अंतराल पर रिवीज़न अपने-आप शेड्यूल होता है।" else "Mistakes & bookmarks automatically reschedule with SM-2 intervals.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    val card = dueCards[cardIndex.coerceIn(0, dueCards.lastIndex)]
                    BentoCard(
                        onClick = { cardFlipped = !cardFlipped },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(24.dp),
                    ) {
                        AnimatedContent(targetState = cardFlipped, label = "sm2_flip") { showAns ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MicroPill(text = if (showAns) "ANSWER" else "TAP TO REVEAL")
                                    MicroPill(text = card.subject, bgColor = c.surfaceVariant, textColor = c.textSecondary)
                                    VviRepeatBadge(card.repeatCount)
                                }
                                Text(
                                    text = if (showAns) {
                                        buildString {
                                            if (!card.correctOption.isNullOrBlank()) append("Option ${card.correctOption}\n")
                                            if (!card.modelAnswer.isNullOrBlank()) append(card.modelAnswer)
                                        }.ifBlank { "Check source lecture explanation." }
                                    } else card.questionText,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (cardFlipped) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(
                                Triple(1, if (copy.isHindi) "फिर से" else "Again", c.danger),
                                Triple(3, if (copy.isHindi) "कठिन" else "Hard", c.saffronText),
                                Triple(4, if (copy.isHindi) "अच्छा" else "Good", c.primary),
                                Triple(5, if (copy.isHindi) "आसान" else "Easy", c.success),
                            ).forEach { (q, lbl, clr) ->
                                Button(
                                    onClick = {
                                        onReviewFlashcard(card.id, q)
                                        cardFlipped = false
                                        cardIndex = 0
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = clr),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateBento(
                                drawableRes = R.drawable.img_library_empty,
                                title = if (tab == "mistake") "No mistakes saved yet" else "No bookmarks yet",
                                subtitle = "Wrong answers from tests automatically land here for Revenge Mode & SM-2 Flashcards.",
                                ctaText = copy.browseLibrary,
                                onCtaClick = onOpenLibrary,
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            BentoCard(contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MicroPill(
                                            text = item.subject,
                                            bgColor = if (item.kind == "mistake") c.dangerTint else c.primaryContainer,
                                            textColor = if (item.kind == "mistake") c.danger else c.primary,
                                        )
                                        VviRepeatBadge(item.repeatCount)
                                    }
                                    IconButton(onClick = { onDelete(item.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(text = item.questionText, style = MaterialTheme.typography.bodyLarge)
                                if (!item.correctOption.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Correct: ${item.correctOption}",
                                        style = MaterialTheme.typography.labelMedium.copy(color = c.success),
                                    )
                                }
                                if (!item.modelAnswer.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(text = item.modelAnswer, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
