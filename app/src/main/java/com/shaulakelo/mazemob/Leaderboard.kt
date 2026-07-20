package com.shaulakelo.mazemob

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaulakelo.mazemob.leaderboard.AdventureEntry
import com.shaulakelo.mazemob.leaderboard.DailyEntry
import com.shaulakelo.mazemob.leaderboard.LeaderboardState
import com.shaulakelo.mazemob.viewmodel.GameViewModel

private val LbDark  = Color(0xFF0D0D1A)
private val LbNavy  = Color(0xFF1A1A2E)
private val LbBlue  = Color(0xFF2196F3)
private val LbGold  = Color(0xFFFFC107)
private val LbGreen = Color(0xFF4CAF50)

/**
 * Public Adventure leaderboard: levels completed → total stars → fastest total
 * time. The Daily board isn't here — it lives inside the Daily Challenge screen
 * (see [DailyLeaderboardList]).
 */
@Composable
fun LeaderboardScreen(
    onHome: () -> Unit,
    vm: GameViewModel = viewModel()
) {
    val board by vm.adventureBoard.collectAsStateWithLifecycle()
    val myUid by vm.myUid.collectAsStateWithLifecycle()
    val nickname by vm.nickname.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refreshAdventureBoard() }

    Column(
        modifier = Modifier.fillMaxSize().background(LbDark).systemBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onHome) {
                Icon(Icons.Default.Home, contentDescription = "Home", tint = Color.White)
            }
            Text(
                "🏅  Adventure Ranks",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            Text(
                nickname,
                color = LbGold,
                fontSize = 12.sp,
                modifier = Modifier
                    .background(LbGold.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        BoardBody(
            state = board,
            emptyText = "No Adventure runs recorded yet.\nComplete a level to appear here.",
            header = { AdventureHeaderRow() }
        ) { index, entry ->
            AdventureRow(rank = index + 1, entry = entry, isMe = entry.uid == myUid)
        }
    }
}

/**
 * Today's Daily Challenge board, embedded in the Daily screen once the player has
 * finished (their own row is highlighted, which doubles as their result readout).
 */
@Composable
fun DailyLeaderboardList(
    state: LeaderboardState<DailyEntry>,
    myUid: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().background(LbDark)) {
        Text(
            "🏅  Today's Ranks",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
        )
        BoardBody(
            state = state,
            emptyText = "Nobody has finished today's daily yet.\nBe the first!",
            header = { DailyHeaderRow() }
        ) { index, entry ->
            DailyRow(rank = index + 1, entry = entry, isMe = entry.uid == myUid)
        }
    }
}

/** Shared loading / error / empty / list handling for both boards. */
@Composable
private fun <T> BoardBody(
    state: LeaderboardState<T>,
    emptyText: String,
    header: @Composable () -> Unit,
    row: @Composable (Int, T) -> Unit
) {
    when (state) {
        is LeaderboardState.Loading -> Box(
            Modifier.fillMaxSize(), contentAlignment = Alignment.Center
        ) { CircularProgressIndicator(color = LbBlue) }

        is LeaderboardState.Error -> Box(
            Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center
        ) {
            Text(
                "Couldn't load the leaderboard.\n${state.message}",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }

        is LeaderboardState.Ready -> {
            if (state.entries.isEmpty()) {
                Box(
                    Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center
                ) {
                    Text(
                        emptyText,
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column {
                    header()
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(state.entries) { i, e -> row(i, e) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyHeaderRow() {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        HeaderCell("#", Modifier.width(28.dp))
        HeaderCell("Player", Modifier.weight(1f))
        HeaderCell("Time", Modifier.width(52.dp))
        HeaderCell("Turns", Modifier.width(44.dp))
        HeaderCell("★", Modifier.width(28.dp))
    }
}

@Composable
private fun DailyRow(rank: Int, entry: DailyEntry, isMe: Boolean) {
    RowShell(isMe) {
        RankText(rank)
        Text(
            entry.name,
            color = if (isMe) LbGreen else Color.White,
            fontSize = 14.sp,
            fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            formatLb(entry.timeSeconds),
            color = Color.White, fontSize = 13.sp,
            fontFamily = FontFamily.Monospace, modifier = Modifier.width(52.dp)
        )
        Text(
            entry.turns.toString(),
            color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp,
            modifier = Modifier.width(44.dp)
        )
        Text(
            entry.stars.toString(),
            color = LbGold, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(28.dp)
        )
    }
}

@Composable
private fun AdventureHeaderRow() {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        HeaderCell("#", Modifier.width(28.dp))
        HeaderCell("Player", Modifier.weight(1f))
        HeaderCell("Lvls", Modifier.width(40.dp))
        HeaderCell("★", Modifier.width(36.dp))
        HeaderCell("Time", Modifier.width(56.dp))
    }
}

@Composable
private fun AdventureRow(rank: Int, entry: AdventureEntry, isMe: Boolean) {
    RowShell(isMe) {
        RankText(rank)
        Text(
            entry.name,
            color = if (isMe) LbGreen else Color.White,
            fontSize = 14.sp,
            fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            entry.levelsCompleted.toString(),
            color = LbBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(40.dp)
        )
        Text(
            entry.totalStars.toString(),
            color = LbGold, fontSize = 13.sp, modifier = Modifier.width(36.dp)
        )
        Text(
            formatLb(entry.totalTimeSeconds),
            color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp,
            fontFamily = FontFamily.Monospace, modifier = Modifier.width(56.dp)
        )
    }
}

@Composable
private fun HeaderCell(label: String, modifier: Modifier) {
    Text(label, color = Color.White.copy(alpha = 0.4f), fontSize = 11.sp, modifier = modifier)
}

@Composable
private fun RowShell(isMe: Boolean, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isMe) LbGreen.copy(alpha = 0.15f) else LbNavy,
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { content() }
}

@Composable
private fun RankText(rank: Int) {
    val medal = when (rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> rank.toString()
    }
    Text(
        medal,
        color = Color.White.copy(alpha = 0.75f),
        fontSize = if (rank <= 3) 15.sp else 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.width(28.dp)
    )
}

private fun formatLb(secs: Int) = "%d:%02d".format(secs / 60, secs % 60)
