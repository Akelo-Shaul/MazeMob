package com.shaulakelo.mazemob

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shaulakelo.mazemob.ui.theme.MazeMobTheme
import com.shaulakelo.mazemob.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Make status bar icons dark so they're visible on light screens
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
//            MazeMobTheme {
//                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
//                    Greeting(
//                        name = "Android",
//                        modifier = Modifier.padding(innerPadding)
//                    )
//                }
//            }
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MazeApp()
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MazeMobTheme {
        Greeting("Android")
    }
}

private object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val CLASSIC = "classic"
    const val ADVENTURE_SELECT = "adventure_select"
    const val ACHIEVEMENTS = "achievements"
    const val CLASSIC_GAME = "classic_game"
    const val ADVENTURE_GAME = "adventure_game/{level}"

    fun adventureGame(level: Int ) = "adventure_game/$level"
}

@Composable
fun MazeApp() {
    val navController = rememberNavController()

    // Shared ViewModel across all screens so prefs/state are consistent
    val vm: GameViewModel = viewModel()

    NavHost(navController = navController, startDestination = Routes.SPLASH) {

        // ── Splash ────────────────────────────────────────────────────────────
        composable(Routes.SPLASH) {
            SplashScreen( onFinished = {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.SPLASH) { inclusive = true}
                }
            })
        }

        // ── Home ──────────────────────────────────────────────────────────────
        composable(Routes.HOME) {
            HomeScreen(
                onClassic = { navController.navigate(Routes.CLASSIC_GAME) },
                onAdventure = { navController.navigate(Routes.ADVENTURE_SELECT) },
                onAchievements = { navController.navigate(Routes.ACHIEVEMENTS) },
                vm = vm
            )
        }

        // ── Adventure level select ─────────────────────────────────────────────
        composable(Routes.ADVENTURE_SELECT) {
            AdventureLevelSelectedScreen(
                onLevelSelected = { level ->
                    navController.navigate(Routes.adventureGame(level))
                },
                onHome = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
                vm = vm
            )
        }

        // ── Achievements ──────────────────────────────────────────────────────
        composable(Routes.ACHIEVEMENTS) {
            AchievementsScreen(
                onBack = { navController.popBackStack() },
                vm     = vm
            )
        }

        // ── Classic game (random maze) ─────────────────────────────────────────
        composable(Routes.CLASSIC_GAME) {
            GameScreen(
                mode   = "classic",
                onNext = {
                    // Classic: just load another random maze (stay on same screen)
                    navController.navigate(Routes.CLASSIC_GAME) {
                        popUpTo(Routes.CLASSIC_GAME) { inclusive = true }
                    }
                },
                onHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                vm     = vm
            )
        }

        // ── Adventure game (specific level) ───────────────────────────────────
        composable(
            route     = Routes.ADVENTURE_GAME,
            arguments = listOf(
                navArgument("level") { type = NavType.IntType; defaultValue = 1 }
            )
        ) { backStack ->
            val level = backStack.arguments?.getInt("level") ?: 1
            val nextLevel = (level + 1).coerceAtMost(20)

            GameScreen(
                mode   = "adventure",
                level  = level,
                onNext = {
                    if (level < 20) {
                        navController.navigate(Routes.adventureGame(nextLevel)) {
                            popUpTo(Routes.ADVENTURE_SELECT)
                        }
                    } else {
                        // All levels complete — go home
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                },
                onHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                vm     = vm
            )
        }
    }
}