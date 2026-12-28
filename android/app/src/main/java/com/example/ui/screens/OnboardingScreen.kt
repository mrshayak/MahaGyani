package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExamConstants
import com.example.ui.components.BentoCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.RoyalGradientButton
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.CardBorder
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    isHindi: Boolean,
    onToggleLang: () -> Unit,
    isSaving: Boolean,
    onSave: (name: String, board: String, classLevel: String, medium: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName.ifBlank { "" }) }
    var board by remember { mutableStateOf("CBSE") }
    var classLevel by remember { mutableStateOf("Class 12") }
    var medium by remember { mutableStateOf(if (isHindi) "hi" else "en") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isHindi) "त्वरित सेटअप" else "Quick Setup",
                    style = MaterialTheme.typography.headlineMedium,
                )
                LanguageTogglePill(isHindi = isHindi, onToggle = onToggleLang)
            }

            BentoCard {
                Text(
                    text = if (isHindi) "आपका नाम" else "Your Name",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    placeholder = { Text(if (isHindi) "जैसे आरव वर्मा" else "e.g. Aarav Verma") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RoyalBlue,
                        unfocusedBorderColor = CardBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input"),
                )
            }

            BentoCard {
                Text(
                    text = if (isHindi) "बोर्ड / परीक्षा" else "Board / Exam",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExamConstants.boards.forEach { item ->
                        SelectChip(
                            label = item,
                            selected = board == item,
                            onClick = { board = item },
                        )
                    }
                }
            }

            BentoCard {
                Text(
                    text = if (isHindi) "कक्षा" else "Class",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExamConstants.classes.forEach { item ->
                        SelectChip(
                            label = item,
                            selected = classLevel == item,
                            onClick = { classLevel = item },
                        )
                    }
                }
            }

            BentoCard {
                Text(
                    text = if (isHindi) "माध्यम" else "Study Medium",
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("en" to "English", "hi" to "हिंदी", "both" to "Both").forEach { (id, label) ->
                        SelectChip(
                            label = label,
                            selected = medium == id,
                            onClick = { medium = id },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            RoyalGradientButton(
                text = if (isHindi) "डैशबोर्ड खोलें" else "Start Marathon",
                onClick = {
                    onSave(
                        name.trim().ifBlank { initialName.ifBlank { "Student" } },
                        board,
                        classLevel,
                        medium,
                    )
                },
                isLoading = isSaving,
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                testTag = "onboarding_submit_button",
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun SelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SoftTint else Color.White,
        border = BorderStroke(1.2.dp, if (selected) RoyalBlue else CardBorder),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (selected) RoyalBlue else TextSecondary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}
