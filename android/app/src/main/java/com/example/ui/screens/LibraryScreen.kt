package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppCopy
import com.example.data.CachedTest
import com.example.data.ExamConstants
import com.example.ui.components.EmptyStateBento
import com.example.ui.components.MicroPill
import com.example.ui.theme.MahaTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    copy: AppCopy,
    tests: List<CachedTest>,
    offlineTestIds: List<String> = emptyList(),
    onSelectTest: (CachedTest) -> Unit,
    onOpenCreator: () -> Unit,
) {
    val c = MahaTheme.colors
    var query by remember { mutableStateOf("") }
    var selectedBoard by remember { mutableStateOf("ALL") }
    var selectedSubject by remember { mutableStateOf("ALL") }
    var offlineOnly by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val filtered by remember(tests, query, selectedBoard, selectedSubject, offlineOnly, offlineTestIds) {
        derivedStateOf {
            tests.filter { t ->
                val matchesQ = query.isBlank() ||
                    t.title.contains(query, ignoreCase = true) ||
                    t.subject.contains(query, ignoreCase = true)
                val matchesB = selectedBoard == "ALL" || t.board == selectedBoard
                val matchesS = selectedSubject == "ALL" || t.subject == selectedSubject
                val matchesO = !offlineOnly || t.id in offlineTestIds
                matchesQ && matchesB && matchesS && matchesO
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = copy.browseLibrary, style = MaterialTheme.typography.headlineMedium)
                IconButton(
                    onClick = { showFilterSheet = true },
                    modifier = Modifier.testTag("library_filter_button"),
                ) {
                    Icon(Icons.Filled.FilterList, contentDescription = "Filter tests", tint = c.primary)
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (copy.isHindi) "विषय या मैराथन खोजें..." else "Search subject or marathon...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = c.primary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.surface,
                    unfocusedContainerColor = c.surface,
                    focusedBorderColor = c.primary,
                    unfocusedBorderColor = c.outline,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input"),
            )

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("ALL", selectedBoard == "ALL" && !offlineOnly, { selectedBoard = "ALL"; offlineOnly = false })
                SelectChip("Bihar Board", selectedBoard == "Bihar Board", { selectedBoard = if (selectedBoard == "Bihar Board") "ALL" else "Bihar Board" })
                SelectChip("CBSE", selectedBoard == "CBSE", { selectedBoard = if (selectedBoard == "CBSE") "ALL" else "CBSE" })
                SelectChip("Offline (${offlineTestIds.size})", offlineOnly, { offlineOnly = !offlineOnly })
            }

            Spacer(Modifier.height(14.dp))
            LazyColumn(
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateBento(
                            drawableRes = R.drawable.img_library_empty,
                            title = copy.emptyLibraryTitle,
                            subtitle = if (copy.isHindi) {
                                "इस फ़िल्टर में कोई टेस्ट नहीं मिला। अपना खुद का मैराथन टेस्ट बनाएँ।"
                            } else {
                                "No matching tests yet. Extract a YouTube marathon or PDF to build one."
                            },
                            ctaText = copy.emptyLibraryCta,
                            onCtaClick = onOpenCreator,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { test ->
                        TestSummaryCard(test = test, onClick = { onSelectTest(test) })
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = c.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (copy.isHindi) "फ़िल्टर चुनें" else "Filter Library",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(text = if (copy.isHindi) "बोर्ड" else "Board", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("ALL") + ExamConstants.boards).forEach { b ->
                        SelectChip(label = b, selected = selectedBoard == b, onClick = { selectedBoard = b })
                    }
                }
                Text(text = if (copy.isHindi) "विषय" else "Subject", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("ALL") + ExamConstants.subjects).forEach { s ->
                        SelectChip(label = s, selected = selectedSubject == s, onClick = { selectedSubject = s })
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
