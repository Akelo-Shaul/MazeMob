package com.shaulakelo.mazemob

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shaulakelo.mazemob.data.MazeData
import com.shaulakelo.mazemob.data.PolarMazeData
import com.shaulakelo.mazemob.viewmodel.GameViewModel

// Local palette (Screens.kt keeps its own private copy).
private val OnbCream = Color(0xFFF5F5F0)
private val OnbNavy  = Color(0xFF1A1A2E)
private val OnbBlue  = Color(0xFF2196F3)
private val OnbGold  = Color(0xFFFFC107)
private val OnbGreen = Color(0xFF4CAF50)

/**
 * First-time-user tutorial. Runs once, right after the splash and before Home.
 * Teaches drag-to-trace on a tiny fixed maze; a guaranteed early win grants
 * starter gems ([GameViewModel.TUTORIAL_REWARD_GEMS]). Skippable (no reward).
 *
 * [onDone] navigates on to Home — called on both Continue (after the win) and Skip.
 */
@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    vm: GameViewModel = viewModel()
) {
    val maze by vm.maze.collectAsStateWithLifecycle()
    val isGenerating by vm.isGenerating.collectAsStateWithLifecycle()
    val solved by vm.solved.collectAsStateWithLifecycle()
    val gems by vm.gems.collectAsStateWithLifecycle()

    // Kick off the tutorial maze once.
    LaunchedEffect(Unit) { vm.loadTutorialMaze() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OnbCream)
            .systemBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Coaching header ─────────────────────────────────────────────
            OnboardingHeader()

            // ── Tutorial maze ───────────────────────────────────────────────
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val currentMaze = maze
                if (isGenerating || currentMaze == null) {
                    CircularProgressIndicator(color = OnbBlue)
                } else {
                    val mazeModifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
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

        // Skip — only meaningful before the win.
        if (!solved) {
            TextButton(
                onClick = { vm.skipTutorial(); onDone() },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) {
                Text("Skip", color = OnbNavy.copy(alpha = 0.6f), fontSize = 14.sp)
            }
        }

        // Win → confetti + reward panel.
        if (solved) {
            ConfettiOverlay(modifier = Modifier.fillMaxSize())
            RewardPanel(
                gemsAwarded = GameViewModel.TUTORIAL_REWARD_GEMS,
                totalGems = gems,
                onContinue = { vm.resetSolvedFlag(); onDone() }
            )
        }
    }
}

@Composable
private fun OnboardingHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(OnbNavy)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Welcome to Maze Mob 🌀",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        TutorialStep("①", "Press and hold the glowing ", "green dot")
        TutorialStep("②", "Drag to ", "trace a path")
        TutorialStep("③", "Reach the ", "red goal 🎯", " — walls block you")
    }
}

@Composable
private fun TutorialStep(
    number: String,
    lead: String,
    highlight: String,
    trail: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(number, color = OnbGold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(
            buildString { append(lead); append(highlight); append(trail) },
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun RewardPanel(
    gemsAwarded: Int,
    totalGems: Int,
    onContinue: () -> Unit
) {
    // Pop-in for the reward card.
    val scale = remember { Animatable(0.7f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .scale(scale.value)
                .padding(32.dp)
                .background(OnbNavy, RoundedCornerShape(24.dp))
                .padding(horizontal = 28.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("🎉", fontSize = 52.sp)
            Text(
                "You solved it!",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                "That's all there is to it — now you're ready.",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            // Gem reward
            Row(
                modifier = Modifier
                    .background(OnbGold.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("💎", fontSize = 28.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "+$gemsAwarded Gems",
                        color = OnbGold,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "Balance: $totalGems 💎",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier.width(220.dp).height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = OnbGreen)
            ) {
                Text("Let's play →", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
