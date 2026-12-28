package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppCopy
import com.example.data.Squad
import com.example.data.SquadMember
import com.example.data.SquadNudge
import com.example.data.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BentoCard
import com.example.ui.components.EmptyStateBento
import com.example.ui.components.MicroPill
import com.example.ui.components.RoyalGradientButton
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftTint
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningText
import com.example.ui.theme.WarningTint

@Composable
fun SquadHubScreen(
    copy: AppCopy,
    profile: UserProfile,
    squads: List<Squad>,
    members: List<SquadMember>,
    nudges: List<SquadNudge>,
    isSaving: Boolean,
    onCreateSquad: (name: String, maxMembers: Int, board: String) -> Unit,
    onJoinSquad: (code: String) -> Unit,
    onSendJagao: (member: SquadMember, message: String) -> Unit,
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    val activeSquad = squads.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = copy.mySquad, style = MaterialTheme.typography.headlineMedium)
                    if (activeSquad != null) {
                        MicroPill(
                            text = "${activeSquad.memberUids.size}/${activeSquad.maxMembers} Members",
                            bgColor = SoftTint,
                            textColor = RoyalBlue,
                        )
                    }
                }
            }

            if (activeSquad == null) {
                item {
                    EmptyStateBento(
                        drawableRes = R.drawable.img_squad_empty,
                        title = copy.emptySquadTitle,
                        subtitle = if (copy.isHindi) {
                            "4-5 दोस्तों का स्क्वाड बनाएँ, एक दूसरे को जगाएँ और वीकली रैंकिंग जीतें।"
                        } else {
                            "Form a 4-5 member study squad, send Jagao nudges, and climb the weekly board."
                        },
                        ctaText = copy.createSquad,
                        onCtaClick = { showCreateDialog = true },
                    )
                }
                item {
                    OutlinedButton(
                        onClick = { showJoinDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, RoyalBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("join_squad_button"),
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = RoyalBlue)
                        Spacer(Modifier.width(8.dp))
                        Text(copy.joinSquad, color = RoyalBlue)
                    }
                }
            } else {
                // Squad Summary Card
                item {
                    BentoCard(contentPadding = PaddingValues(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = activeSquad.name, style = MaterialTheme.typography.headlineSmall)
                                Text(text = activeSquad.board, style = MaterialTheme.typography.bodyMedium)
                            }
                            Surface(shape = RoundedCornerShape(12.dp), color = WarningTint) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${activeSquad.streakDays}d",
                                        style = MaterialTheme.typography.labelLarge.copy(color = WarningText, fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SoftTint,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("INVITE CODE", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                                    Text(
                                        text = activeSquad.inviteCode,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            color = RoyalBlue,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                                Button(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Join my MahaMarathon Squad '${activeSquad.name}'! Code: ${activeSquad.inviteCode}")
                                        }
                                        context.startActivity(Intent.createChooser(share, "Invite to Squad"))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Invite")
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MicroPill("Avg: ${activeSquad.avgFirstAttemptScore.toInt()}%")
                            MicroPill("Completion: ${(activeSquad.completionRatio * 100).toInt()}%")
                            MicroPill("Pts: ${activeSquad.weeklyPoints.toInt()}", bgColor = WarningTint, textColor = WarningText)
                        }
                    }
                }

                // Live Member Scoreboard & Jagao Nudge
                item {
                    Text(
                        text = if (copy.isHindi) "स्क्वाड स्कोरबोर्ड" else "Live Scoreboard",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                items(members, key = { it.id }) { member ->
                    val isMe = member.userId == profile.userId
                    BentoCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarBadge(member.displayName, sizeDp = 42)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isMe) "${member.displayName} (You)" else member.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "1st Attempt: ${member.firstAttemptScore.toInt()}% • ${member.completedTestsCount} tests",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                                )
                            }
                            if (!isMe) {
                                Button(
                                    onClick = {
                                        onSendJagao(
                                            member,
                                            if (copy.isHindi) "उठ भाई! मैराथन टेस्ट शुरू हो गया!" else "Wake up! Marathon test waiting for you!",
                                        )
                                    },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = WarningTint, contentColor = WarningText),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("jagao_button_${member.userId}"),
                                ) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(copy.jagao, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }
                }

                if (nudges.isNotEmpty()) {
                    item {
                        Text(
                            text = if (copy.isHindi) "ताज़ा जगाओ अलर्ट" else "Recent Jagao Nudges",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(nudges.take(8), key = { it.id }) { n ->
                        BentoCard(containerColor = WarningTint, borderColor = WarningAmber.copy(alpha = 0.35f), contentPadding = PaddingValues(12.dp)) {
                            Text(text = "${n.fromUserName}: ${n.message}", style = MaterialTheme.typography.bodyMedium.copy(color = WarningText))
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var maxSize by remember { mutableIntStateOf(5) }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = Color.White,
            title = { Text(copy.createSquad) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Squad Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("create_squad_name_input"),
                    )
                    Text("Max Members", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("4 Members", maxSize == 4, { maxSize = 4 }, Modifier.weight(1f))
                        SelectChip("5 Members", maxSize == 5, { maxSize = 5 }, Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                RoyalGradientButton(
                    text = "Create",
                    onClick = {
                        if (name.trim().length >= 2) {
                            showCreateDialog = false
                            onCreateSquad(name.trim(), maxSize, profile.board)
                        }
                    },
                    isLoading = isSaving,
                    testTag = "confirm_create_squad_btn",
                )
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showJoinDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            containerColor = Color.White,
            title = { Text(copy.joinSquad) },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(6) },
                    label = { Text("6-Digit Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("join_squad_code_input"),
                )
            },
            confirmButton = {
                RoyalGradientButton(
                    text = "Join",
                    onClick = {
                        showJoinDialog = false
                        onJoinSquad(code)
                    },
                    isLoading = isSaving,
                    testTag = "confirm_join_squad_btn",
                )
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") }
            },
        )
    }
}
