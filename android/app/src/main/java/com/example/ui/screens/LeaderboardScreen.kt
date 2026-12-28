package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.YouTubeUtils
import com.example.data.AppCopy
import com.example.data.LeaderboardEntry
import com.example.ui.components.BentoCard
import com.example.ui.components.MicroPill
import com.example.ui.theme.BronzePodium
import com.example.ui.theme.CanvasBg
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SilverPodium
import com.example.ui.theme.SoftTint
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningText
import com.example.ui.theme.WarningTint

@Composable
fun LeaderboardScreen(
    copy: AppCopy,
    topSquads: List<LeaderboardEntry>,
    toppers: List<LeaderboardEntry>,
    creators: List<LeaderboardEntry>,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(1) } // 0=Squads, 1=Toppers, 2=Creators
    val activeList = when (tab) {
        0 -> topSquads
        1 -> toppers
        else -> creators
    }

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
                .widthIn(max = 700.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = RoyalBlue)
                    }
                    Text(text = copy.leaderboard, style = MaterialTheme.typography.headlineSmall)
                }
                MicroPill(
                    text = "${YouTubeUtils.nextSundayCountdownLabel()} left",
                    bgColor = WarningTint,
                    textColor = WarningText,
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(copy.topSquads, tab == 0, { tab = 0 }, Modifier.weight(1f))
                SelectChip(copy.weeklyToppers, tab == 1, { tab = 1 }, Modifier.weight(1f))
                SelectChip(copy.topCreators, tab == 2, { tab = 2 }, Modifier.weight(1f))
            }

            Spacer(Modifier.height(14.dp))
            LazyColumn(
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (activeList.isEmpty()) {
                    item {
                        BentoCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("Weekly rankings start fresh!", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Complete your first attempt on any marathon test to appear here. ${copy.weeklyReset}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(activeList, key = { _, e -> e.id }) { idx, entry ->
                        val rankColor = when (idx) {
                            0 -> GoldPodium
                            1 -> SilverPodium
                            2 -> BronzePodium
                            else -> SoftTint
                        }
                        val rankTextColor = if (idx < 3) Color.White else RoyalBlue
                        BentoCard(contentPadding = PaddingValues(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(rankColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = rankTextColor,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = when (tab) {
                                            0 -> "${entry.board} • ${(entry.completionRatio * 100).toInt()}% squad done"
                                            1 -> "${entry.board} • ${entry.accuracy.toInt()}% 1st attempt"
                                            else -> "${entry.publishedTests} tests • ${entry.totalPlays} plays"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                                    )
                                }
                                MicroPill(
                                    text = "${entry.points.toInt()} pts",
                                    bgColor = SoftTint,
                                    textColor = RoyalBlue,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
