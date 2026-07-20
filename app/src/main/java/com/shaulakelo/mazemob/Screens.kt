package com.shaulakelo.mazemob

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaulakelo.mazemob.ads.ConsentManager
import com.shaulakelo.mazemob.ads.InterstitialAdManager
import com.shaulakelo.mazemob.data.Achievement
import com.shaulakelo.mazemob.data.Achievements
import com.shaulakelo.mazemob.data.AdventureLevel
import com.shaulakelo.mazemob.data.AdventureLevels
import com.shaulakelo.mazemob.data.Difficulty
import com.shaulakelo.mazemob.viewmodel.GameViewModel
import kotlinx.coroutines.delay

// ── Color Palette ───────────────────────────────────────────────────────────────────
private val BgDark   = Color(0xFF0D0D1A)
private val BgCream  = Color(0xFFF5F5F0)
private val NavyDark = Color(0xFF1A1A2E)
private val NavyMid  = Color(0xFF666680)
private val Blue     = Color(0xFF2196F3)
private val Gold     = Color(0xFFFFC107)
private val Green    = Color(0xFF4CAF50)
private val Orange   = Color(0xFFFF9800)
private val Red      = Color(0xFFF44336)
private val Purple   = Color(0xFF9C27B0)


// ═════════════════════════════════════════════════════════════════════════════
// SPLASH SCREEN
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val alpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 800),
        label = "splash_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "splash_scale"
    )

    LaunchedEffect(Unit) {
        delay(2_000)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0D0D1A), Color(0xFF1A1A2E)))
            )
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ){
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(scale).alpha(alpha)
        ) {
            Text("🌀", fontSize = 72.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "MAZE MOB",
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                letterSpacing = 6.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Find your way",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.6f)
            )
        }
    }

}


// ═════════════════════════════════════════════════════════════════════════════
// HOME SCREEN
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun HomeScreen(
    onClassic: () -> Unit,
    onAdventure: () -> Unit,
    onDaily: () -> Unit,
    onLeaderboard: () -> Unit,
    onAchievements: () -> Unit,
    vm: GameViewModel = viewModel()
) {
    val soundMuted by vm.isSoundMuted.collectAsStateWithLifecycle()
    val musicMuted by vm.isMusicMuted.collectAsStateWithLifecycle()
    val gems by vm.gems.collectAsStateWithLifecycle()
    val dailyDone = vm.isDailyDoneToday()
    var showSettings by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? Activity

    if (showSettings) {
        SettingsDialog(
            activity = activity,
            vm = vm,
            onDismiss = { showSettings = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgDark, NavyDark)))
            .systemBarsPadding()
    ) {
        // Gem balance top-left
        GemChip(
            gems = gems,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        )

        // Leaderboard + Settings, top-right
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onLeaderboard) {
                Icon(
                    Icons.Default.Leaderboard,
                    contentDescription = "Leaderboard",
                    tint = Color.White
                )
            }
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🌀", fontSize = 72.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "MAZE MOB",
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                letterSpacing = 6.sp
            )
            Text(
                text = "Trace your way through",
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.padding(bottom = 52.dp)
            )
            // Adventure (levels)
            HomeButton(
                label = "🗺️  Adventure",
                subtitle = "Pick up where you left off",
                color = Blue,
                onClick = onAdventure,
            )
            Spacer(Modifier.height(16.dp))
            // Classic (random)
            HomeButton(
                label =  "🎲  Classic",
                subtitle = "Random maze, pure skill",
                color = Orange,
                onClick = onClassic,
                outlined = true
            )
            Spacer(Modifier.height(16.dp))
            // Daily Challenge
            HomeButton(
                label = "📅  Daily Challenge",
                subtitle = if (dailyDone) "Done today — come back tomorrow" else "New maze every day",
                color = Green,
                onClick = onDaily,
                outlined = true
            )
        }
    }
}

@Composable
private fun HomeButton(
    label: String,
    subtitle: String,
    color: Color,
    onClick: () -> Unit,
    outlined: Boolean = false
) {
    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.width(280.dp).height(68.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
            border = androidx.compose.foundation.BorderStroke(2.dp, color)
        ) {
            ButtonContent(label, subtitle, color)
        }
    } else {
        Button(
            onClick = onClick,
            modifier = Modifier.width(280.dp).height(68.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color)
        ) {
            ButtonContent(label, subtitle, Color.White)
        }
    }
}

/** Compact 💎 balance pill, reused on Home and the in-game HUD. */
@Composable
private fun GemChip(gems: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(Gold.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("💎", fontSize = 14.sp)
        Spacer(Modifier.width(5.dp))
        Text(
            text = gems.toString(),
            color = Gold,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ButtonContent(label: String, subtitle: String, textColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor)
        Text(subtitle, fontSize = 11.sp, color = textColor.copy(alpha = 0.75f))
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// ADVENTURE LEVEL SELECT
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun AdventureLevelSelectedScreen(
    onLevelSelected: (Int) -> Unit,
    onHome: () -> Unit,
    vm: GameViewModel = viewModel()
) {
    val lastCompleted = vm.prefs.lastCompletedAdventureLevel
    val nextLevel = vm.prefs.nextAdventureLevel

    Column(
        modifier = Modifier.fillMaxSize().background(BgDark).systemBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onHome) {
                Icon(Icons.Default.Home, contentDescription = "Home", tint = Color.White)
            }
            Text(
                text = "Adventure",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            Text(
                text = "Level $nextLevel",
                fontSize = 14.sp,
                color = Blue,
                modifier = Modifier
                    .background(Blue.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        // Resume banner
        if (lastCompleted > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .background(Blue.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .clickable { onLevelSelected(nextLevel) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "▶  Resume — Level $nextLevel",
                    color = Blue,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Text("Go →", color = Blue, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
        }

        // Level grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(AdventureLevels.all) { level ->
                val completed = level.number <= lastCompleted
                val unlocked = level.number <= nextLevel
                AdventureLevelCell(
                    level = level,
                    completed = completed,
                    unlocked = unlocked,
                    bestTime = if (completed) vm.prefs.getBestTime(level.number) else null,
                    stars = if (completed) vm.prefs.getStars(level.number) else 0,
                    onClick = { if (unlocked) onLevelSelected(level.number)}
                )
            }
        }
    }
}

@Composable
private fun AdventureLevelCell(
    level: AdventureLevel,
    completed: Boolean,
    unlocked: Boolean,
    bestTime: Int?,
    stars: Int,
    onClick: () -> Unit
) {
    val bg = when {
        completed -> Green
        unlocked -> when (level.difficulty) {
            Difficulty.EASY -> Green.copy(alpha = 0.6f)
            Difficulty.MEDIUM -> Orange.copy(alpha = 0.6f)
            Difficulty.HARD -> Red.copy(alpha = 0.6f)
            Difficulty.EXPERT -> Purple.copy(alpha = 0.6f)
        }
        else -> Color(0xFF2A2A3A)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .aspectRatio(1f)
            .background(bg, RoundedCornerShape(10.dp))
            .clickable(enabled = unlocked, onClick = onClick)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (!unlocked) "🔒" else level.number.toString(),
                color = Color.White,
                fontSize = if (!unlocked) 16.sp else 18.sp,
                fontWeight = FontWeight.Bold
            )
            if (completed) {
                Row(horizontalArrangement = Arrangement.Center) {
                    for (i in 0 until 3) {
                        Text(
                            text = "★",
                            fontSize = 9.sp,
                            color = if (i < stars) Gold else Color.White.copy(alpha = 0.35f)
                        )
                    }
                }
            }
            if (completed && bestTime != null) {
                Text(
                    text = "%d:%02d".format(bestTime / 60, bestTime % 60),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 9.sp
                )
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// ACHIEVEMENTS SCREEN
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun AchievementsScreen(
    onBack: () -> Unit,
    vm: GameViewModel = viewModel()
) {
    val unlocked = vm.prefs.allUnlockedAchievements()

    Column(
        modifier = Modifier.fillMaxSize().background(BgDark).systemBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.Home, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "🏆  Achievements",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            Text(
                text = "${unlocked.size}/${Achievements.all.size}",
                color = Gold,
                fontSize = 14.sp,
                modifier = Modifier
                    .background(Gold.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        //Best times section
        val bestTimes = AdventureLevels.all.mapNotNull { lvl ->
            val t = vm.prefs.getBestTime(lvl.number)
            if (t != null) Pair(lvl, t) else null
        }
        if (bestTimes.isNotEmpty()) {
            Text(
                text = "⏱  Best Times",
                color = Gold,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(130.dp)
            ) {
                items(bestTimes) { (lvl, time) ->
                    BestTimeCell(level = lvl.number, seconds = time)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Achievements list
        Text(
            text = "🎖  Awards",
            color = Gold,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(Achievements.all) { ach ->
                AchievementRow(ach = ach, unlocked = ach.id in unlocked)
            }
        }
    }
}

@Composable
private fun BestTimeCell(level: Int, seconds: Int) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(Gold.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        Text("Lvl $level", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            "%d:%02d".format(seconds / 60, seconds % 60),
            color = Color.White,
            fontSize = 14.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun AchievementRow(ach: Achievement, unlocked: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (unlocked) Color(0xFF1E3A1E) else Color(0xFF1E1E2E),
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (unlocked) ach.emoji else "🔒",
            fontSize = 28.sp,
            modifier = Modifier.padding(end = 12.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = ach.title,
                color = if (unlocked) Color.White else Color.White.copy(alpha = 0.4f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = ach.description,
                color = if (unlocked) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.25f),
                fontSize = 12.sp
            )
        }
        if (unlocked) {
            Text("✓", color = Green, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// GAME SCREEN  (used for both Adventure and Classic)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun GameScreen(
    mode: String,           // "adventure" | "classic"
    level: Int = 1,         // Adventure only
    onNext: () -> Unit,
    onHome: () -> Unit,
    onBack: () -> Unit,
    adManager: InterstitialAdManager,
    vm: GameViewModel = viewModel()
) {
    // Require two back presses to leave a game (no UI).
    DoubleBackHandler(onExit = onBack)

    val activity = LocalContext.current as? Activity
    val maze by vm.maze.collectAsStateWithLifecycle()
    val advLevel by vm.adventureLevel.collectAsStateWithLifecycle()
    val isGenerating by vm.isGenerating.collectAsStateWithLifecycle()
    val solved by vm.solved.collectAsStateWithLifecycle()
    val elapsed by vm.elapsedSeconds.collectAsStateWithLifecycle()
    val turnCount by vm.turnCount.collectAsStateWithLifecycle()
    val lastStars by vm.lastStars.collectAsStateWithLifecycle()
    val soundMuted by vm.isSoundMuted.collectAsStateWithLifecycle()
    val musicMuted by vm.isMusicMuted.collectAsStateWithLifecycle()
    val newAch by vm.newAchievement.collectAsStateWithLifecycle()
    val gems by vm.gems.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        SettingsDialog(
            activity = activity,
            vm = vm,
            onDismiss = { showSettings = false }
        )
    }

    // Load maze once
    LaunchedEffect(mode, level) {
        if (mode == "adventure") vm.loadAdventureLevel(level)
        else vm.loadClassicMaze()
    }

    // Win dialog
    if (solved) {
        WinDialog(
            elapsed = elapsed,
            turnCount = turnCount,
            stars = lastStars,
            advLevel = advLevel,
            onNext = {
                val proceed = {
                    vm.resetSolvedFlag()
                    onNext()
                }
                // Skip the interstitial entirely while a paid ad-free window is active.
                if (activity != null && !vm.isAdFree()) {
                    adManager.showIfReady(activity, proceed)
                } else {
                    proceed()
                }
            },
            onRetry = {
                vm.resetSolvedFlag()
                if (mode == "adventure") vm.loadAdventureLevel(level)
                else vm.loadClassicMaze()
            },
            onHome = { vm.resetSolvedFlag(); onHome() }
        )
    }

    // Achievement toast
    newAch?.let { ach ->
        LaunchedEffect(ach) {
            delay(3_000)
            vm.clearNewAchievement()
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .background(Color(0xFF1E3A1E), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Text(
                "${ach.emoji} Achievement unlocked: ${ach.title}",
                color = Color.White,
                fontSize = 13.sp
            )
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(BgCream).systemBarsPadding()
    ) {
        // ── Top HUD ───────────────────────────────────────────────────────────
        GameHud(
            mode = mode,
            advLevel = advLevel,
            elapsed = elapsed,
            turnCount = turnCount,
            gems = gems,
            onSettings = { showSettings = true },
            onHome = onHome,
            onReplay = {
                if (mode == "adventure") vm.loadAdventureLevel(level)
                else vm.loadClassicMaze()
            }
        )

        // ── Maze ──────────────────────────────────────────────────────────────
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val currentMaze = maze
            if (isGenerating || currentMaze == null) {
                CircularProgressIndicator(color = Blue)
            } else {
                val mazeModifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                // Pick the renderer/input for this maze's topology.
                val goalIsGem = mode == "classic"
                when (currentMaze) {
                    is com.shaulakelo.mazemob.data.MazeData -> MazeCanvas(
                        maze = currentMaze,
                        onSolved = { vm.onMazeSolved() },
                        onTurn = { vm.incrementTurnCount() },
                        modifier = mazeModifier,
                        goalIsGem = goalIsGem
                    )
                    is com.shaulakelo.mazemob.data.PolarMazeData -> PolarMazeCanvas(
                        maze = currentMaze,
                        onSolved = { vm.onMazeSolved() },
                        onTurn = { vm.incrementTurnCount() },
                        modifier = mazeModifier,
                        goalIsGem = goalIsGem
                    )
                }
            }
        }

        // ── Target info bar (Adventure only) ─────────────────────────────────
        advLevel?.let { lvl ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavyDark)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                InfoChip("🎯 Target", formatTime(lvl.targetSeconds), Gold)
                InfoChip("↩ Max Turns", lvl.maxTurns.toString(), Orange)
                InfoChip(
                    label = "↩ Turns Used",
                    value = turnCount.toString(),
                    color = if (turnCount > lvl.maxTurns) Red else Green
                )
            }
        }


    }

    // Celebratory confetti burst on win (drawn over the game, under the dialog).
    if (solved) {
        ConfettiOverlay(modifier = Modifier.fillMaxSize())
    }
}

// ── Game HUD ──────────────────────────────────────────────────────────────────
@Composable
private fun GameHud(
    mode: String,
    advLevel: AdventureLevel?,
    elapsed: Int,
    turnCount: Int,
    gems: Int,
    onSettings: () -> Unit,
    onHome: () -> Unit,
    onReplay: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NavyDark)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Home
        IconButton(onClick = onHome) {
            Icon(Icons.Default.Home, contentDescription = "Home", tint = Color.White)
        }

        // Gem balance
        GemChip(gems = gems)

        //Level label
        Text(
            text = advLevel?.let { "Lvl ${it.number} · ${it.label}" } ?: "Classic",
            color = Color.White,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )

        // Timer
        Text(
            text = formatTime(elapsed),
            color = Gold,
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace
        )

        // Replay
        IconButton(onClick = onReplay) {
            Icon(Icons.Default.Replay, contentDescription = "Replay", tint = Color.White)
        }

        // Settings
        IconButton(onClick = onSettings) {
            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
        Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

// ── Win dialog ────────────────────────────────────────────────────────────────

@Composable
private fun WinDialog(
    elapsed: Int,
    turnCount: Int,
    stars: Int,
    advLevel: AdventureLevel?,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onHome: () -> Unit
) {
    val beatTarget = advLevel != null && elapsed <= advLevel.targetSeconds
    val beatTurns  = advLevel != null && turnCount <= advLevel.maxTurns

    AlertDialog(
        onDismissRequest = {},
        containerColor = Color(0xFF1E1E3A),
        title = {
            Text(
                text = if (beatTarget && beatTurns) "🏆 Perfect!" else "🎉 Solved!",
                color = Gold,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // Stars (Adventure only) — the mastery payoff, revealed with a pop.
                if (advLevel != null) {
                    StarRow(
                        stars = stars,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                    )
                }
                StatRow("⏱ Time",   formatTime(elapsed),
                    if (advLevel != null && beatTarget) Green else Color.White)
                StatRow("↩ Turns", turnCount.toString(),
                    if (advLevel != null && beatTurns) Green else Color.White)
                advLevel?.let {
                    StatRow("🎯 Target", formatTime(it.targetSeconds), Color.White.copy(alpha = 0.5f))
                    StatRow("↩ Max",    it.maxTurns.toString(),       Color.White.copy(alpha = 0.5f))
                }
                // Classic pays out gems per solve.
                if (advLevel == null) {
                    StatRow("💎 Earned", "+${GameViewModel.CLASSIC_REWARD_GEMS}", Gold)
                }
            }
        },
        confirmButton = {
            Button(onClick = onNext, colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                Text("Next →")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onRetry) { Text("Retry", color = Color.White) }
                TextButton(onClick = onHome)  { Text("Home",  color = Color.White) }
            }
        }
    )
}

/** Three stars; earned ones are gold and pop in with a staggered bounce. */
@Composable
private fun StarRow(stars: Int, modifier: Modifier = Modifier, starSize: Int = 40) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until 3) {
            val earned = i < stars
            val scale = remember(stars, i) { Animatable(if (earned) 0f else 1f) }
            LaunchedEffect(stars, i) {
                if (earned) {
                    delay(110L * i)
                    scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
            }
            Text(
                text = "★",
                fontSize = starSize.sp,
                color = if (earned) Gold else Color.White.copy(alpha = 0.18f),
                modifier = Modifier
                    .scale(scale.value)
                    .padding(horizontal = 3.dp)
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
private fun formatTime(secs: Int) = "%02d:%02d".format(secs / 60, secs % 60)

// ── Settings dialog ───────────────────────────────────────────────────────────

@Composable
private fun SettingsDialog(
    activity: Activity?,
    vm: GameViewModel,
    onDismiss: () -> Unit
) {
    val showPrivacyChoices = activity?.let { ConsentManager.isPrivacyOptionsRequired(it) } == true
    val gems by vm.gems.collectAsStateWithLifecycle()
    val adsFreeUntil by vm.adsFreeUntil.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E3A),
        title = {
            Text("Settings", color = Gold, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NicknameRow(vm = vm)

                AdFreeRow(
                    gems = gems,
                    adsFreeUntil = adsFreeUntil,
                    onBuy = { vm.purchaseAdFree() }
                )

                if (showPrivacyChoices && activity != null) {
                    TextButton(
                        onClick = {
                            ConsentManager.showPrivacyOptionsForm(activity) { onDismiss() }
                        },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Privacy choices", color = Color.White, fontSize = 15.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Blue)
            }
        }
    )
}

/** Settings row: edit the public leaderboard nickname. */
@Composable
private fun NicknameRow(vm: GameViewModel) {
    val current by vm.nickname.collectAsStateWithLifecycle()
    var draft by remember(current) { mutableStateOf(current) }
    val changed = draft.trim() != current && draft.isNotBlank()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("🏅  Leaderboard name", color = Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(
            "Shown publicly to all players.",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp
        )
        OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= 16) draft = it },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Blue,
                unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                cursorColor = Blue
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (changed) {
            TextButton(
                onClick = { vm.setNickname(draft) },
                contentPadding = PaddingValues(0.dp)
            ) {
                Text("Save name", color = Blue, fontSize = 14.sp)
            }
        }
    }
}

/** Settings row: buy an ad-free window with gems, or show time remaining. */
@Composable
private fun AdFreeRow(
    gems: Int,
    adsFreeUntil: Long,
    onBuy: () -> Boolean
) {
    val now = System.currentTimeMillis()
    val active = now < adsFreeUntil
    val canAfford = gems >= GameViewModel.AD_FREE_COST

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("🚫  Remove ads", color = Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        if (active) {
            Text(
                "Ads off — ${formatRemaining(adsFreeUntil - now)} left",
                color = Green,
                fontSize = 13.sp
            )
            // Allow extending the window.
            Button(
                onClick = { onBuy() },
                enabled = canAfford,
                colors = ButtonDefaults.buttonColors(containerColor = Blue),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Extend +${GameViewModel.AD_FREE_DURATION_HOURS}h  ·  💎${GameViewModel.AD_FREE_COST}")
            }
        } else {
            Text(
                "Spend gems for ${GameViewModel.AD_FREE_DURATION_HOURS}h with no interstitial ads.",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 13.sp
            )
            Button(
                onClick = { onBuy() },
                enabled = canAfford,
                colors = ButtonDefaults.buttonColors(containerColor = Blue),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Turn off ads  ·  💎${GameViewModel.AD_FREE_COST}")
            }
            if (!canAfford) {
                Text(
                    "Need ${GameViewModel.AD_FREE_COST - gems} more 💎 (Classic solves earn gems)",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

/** "3h 12m" / "45m" from a positive millis duration. */
private fun formatRemaining(millis: Long): String {
    val totalMin = (millis / 60_000L).coerceAtLeast(0)
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}


