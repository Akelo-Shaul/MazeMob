package com.shaulakelo.mazemob.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shaulakelo.mazemob.data.Achievement
import com.shaulakelo.mazemob.data.Achievements
import com.shaulakelo.mazemob.data.AdventureLevel
import com.shaulakelo.mazemob.data.AdventureLevels
import com.shaulakelo.mazemob.data.Maze
import com.shaulakelo.mazemob.data.MazeShape
import com.shaulakelo.mazemob.data.StarRating
import com.shaulakelo.mazemob.data.UserPreferences
import com.shaulakelo.mazemob.engine.MazeGenerator
import com.shaulakelo.mazemob.feedback.GameFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class GameViewModel(application: Application) : AndroidViewModel(application) {
    val prefs = UserPreferences(application)

    // Tactile + audible "juice" for turns and wins.
    private val feedback = GameFeedback(application).apply {
        soundEnabled = !prefs.isSoundMuted
    }

    // ── Maze state ────────────────────────────────────────────────────────────

    private val _maze = MutableStateFlow<Maze?>(null)
    val maze: StateFlow<Maze?> = _maze.asStateFlow()

    private val _adventureLevel = MutableStateFlow<AdventureLevel?>(null)
    val adventureLevel: StateFlow<AdventureLevel?> = _adventureLevel.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _solved = MutableStateFlow(false)
    val solved: StateFlow<Boolean> = _solved.asStateFlow()

    /** Stars earned on the just-solved Adventure level (0 = classic / not solved). */
    private val _lastStars = MutableStateFlow(0)
    val lastStars: StateFlow<Int> = _lastStars.asStateFlow()

    // ── Timer ─────────────────────────────────────────────────────────────────

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private var timerJob: Job? = null

    // ── Turn / mistake tracking ────────────────────────────────────────────────

    private val _turnCount = MutableStateFlow(0)
    val  turnCount: StateFlow<Int> = _turnCount.asStateFlow()

    private var hadWrongTurn = false

    // ── Gems (soft currency) ────────────────────────────────────────────────────

    private val _gems = MutableStateFlow(prefs.gems)
    val gems: StateFlow<Int> = _gems.asStateFlow()

    /** Add [amount] gems (persisted + reflected in the HUD). */
    fun addGems(amount: Int) {
        prefs.addGems(amount)
        _gems.value = prefs.gems
    }

    // ── Ad-free window (bought with gems) ───────────────────────────────────────

    private val _adsFreeUntil = MutableStateFlow(prefs.adsFreeUntil)
    val adsFreeUntil: StateFlow<Long> = _adsFreeUntil.asStateFlow()

    /** True right now if a paid ad-free window is still active. */
    fun isAdFree(): Boolean = prefs.isAdFree()

    /**
     * Spend [AD_FREE_COST] gems to suppress ads for [AD_FREE_DURATION_HOURS].
     * Extends any remaining window rather than shortening it. Returns false (no-op)
     * if the player can't afford it.
     */
    fun purchaseAdFree(): Boolean {
        if (prefs.gems < AD_FREE_COST) return false
        addGems(-AD_FREE_COST)
        val base = maxOf(System.currentTimeMillis(), prefs.adsFreeUntil)
        prefs.adsFreeUntil = base + AD_FREE_DURATION_MS
        _adsFreeUntil.value = prefs.adsFreeUntil
        return true
    }

    // ── Sound/music state (hot-reads from prefs) ───────────────────────────────

    private val _isSoundMuted = MutableStateFlow(prefs.isSoundMuted)
    val isSoundMuted: StateFlow<Boolean> = _isSoundMuted.asStateFlow()

    private val _isMusicMuted = MutableStateFlow(prefs.isMusicMuted)
    val isMusicMuted: StateFlow<Boolean> =_isMusicMuted.asStateFlow()

    // ── Newly unlocked achievement (shown as a toast/snackbar) ────────────────

    private val _newAchievement = MutableStateFlow<Achievement?>(null)
    val newAchievement: StateFlow<Achievement?> = _newAchievement.asStateFlow()

    // ── Current mode ──────────────────────────────────────────────────────────

    private var currentMode: String = "adventure"
    private var currentLevel: Int = 1

    companion object {
        // Every shape appears in Classic so it isn't always a square.
        private val CLASSIC_SHAPES = listOf(
            MazeShape.Square,
            MazeShape.Circle,
            MazeShape.Diamond
        )

        // Starter gems granted for finishing the first-time tutorial.
        const val TUTORIAL_REWARD_GEMS = 10

        // Gems earned per Classic maze solved.
        const val CLASSIC_REWARD_GEMS = 1

        // Ad-free purchase: spend this many gems to suppress ads for the window.
        const val AD_FREE_COST = 50
        const val AD_FREE_DURATION_HOURS = 24
        private const val AD_FREE_DURATION_MS = AD_FREE_DURATION_HOURS * 60L * 60L * 1000L

        // A tiny, always-identical square maze for the FTUE — small enough to
        // solve in a couple of gestures, fixed seed so coaching is predictable.
        private const val TUTORIAL_SEED = 20260709L

        // ── Daily Challenge ──────────────────────────────────────────────────
        // Fixed size/difficulty so everyone plays the same puzzle each day.
        private const val DAILY_ROWS = 15
        private const val DAILY_COLS = 15
        // Star thresholds for the daily (it isn't an AdventureLevel).
        const val DAILY_TARGET_SECONDS = 120
        const val DAILY_MAX_TURNS = 45
        // Gems granted for the first daily completion of the day.
        const val DAILY_REWARD_GEMS = 5
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Load
    // ═════════════════════════════════════════════════════════════════════════

    /** Adventure = fixed levels with progression */
    fun loadAdventureLevel(levelNumber: Int) {
        currentMode = "adventure"
        currentLevel = levelNumber
        val spec = AdventureLevels.byNumber(levelNumber) ?: return
        _adventureLevel.value = spec
        generateMaze(
            rows = spec.rows,
            cols = spec.cols,
            seed = spec.seed,
            riverBias = spec.riverBias,
            braidFactor = spec.braidFactor,
            shape = spec.shape
        )
    }

    /** Tutorial (FTUE) = a tiny fixed square maze used only by the onboarding
     *  screen. Kept separate from Adventure/Classic so completing it doesn't
     *  touch stars, achievements, best-times or ads — see [completeTutorial]. */
    fun loadTutorialMaze() {
        currentMode = "tutorial"
        _adventureLevel.value = null
        generateMaze(
            rows = 6,
            cols = 6,
            seed = TUTORIAL_SEED,
            riverBias = 0.55f,
            braidFactor = 0f,
            shape = MazeShape.Square
        )
    }

    // ── Daily Challenge ────────────────────────────────────────────────────────

    /** Today's date key, "yyyyMMdd", used as both the maze seed and completion key. */
    fun todayKey(): String {
        val c = Calendar.getInstance()
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)
        return "%04d%02d%02d".format(y, m, d)
    }

    /** The shape rotates by day so the daily isn't always a square. */
    private fun dailyShape(seed: Long): MazeShape =
        CLASSIC_SHAPES[(seed % CLASSIC_SHAPES.size).toInt()]

    /** True if today's Daily Challenge has already been completed. */
    fun isDailyDoneToday(): Boolean = prefs.isDailyDone(todayKey())

    /** Daily = one deterministic maze per date (same for everyone), scored once. */
    fun loadDailyMaze() {
        currentMode = "daily"
        currentLevel = 0
        _adventureLevel.value = null
        val seed = todayKey().toLong()
        generateMaze(
            rows = DAILY_ROWS,
            cols = DAILY_COLS,
            seed = seed,
            riverBias = 0.70f,
            braidFactor = 0.10f,
            shape = dailyShape(seed)
        )
    }

    /** Classic = random maze, no progression. Pinned to an easy-tier difficulty
     *  so it never feels harder than early Adventure. A random shape is chosen
     *  each round so Classic mixes every silhouette and concentric maze. */
    fun loadClassicMaze() {
        currentMode = "classic"
        _adventureLevel.value = null
        generateMaze(
            rows = 15,
            cols = 15,
            seed = null,
            riverBias = 0.70f,
            braidFactor = 0.12f,
            shape = CLASSIC_SHAPES.random()
        )
    }

    // ═════════════════════════════════════════════════════════════════════════
    // Solve / reset
    // ═════════════════════════════════════════════════════════════════════════

    fun onMazeSolved() {
        stopTimer()
        _solved.value = true

        val elapsed = _elapsedSeconds.value

        if (currentMode == "tutorial") {
            // FTUE: grant starter gems once, mark onboarding done. No stars,
            // achievements, best-times or ads.
            if (!prefs.hasSeenOnboarding) {
                prefs.hasSeenOnboarding = true
                addGems(TUTORIAL_REWARD_GEMS)
            }
            feedback.onWin()
            return
        }

        if (currentMode == "daily") {
            val stars = StarRating.stars(elapsed, _turnCount.value, DAILY_TARGET_SECONDS, DAILY_MAX_TURNS)
            _lastStars.value = stars
            val key = todayKey()
            // Score only the first completion of the day (single scored attempt).
            if (!prefs.isDailyDone(key)) {
                prefs.recordDaily(key, stars, elapsed)
                addGems(DAILY_REWARD_GEMS)
            }
            feedback.onWin()
            return
        }

        if (currentMode == "adventure") {
            prefs.completeAdventureLevel(currentLevel)
            prefs.updateBestTime(currentLevel, elapsed)
            val spec = _adventureLevel.value
            _lastStars.value = if (spec != null) {
                StarRating.stars(elapsed, _turnCount.value, spec.targetSeconds, spec.maxTurns)
            } else 0
            prefs.updateStars(currentLevel, _lastStars.value)
            checkAchievements(elapsed)
        } else {
            // Classic completions
            prefs.classicCompletedCount++
            addGems(CLASSIC_REWARD_GEMS)
            if (prefs.classicCompletedCount >= 5)  tryUnlock("classic_5")
            if (prefs.classicCompletedCount >= 20) tryUnlock("classic_20")
            if (elapsed <= 60)      tryUnlock("speed_60")
            if (elapsed <= 30)      tryUnlock("speed_30")
            if (!hadWrongTurn)      tryUnlock("no_mistakes")
            tryUnlock("first_solve")
        }

        // Night owl
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (hour >= 0 && hour < 4) tryUnlock("night_owl")

        feedback.onWin()
    }

    fun resetSolvedFlag() { _solved.value = false }

    /** Dismiss the tutorial without a reward (user tapped Skip). */
    fun skipTutorial() {
        stopTimer()
        prefs.hasSeenOnboarding = true
    }

    fun recordWrongTurn() { hadWrongTurn = true }

    fun incrementTurnCount() { _turnCount.value++; feedback.onTurn() }

    // ═════════════════════════════════════════════════════════════════════════
    // Internal
    // ═════════════════════════════════════════════════════════════════════════
    private fun generateMaze(
        rows: Int, cols: Int,
        seed: Long?,
        riverBias: Float,
        braidFactor: Float,
        shape: MazeShape
    ) {
        _isGenerating.value = true
        _maze.value = null
        _solved.value = false
        _turnCount.value = 0
        _lastStars.value = 0
        hadWrongTurn = false
        stopTimer()

        viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) {
                MazeGenerator.generate(rows, cols, seed, riverBias, braidFactor, shape)
            }
            _maze.value = generated
            _isGenerating.value = false
            startTimer()
        }
    }

    private fun startTimer() {
        _elapsedSeconds.value = 0
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1_000)
                _elapsedSeconds.value++
            }
        }
    }

    private fun stopTimer() { timerJob?.cancel(); timerJob = null }

    private fun checkAchievements(elapsed: Int) {
        tryUnlock("first_solve")
        if (currentLevel >= 5)  tryUnlock("lvl5_complete")
        if (currentLevel >= 10) tryUnlock("lvl10_complete")
        if (currentLevel >= 15) tryUnlock("lvl15_complete")
        if (currentLevel >= 20) tryUnlock("lvl20_complete")
        if (elapsed <= 30)      tryUnlock("speed_30")
        if (elapsed <= 60)      tryUnlock("speed_60")
        if (!hadWrongTurn)      tryUnlock("no_mistakes")
    }

    private fun tryUnlock(id: String) {
        if (!prefs.isAchievementUnlocked(id)) {
            prefs.unlockAchievement(id)
            _newAchievement.value = Achievements.byId(id)
        }
    }

    fun clearNewAchievement() { _newAchievement.value = null }

    override fun onCleared() {
        super.onCleared()
        stopTimer()
        feedback.release()
    }

}