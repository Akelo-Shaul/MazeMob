package com.shaulakelo.mazemob

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
private val DcGreen = Color(0xFF4CAF50)

/**
 * Phase 2.1 — Daily Challenge. One deterministic maze per date (same for everyone,
 * seeded by yyyyMMdd, shape rotates by day). A single scored attempt: the first
 * completion of the day locks in stars + time and awards gems. Coming back the same
 * day shows that result instead of a fresh maze.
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
    val lastStars by vm.lastStars.collectAsStateWithLifecycle()
    val gems by vm.gems.collectAsStateWithLifecycle()

    // Whether today's daily was already done before we arrived — snapshot once so a
    // fresh win in this session still shows the result card rather than reloading.
    val alreadyDone = remember { vm.isDailyDoneToday() }

    // Only load a playable maze if it isn't already scored today.
    LaunchedEffect(Unit) { if (!alreadyDone) vm.loadDailyMaze() }

    // Require two back presses to leave (no UI).
    DoubleBackHandler(onExit = { vm.resetSolvedFlag(); onHome() })

    val showResult = alreadyDone || solved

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
                if (!showResult) {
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

        // ── Body ────────────────────────────────────────────────────────────
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (showResult) {
                DailyResultCard(
                    stars = if (solved) lastStars else vm.prefs.dailyStars,
                    timeSeconds = if (solved) elapsed else vm.prefs.dailyTimeSeconds,
                    earnedGems = if (solved && !alreadyDone) GameViewModel.DAILY_REWARD_GEMS else 0,
                    onHome = { vm.resetSolvedFlag(); onHome() }
                )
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

@Composable
private fun DailyResultCard(
    stars: Int,
    timeSeconds: Int,
    earnedGems: Int,
    onHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(24.dp)
            .background(DcNavy, RoundedCornerShape(24.dp))
            .padding(horizontal = 28.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("📅", fontSize = 48.sp)
        Text(
            "Today's Daily",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black
        )
        // Stars
        Row(horizontalArrangement = Arrangement.Center) {
            for (i in 0 until 3) {
                Text(
                    "★",
                    fontSize = 36.sp,
                    color = if (i < stars) DcGold else Color.White.copy(alpha = 0.18f),
                    modifier = Modifier.padding(horizontal = 3.dp)
                )
            }
        }
        Text(
            "Time  ${formatDaily(timeSeconds)}",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontFamily = FontFamily.Monospace
        )
        if (earnedGems > 0) {
            Text(
                "💎 +$earnedGems Gems",
                color = DcGold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            "Come back tomorrow for a new maze.",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onHome,
            modifier = Modifier.width(200.dp).height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DcGreen)
        ) {
            Text("Home", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

private fun formatDaily(secs: Int) = "%02d:%02d".format(secs / 60, secs % 60)