package com.shaulakelo.mazemob

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.android.gms.ads.MobileAds
import com.shaulakelo.mazemob.ads.ConsentManager
import com.shaulakelo.mazemob.ads.InterstitialAdManager
import com.shaulakelo.mazemob.data.AdventureLevels
import com.shaulakelo.mazemob.ui.theme.MazeMobTheme
import com.shaulakelo.mazemob.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {

    private lateinit var interstitialAdManager: InterstitialAdManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        interstitialAdManager = InterstitialAdManager(applicationContext)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MazeApp(interstitialAdManager)
                }
            }
        }

        ConsentManager.gatherConsent(this) {
            MobileAds.initialize(this) {
                interstitialAdManager.loadAd()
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
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val DAILY = "daily"
    const val LEADERBOARD = "leaderboard"
    const val CLASSIC = "classic"
    const val ADVENTURE_SELECT = "adventure_select"
    const val ACHIEVEMENTS = "achievements"
    const val CLASSIC_GAME = "classic_game"
    const val ADVENTURE_GAME = "adventure_game/{level}"

    fun adventureGame(level: Int ) = "adventure_game/$level"
}

@Composable
fun MazeApp(interstitialAdManager: InterstitialAdManager) {
    val navController = rememberNavController()

    // Shared ViewModel across all screens so prefs/state are consistent
    val vm: GameViewModel = viewModel()

    NavHost(navController = navController, startDestination = Routes.SPLASH) {

        // ── Splash ────────────────────────────────────────────────────────────
        composable(Routes.SPLASH) {
            SplashScreen( onFinished = {
                // First launch → run the tutorial; afterwards go straight Home.
                val next = if (vm.prefs.hasSeenOnboarding) Routes.HOME else Routes.ONBOARDING
                navController.navigate(next) {
                    popUpTo(Routes.SPLASH) { inclusive = true}
                }
            })
        }

        // ── Onboarding (first-time tutorial) ───────────────────────────────────
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onDone = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
                vm = vm
            )
        }

        // ── Home ──────────────────────────────────────────────────────────────
        composable(Routes.HOME) {
            HomeScreen(
                onClassic = { navController.navigate(Routes.CLASSIC_GAME) },
                onAdventure = { navController.navigate(Routes.ADVENTURE_SELECT) },
                onDaily = { navController.navigate(Routes.DAILY) },
                onLeaderboard = { navController.navigate(Routes.LEADERBOARD) },
                onAchievements = { navController.navigate(Routes.ACHIEVEMENTS) },
                vm = vm
            )
        }

        // ── Daily Challenge ────────────────────────────────────────────────────
        composable(Routes.DAILY) {
            DailyChallengeScreen(
                onHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                vm = vm
            )
        }

        // ── Leaderboard ────────────────────────────────────────────────────────
        composable(Routes.LEADERBOARD) {
            LeaderboardScreen(
                onHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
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
                onBack = { navController.popBackStack() },
                adManager = interstitialAdManager,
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
            val maxLevel = AdventureLevels.maxLevel
            val nextLevel = (level + 1).coerceAtMost(maxLevel)

            GameScreen(
                mode   = "adventure",
                level  = level,
                onNext = {
                    if (level < maxLevel) {
                        navController.navigate(Routes.adventureGame(nextLevel)) {
                            popUpTo(Routes.ADVENTURE_SELECT)
                        }
                    } else {
                        // All levels complete — go home
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    }
                },
                onHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                onBack = { navController.popBackStack() },
                adManager = interstitialAdManager,
                vm     = vm
            )
        }
    }
}