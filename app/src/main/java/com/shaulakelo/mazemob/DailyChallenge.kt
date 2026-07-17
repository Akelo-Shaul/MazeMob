package com.shaulakelo.mazemob

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.shaulakelo.mazemob.data.MazeData
import com.shaulakelo.mazemob.data.PolarMazeData
import com.shaulakelo.mazemob.viewmodel.GameViewModel

// Local palette (file-scoped, matches the rest of the app).
private val DcCream = Color(0xFFF5F5F0)
private val DcNavy  = Color(0xFF1A1A2E)
private val DcBlue  = Color(0xFF2196F3)
private val DcGold  = Color(0xFFFFC107)

/**
 * Phase 2.1 — Daily Challenge. One deterministic maze per date (same for everyone,
 * seeded by yyyyMMdd, shape rotates by day). A single scored attempt: the first
 * completion of the day locks in stars + time and awards gems.
 *
 * Once the daily is done — whether just now or on an earlier visit today — this
 * screen shows today's public leaderboard, with the player's own row highlighted
 * (that row is their result readout, so there's no separate result dialog).
 */
@Composable
fun DailyChallengeScreen(
    onHome: () -> Unit,
    vm: GameViewModel = viewModel()
) {
    val maze by vm.maze.collectAsStateWithLifecycle()
    val isGenerating by vm.isGenerating.collectAsStateWithLifecycle()
    val solved by vm.solved.collectAsStateWithLifecycle()
    val elapsed by vm.elapsedSeconds.collectAsStateWithLifecycle()
    val gems by vm.gems.collectAsStateWithLifecycle()
    val dailyBoard by vm.dailyBoard.collectAsStateWithLifecycle()
    val myUid by vm.myUid.collectAsStateWithLifecycle()

    // Whether today's daily was already done before we arrived — snapshot once so a
    // fresh win in this session still shows the board rather than reloading a maze.
    val alreadyDone = remember { vm.isDailyDoneToday() }

    // Already done → straight to today's board. Otherwise play; the board is loaded
    // by the ViewModel right after the score is submitted, so our row is present.
    LaunchedEffect(Unit) {
        if (alreadyDone) vm.refreshDailyBoard() else vm.loadDailyMaze()
    }

    // Require two back presses to leave (no UI).
    DoubleBackHandler(onExit = { vm.resetSolvedFlag(); onHome() })

    val showBoard = alreadyDone || solved

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DcCream)
            .systemBarsPadding()
    ) {
        // ── HUD ─────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DcNavy)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.resetSolvedFlag(); onHome() }) {
                Icon(Icons.Default.Home, contentDescription = "Home", tint = Color.White)
            }
            Text(
                "📅  Daily Challenge",
                color = Color.White,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("💎", fontSize = 14.sp)
                Spacer(Modifier.width(4.dp))
                Text(gems.toString(), color = DcGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (!showBoard) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        formatDaily(elapsed),
                        color = DcGold,
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // ── Body: the maze while playing, today's ranks once done ───────────
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (showBoard) {
                DailyLeaderboardList(state = dailyBoard, myUid = myUid)
            } else {
                val currentMaze = maze
                if (isGenerating || currentMaze == null) {
                    CircularProgressIndicator(color = DcBlue)
                } else {
                    val mazeModifier = Modifier.fillMaxSize().padding(16.dp)
                    when (currentMaze) {
                        is MazeData -> MazeCanvas(
                            maze = currentMaze,
                            onSolved = { vm.onMazeSolved() },
                            onTurn = { vm.incrementTurnCount() },
                            modifier = mazeModifier
                        )
                        is PolarMazeData -> PolarMazeCanvas(
                            maze = currentMaze,
                            onSolved = { vm.onMazeSolved() },
                            onTurn = { vm.incrementTurnCount() },
                            modifier = mazeModifier
                        )
                    }
                }
            }
        }
    }

    if (solved) {
        ConfettiOverlay(modifier = Modifier.fillMaxSize())
    }
}

private fun formatDaily(secs: Int) = "%02d:%02d".format(secs / 60, secs % 60)
