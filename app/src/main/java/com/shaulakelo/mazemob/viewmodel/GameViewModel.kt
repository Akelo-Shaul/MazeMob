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
import com.shaulakelo.mazemob.data.UserPreferences
import com.shaulakelo.mazemob.engine.MazeGenerator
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

    // ── Maze state ────────────────────────────────────────────────────────────

    private val _maze = MutableStateFlow<Maze?>(null)
    val maze: StateFlow<Maze?> = _maze.asStateFlow()

    private val _adventureLevel = MutableStateFlow<AdventureLevel?>(null)
    val adventureLevel: StateFlow<AdventureLevel?> = _adventureLevel.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _solved = MutableStateFlow(false)
    val solved: StateFlow<Boolean> = _solved.asStateFlow()

    // ── Timer ─────────────────────────────────────────────────────────────────

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private var timerJob: Job? = null

    // ── Turn / mistake tracking ────────────────────────────────────────────────

    private val _turnCount = MutableStateFlow(0)
    val  turnCount: StateFlow<Int> = _turnCount.asStateFlow()

    private var hadWrongTurn = false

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

    private companion object {
        // Every shape appears in Classic so it isn't always a square.
        val CLASSIC_SHAPES = listOf(
            MazeShape.Square,
            MazeShape.Circle,
            MazeShape.Diamond
        )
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

        if (currentMode == "adventure") {
            prefs.completeAdventureLevel(currentLevel)
            prefs.updateBestTime(currentLevel, elapsed)
            checkAchievements(elapsed)
        } else {
            // Classic completions
            prefs.classicCompletedCount++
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
    }

    fun resetSolvedFlag() { _solved.value = false }

    fun recordWrongTurn() { hadWrongTurn = true }

    fun incrementTurnCount() { _turnCount.value++ }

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
    }

}