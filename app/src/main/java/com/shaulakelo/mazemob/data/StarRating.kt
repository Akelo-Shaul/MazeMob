package com.shaulakelo.mazemob.data

/**
 * Star rating for an Adventure level clear — the mastery signal that drives
 * replay.  Derived from the level's existing pacing targets (targetSeconds,
 * maxTurns) already defined in [AdventureLevel]:
 *
 *   3★ = beat BOTH the target time and the max-turns budget
 *   2★ = beat exactly ONE of them
 *   1★ = solved (met neither)
 *
 * Always at least 1 once the maze is solved.
 */
object StarRating {
    const val MAX = 3

    fun stars(elapsedSeconds: Int, turns: Int, targetSeconds: Int, maxTurns: Int): Int {
        var earned = 1
        if (elapsedSeconds <= targetSeconds) earned++
        if (turns <= maxTurns) earned++
        return earned.coerceIn(1, MAX)
    }
}
