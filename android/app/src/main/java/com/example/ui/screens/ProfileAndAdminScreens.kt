package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.ByokSettings
import com.example.core.YouTubeUtils
import com.example.data.AppCopy
import com.example.data.CachedTest
import com.example.data.InboxAlert
import com.example.data.Squad
import com.example.data.UserProfile
import com.example.data.WeakSubjectInsight
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BentoCard
import com.example.ui.components.CopyrightFooter
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.MicroPill
import com.example.ui.components.RoyalGradientButton
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerTint
import com.example.ui.theme.MahaTheme
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SoftTint
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessTint
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningText
import com.example.ui.theme.WarningTint

@Composable
fun ProfileScreen(
    copy: AppCopy,
    profile: UserProfile,
    isAdminClaim: Boolean,
    themeMode: ThemeMode,
    weakSubjects: List<WeakSubjectInsight> = emptyList(),
    myTests: List<CachedTest>,
    inbox: List<InboxAlert>,
    onToggleLang: () -> Unit,
    onChangeTheme: (String) -> Unit,
    onOpenRevisionBank: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenByok: () -> Unit,
    onOpenMyTests: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
) {
    val c = MahaTheme.colors
    var footerTaps by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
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
                    Text(text = copy.navProfile, style = MaterialTheme.typography.headlineMedium)
                    LanguageTogglePill(isHindi = copy.isHindi, onToggle = onToggleLang)
                }
            }

            item {
                BentoCard(contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarBadge(profile.displayName, sizeDp = 56)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = profile.displayName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${profile.board} • ${profile.classLevel}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MicroPill(
                            text = "${profile.streakDays}d Streak",
                            bgColor = c.saffronSoft,
                            textColor = c.saffronText,
                        )
                        MicroPill(text = "${profile.testsCompleted} Tests")
                        MicroPill(text = "${profile.totalXp} XP", bgColor = c.successTint, textColor = c.success)
                    }
                }
            }

            // Theme Mode Switcher (System / Light / Dark)
            item {
                BentoCard {
                    Text(
                        text = if (copy.isHindi) "थीम (Midnight Indigo)" else "Appearance (Midnight Indigo)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip(
                            label = if (copy.isHindi) "सिस्टम" else "System",
                            selected = themeMode == ThemeMode.SYSTEM,
                            onClick = { onChangeTheme("system") },
                            modifier = Modifier.weight(1f),
                        )
                        SelectChip(
                            label = if (copy.isHindi) "लाइट" else "Light",
                            selected = themeMode == ThemeMode.LIGHT,
                            onClick = { onChangeTheme("light") },
                            modifier = Modifier.weight(1f),
                        )
                        SelectChip(
                            label = if (copy.isHindi) "डार्क" else "Dark",
                            selected = themeMode == ThemeMode.DARK,
                            onClick = { onChangeTheme("dark") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Weak Subjects Analytics (powered by Supabase)
            if (weakSubjects.isNotEmpty()) {
                item {
                    BentoCard {
                        Text(
                            text = if (copy.isHindi) "फोकस करें (कमज़ोर विषय)" else "Focus Areas (Analytics)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        weakSubjects.take(3).forEach { w ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(w.subject, style = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary))
                                MicroPill(
                                    text = "${w.avgAccuracy}% avg • ${w.totalWrongs} wrong",
                                    bgColor = if (w.avgAccuracy < 60) c.dangerTint else c.successTint,
                                    textColor = if (w.avgAccuracy < 60) c.danger else c.success,
                                )
                            }
                        }
                    }
                }
            }

            item {
                BentoCard {
                    Text(
                        text = if (copy.isHindi) "वीकली बैज" else "Weekly Badges",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val badges = profile.badges.ifEmpty { listOf("Marathon Starter") }
                        badges.take(3).forEach { badge ->
                            MicroPill(text = badge, bgColor = c.primaryContainer, textColor = c.primary)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileRowCard(
                        icon = Icons.Filled.AutoAwesome,
                        title = "${copy.publishedTests} (${myTests.size})",
                        onClick = onOpenMyTests,
                    )
                    ProfileRowCard(
                        icon = Icons.Filled.Bookmark,
                        title = copy.revisionBank,
                        onClick = onOpenRevisionBank,
                    )
                    ProfileRowCard(
                        icon = Icons.Filled.Notifications,
                        title = "${copy.inbox} (${inbox.count { !it.read }})",
                        onClick = onOpenInbox,
                    )
                    ProfileRowCard(
                        icon = Icons.Filled.EmojiEvents,
                        title = copy.leaderboard,
                        onClick = onOpenLeaderboard,
                    )
                    ProfileRowCard(
                        icon = Icons.Filled.Key,
                        title = copy.byokTitle,
                        onClick = onOpenByok,
                    )
                    if (isAdminClaim) {
                        ProfileRowCard(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = "Admin Portal",
                            onClick = onOpenAdmin,
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, c.danger.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(copy.signOut, color = c.danger)
                }
            }

            item {
                // Hidden 5-tap trigger on Profile footer opens the Admin PIN Gate
                CopyrightFooter(onTap = {
                    footerTaps++
                    if (footerTaps >= 5) {
                        footerTaps = 0
                        onOpenAdmin()
                    }
                })
            }
        }
    }
}

@Composable
private fun ProfileRowCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    val c = MahaTheme.colors
    BentoCard(onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(10.dp), color = c.primaryContainer, modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun MyPublishedTestsScreen(
    copy: AppCopy,
    tests: List<CachedTest>,
    onBack: () -> Unit,
    onTogglePublish: (CachedTest) -> Unit,
    onOpenTest: (CachedTest) -> Unit,
) {
    BackHandler { onBack() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 700.dp).fillMaxSize().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RoyalBlue)
                }
                Text(copy.publishedTests, style = MaterialTheme.typography.headlineSmall)
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (tests.isEmpty()) {
                    item {
                        BentoCard {
                            Text("No created tests yet. Use the Create tab to extract a YouTube marathon or PDF notes.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    items(tests, key = { it.id }) { t ->
                        BentoCard(onClick = { onOpenTest(t) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${t.uniqueCount} Qs • ${t.playsCount} plays • ${if (t.published) "Published" else "Draft"}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                                    )
                                }
                                Switch(
                                    checked = t.published,
                                    onCheckedChange = { onTogglePublish(t) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InboxScreen(
    copy: AppCopy,
    alerts: List<InboxAlert>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
) {
    BackHandler { onBack() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.widthIn(max = 700.dp).fillMaxSize().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RoyalBlue)
                }
                Text(copy.inbox, style = MaterialTheme.typography.headlineSmall)
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (alerts.isEmpty()) {
                    item {
                        BentoCard { Text("All caught up! Jagao nudges from your squad appear here.", style = MaterialTheme.typography.bodyMedium) }
                    }
                } else {
                    items(alerts, key = { it.id }) { a ->
                        BentoCard(
                            onClick = { if (!a.read) onMarkRead(a.id) },
                            containerColor = if (a.read) Color.White else WarningTint,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(a.title, style = MaterialTheme.typography.titleSmall)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(a.body, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ByokSetupScreen(
    copy: AppCopy,
    settings: ByokSettings,
    onBack: () -> Unit,
    onSave: (provider: String, gemini: String, openai: String, anthropic: String) -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var activeProvider by remember(settings.activeProvider) { mutableStateOf(settings.activeProvider) }
    var geminiKey by remember(settings.geminiKey) { mutableStateOf(settings.geminiKey) }
    var openaiKey by remember(settings.openaiKey) { mutableStateOf(settings.openaiKey) }
    var anthropicKey by remember(settings.anthropicKey) { mutableStateOf(settings.anthropicKey) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 700.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RoyalBlue)
                    }
                    Text(copy.byokTitle, style = MaterialTheme.typography.headlineSmall)
                }
            }

            item {
                BentoCard(containerColor = MahaTheme.colors.successTint, borderColor = MahaTheme.colors.success.copy(alpha = 0.4f)) {
                    Text("Server Gemini Free Quota Ready", style = MaterialTheme.typography.titleSmall.copy(color = MahaTheme.colors.success))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Use MahaGyani's built-in Server AI with daily free quota, OR plug in your own key below for unlimited BYOK extraction (never stored on server).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    SelectChip(
                        label = "Use Built-In Server Gemini (Free Quota)",
                        selected = activeProvider == "server_gemini" || activeProvider == "firebase_gemini",
                        onClick = { activeProvider = "server_gemini" },
                    )
                }
            }

            item {
                ByokProviderCard(
                    title = "Gemini (Free Tier BYOK)",
                    url = "https://aistudio.google.com/apikey",
                    selected = activeProvider == "gemini",
                    apiKey = geminiKey,
                    onSelect = { activeProvider = "gemini" },
                    onKeyChange = { geminiKey = it },
                    onOpenLink = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                    },
                )
            }
            item {
                ByokProviderCard(
                    title = "ChatGPT (OpenAI)",
                    url = "https://platform.openai.com/api-keys",
                    selected = activeProvider == "openai",
                    apiKey = openaiKey,
                    onSelect = { activeProvider = "openai" },
                    onKeyChange = { openaiKey = it },
                    onOpenLink = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://platform.openai.com/api-keys")))
                    },
                )
            }
            item {
                ByokProviderCard(
                    title = "Claude (Anthropic)",
                    url = "https://console.anthropic.com",
                    selected = activeProvider == "anthropic",
                    apiKey = anthropicKey,
                    onSelect = { activeProvider = "anthropic" },
                    onKeyChange = { anthropicKey = it },
                    onOpenLink = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.anthropic.com")))
                    },
                )
            }
            item {
                RoyalGradientButton(
                    text = "Save Provider Config",
                    onClick = {
                        onSave(activeProvider, geminiKey, openaiKey, anthropicKey)
                        onBack()
                    },
                    testTag = "save_byok_button",
                )
            }
        }
    }
}

@Composable
private fun ByokProviderCard(
    title: String,
    url: String,
    selected: Boolean,
    apiKey: String,
    onSelect: () -> Unit,
    onKeyChange: (String) -> Unit,
    onOpenLink: () -> Unit,
) {
    BentoCard(borderColor = if (selected) RoyalBlue else Color(0xFFE2E8F0)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectChip(label = title, selected = selected, onClick = onSelect)
            IconButton(onClick = onOpenLink) {
                Icon(Icons.Filled.OpenInNew, contentDescription = "Get API key", tint = RoyalBlue)
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = apiKey,
            onValueChange = onKeyChange,
            label = { Text("Paste API Key (saved locally)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(url, style = MaterialTheme.typography.labelSmall.copy(color = RoyalBlue))
    }
}

@Composable
fun AdminPortalScreen(
    isAdminClaim: Boolean,
    tests: List<CachedTest>,
    squads: List<Squad>,
    onToggleVerified: (CachedTest) -> Unit,
    onTogglePinned: (CachedTest) -> Unit,
    onDeleteTest: (String) -> Unit,
    onSendBroadcast: (title: String, body: String, board: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val c = MahaTheme.colors
    var broadcastTitle by remember { mutableStateOf("") }
    var broadcastBody by remember { mutableStateOf("") }
    var boardFilter by remember { mutableStateOf("ALL") }

    if (!isAdminClaim) {
        AlertDialog(
            onDismissRequest = onBack,
            containerColor = c.surface,
            title = { Text("Admin Access Required", color = c.textPrimary) },
            text = {
                Text(
                    "Admin privileges require a verified Firebase Custom Claim (admin: true). Sign out and back in after your claim is granted.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = onBack) { Text("Close", color = c.primary) }
            },
        )
        return
    }

    val totalMerged = tests.sumOf { it.duplicatesMergedCount }
    val totalPlays = tests.sumOf { it.playsCount }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 820.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RoyalBlue)
                    }
                    Text("Admin Command Center", style = MaterialTheme.typography.headlineSmall)
                }
            }

            // KPIs
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BentoCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                        Text("Cached Tests", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Text("${tests.size}", style = MaterialTheme.typography.headlineSmall.copy(color = RoyalBlue))
                    }
                    BentoCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                        Text("Total Plays", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Text("$totalPlays", style = MaterialTheme.typography.headlineSmall.copy(color = SuccessGreen))
                    }
                    BentoCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                        Text("Dupes Merged", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Text("$totalMerged", style = MaterialTheme.typography.headlineSmall.copy(color = WarningText))
                    }
                }
            }

            // Broadcast Exam Alert
            item {
                BentoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = RoyalBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Broadcast Exam Alert", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = broadcastTitle,
                        onValueChange = { broadcastTitle = it.take(90) },
                        label = { Text("Alert Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = broadcastBody,
                        onValueChange = { broadcastBody = it.take(260) },
                        label = { Text("Alert Message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ALL", "CBSE", "Bihar Board", "NEET").forEach { b ->
                            SelectChip(b, boardFilter == b, { boardFilter = b })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    RoyalGradientButton(
                        text = "Send Broadcast",
                        onClick = {
                            if (broadcastTitle.isNotBlank() && broadcastBody.isNotBlank()) {
                                onSendBroadcast(broadcastTitle, broadcastBody, boardFilter)
                                broadcastTitle = ""
                                broadcastBody = ""
                            }
                        },
                        testTag = "admin_send_broadcast_btn",
                    )
                }
            }

            // Moderation Queue & Cached Vault
            item { Text("Moderation Queue & Vault (${tests.size})", style = MaterialTheme.typography.titleMedium) }
            items(tests, key = { "adm_${it.id}" }) { t ->
                BentoCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall)
                            Text("${t.board} • ${t.uniqueCount} Qs • ${t.playsCount} plays", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        }
                        Row {
                            IconButton(onClick = { onToggleVerified(t) }) {
                                Icon(Icons.Filled.Verified, contentDescription = "Verify", tint = if (t.verified) SuccessGreen else TextSecondary)
                            }
                            IconButton(onClick = { onTogglePinned(t) }) {
                                Icon(Icons.Filled.PushPin, contentDescription = "Pin", tint = if (t.pinned) RoyalBlue else TextSecondary)
                            }
                            IconButton(onClick = { onDeleteTest(t.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = DangerRed)
                            }
                        }
                    }
                }
            }

            item {
                BentoCard {
                    Text("Active Squads (${squads.size}) • Weekly Reset", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text("Auto-reset cron: Sunday 12:00 AM IST (${YouTubeUtils.nextSundayCountdownLabel()} remaining)", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
