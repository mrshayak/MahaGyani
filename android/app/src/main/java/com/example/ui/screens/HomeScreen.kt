package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppCopy
import com.example.data.BroadcastAlert
import com.example.data.CachedTest
import com.example.data.UserProfile
import com.example.ui.components.BentoCard
import com.example.ui.components.CopyrightFooter
import com.example.ui.components.EmptyStateBento
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.MicroPill
import com.example.ui.components.VerifiedPill
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.MahaTheme
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBlueLight
import com.example.ui.theme.SoftTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningText
import com.example.ui.theme.WarningTint

@Composable
fun HomeScreen(
    profile: UserProfile,
    copy: AppCopy,
    publishedTests: List<CachedTest>,
    broadcastAlerts: List<BroadcastAlert>,
    unreadInboxCount: Int,
    onToggleLang: () -> Unit,
    onOpenCreator: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenRevisionBank: () -> Unit,
    onOpenSquad: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenInbox: () -> Unit,
    onSelectTest: (CachedTest) -> Unit,
) {
    val c = MahaTheme.colors
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_marathon)
    } else null
    val pinned = publishedTests.filter { it.pinned }.take(5)
    val recent = publishedTests.filterNot { it.pinned }.take(6)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Curved Midnight Indigo Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(c.headerGradientStart, c.headerGradientMid, c.headerGradientEnd)),
                            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                HeaderFrostedEmblem(size = 40.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (copy.isHindi) "नमस्ते, ${profile.displayName.substringBefore(" ")}" else "Hi, ${profile.displayName.substringBefore(" ")}",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${profile.board} • ${profile.classLevel}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color.White.copy(alpha = 0.85f),
                                        ),
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LanguageTogglePill(
                                    isHindi = copy.isHindi,
                                    onToggle = onToggleLang,
                                    onDark = true,
                                )
                                Box {
                                    IconButton(
                                        onClick = onOpenInbox,
                                        modifier = Modifier.testTag("home_inbox_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Notifications,
                                            contentDescription = copy.inbox,
                                            tint = Color.White,
                                        )
                                    }
                                    if (unreadInboxCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = WarningAmber,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 6.dp, end = 6.dp)
                                                .size(16.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = unreadInboxCount.coerceAtMost(9).toString(),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        // Streak & XP Bar
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${profile.streakDays}d ${copy.streak}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            }
                            Surface(
                                onClick = onOpenLeaderboard,
                                shape = RoundedCornerShape(50),
                                color = Color.White,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Leaderboard,
                                        contentDescription = null,
                                        tint = RoyalBlue,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = copy.leaderboard,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = RoyalBlue,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Broadcast Alert Ticker (if admin published one)
            broadcastAlerts.firstOrNull { it.boardFilter == "ALL" || it.boardFilter == profile.board }?.let { alert ->
                item {
                    BentoCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        containerColor = WarningTint,
                        borderColor = WarningAmber.copy(alpha = 0.45f),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = "Exam alert",
                                tint = WarningText,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.titleSmall.copy(color = WarningText),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = alert.body,
                                    style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Hero Action Card
            item {
                BentoCard(
                    onClick = onOpenCreator,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("home_hero_create_card"),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = R.drawable.img_hero_marathon,
                            contentDescription = "Create marathon test",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 7.5f),
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, TextPrimary.copy(alpha = 0.72f)),
                                    ),
                                )
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = copy.createTest,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(
                                    text = if (copy.isHindi) "YouTube लिंक या PDF • स्मार्ट डुप्लीकेट मर्ज" else "YouTube Link or PDF • Smart Merge",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color.White.copy(alpha = 0.88f),
                                    ),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = RoyalBlue,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Instant Start Bento 2x2 Grid
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = copy.instantStart,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InstantTile(
                            icon = Icons.Filled.AutoAwesome,
                            title = copy.createTest,
                            subtitle = copy.createSub,
                            tint = RoyalBlue,
                            bg = SoftTint,
                            onClick = onOpenCreator,
                            modifier = Modifier.weight(1f),
                            testTag = "tile_create",
                        )
                        InstantTile(
                            icon = Icons.Filled.MenuBook,
                            title = copy.browseLibrary,
                            subtitle = copy.browseSub,
                            tint = RoyalBlueDeep,
                            bg = SoftTint,
                            onClick = onOpenLibrary,
                            modifier = Modifier.weight(1f),
                            testTag = "tile_library",
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InstantTile(
                            icon = Icons.Filled.Bookmark,
                            title = copy.revisionBank,
                            subtitle = copy.revisionSub,
                            tint = WarningText,
                            bg = WarningTint,
                            onClick = onOpenRevisionBank,
                            modifier = Modifier.weight(1f),
                            testTag = "tile_revision",
                        )
                        InstantTile(
                            icon = Icons.Filled.Groups,
                            title = copy.mySquad,
                            subtitle = copy.squadSub,
                            tint = RoyalBlue,
                            bg = SoftTint,
                            onClick = onOpenSquad,
                            modifier = Modifier.weight(1f),
                            testTag = "tile_squad",
                        )
                    }
                }
            }

            // Pinned Marathons
            if (pinned.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PushPin, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(text = copy.pinnedMarathons, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                items(pinned, key = { "pin_${it.id}" }) { test ->
                    TestSummaryCard(
                        test = test,
                        onClick = { onSelectTest(test) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }

            // Recent / Community Tests
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = copy.recentTests, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (copy.isHindi) "सब देखें" else "See all",
                        style = MaterialTheme.typography.labelMedium.copy(color = RoyalBlue),
                        modifier = Modifier
                            .clickable(onClick = onOpenLibrary)
                            .padding(vertical = 4.dp, horizontal = 6.dp),
                    )
                }
            }

            if (publishedTests.isEmpty()) {
                item {
                    EmptyStateBento(
                        drawableRes = R.drawable.img_library_empty,
                        title = copy.emptyLibraryTitle,
                        subtitle = if (copy.isHindi) {
                            "कोई भी YouTube मैराथन लिंक या PDF अपलोड करके तुरंत टेस्ट बनाएँ।"
                        } else {
                            "Paste any YouTube marathon link or PDF notes to generate your first smart-merged test."
                        },
                        ctaText = copy.emptyLibraryCta,
                        onCtaClick = onOpenCreator,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            } else {
                items(recent.ifEmpty { pinned }, key = { "rec_${it.id}" }) { test ->
                    TestSummaryCard(
                        test = test,
                        onClick = { onSelectTest(test) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }

            item { CopyrightFooter() }
        }
    }
}

@Composable
private fun InstantTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    BentoCard(
        onClick = onClick,
        modifier = modifier.testTag(testTag),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TestSummaryCard(
    test: CachedTest,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BentoCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MicroPill(text = test.board)
                    MicroPill(text = test.subject, bgColor = CanvasBg, textColor = TextSecondary)
                    if (test.verified) VerifiedPill()
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = test.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SoftTint,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Open test", tint = RoyalBlue)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MicroPill(text = "${test.uniqueCount} Qs", bgColor = SoftTint, textColor = RoyalBlue)
            if (test.duplicatesMergedCount > 0) {
                MicroPill(
                    text = "${test.duplicatesMergedCount} Merged",
                    bgColor = WarningTint,
                    textColor = WarningText,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "${test.playsCount} plays",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
            )
        }
    }
}
