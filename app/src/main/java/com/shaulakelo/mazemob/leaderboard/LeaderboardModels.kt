package com.shaulakelo.mazemob.leaderboard

/** One row of the Daily Challenge leaderboard (ranked by fastest time). */
data class DailyEntry(
    val uid: String = "",
    val name: String = "",
    val timeSeconds: Int = 0,
    val turns: Int = 0,
    val stars: Int = 0
)

/**
 * One row of the Adventure leaderboard (ranked by levels completed, then total
 * stars, then fastest total time).
 */
data class AdventureEntry(
    val uid: String = "",
    val name: String = "",
    val levelsCompleted: Int = 0,
    val totalStars: Int = 0,
    val totalTimeSeconds: Int = 0,
    val totalTurns: Int = 0
)

/** Async state for a leaderboard fetch. */
sealed interface LeaderboardState<out T> {
    data object Loading : LeaderboardState<Nothing>
    data class Ready<T>(val entries: List<T>) : LeaderboardState<T>
    data class Error(val message: String) : LeaderboardState<Nothing>
}
