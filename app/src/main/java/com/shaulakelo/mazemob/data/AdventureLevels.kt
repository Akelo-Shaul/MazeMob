package com.shaulakelo.mazemob.data

/**
 * ADVENTURE MODE — 20 fixed levels with increasing *path complexity*.
 *
 * Complexity is controlled by the generator's [complexityFactor]:
 *   0.0 = pure DFS (long winding path, few dead ends) — easier
 *   1.0 = highly braided (many branches, lots of dead ends) — harder
 *
 * All levels use a FIXED grid size (13×12) so the visual difficulty
 * comes purely from path complexity, NOT from the maze being bigger.
 *
 * [targetSeconds]  — par time shown to the player
 * [maxTurns]       — shown as a challenge hint (not enforced)
 */

enum class Difficulty { EASY, MEDIUM, HARD, EXPERT }

data class AdventureLevel(
    val number: Int,
    val label: String,
    val seed: Long,
    val complexityFactor: Float, // 0.0 = simple path, 1.0 = very complex
    val targetSeconds: Int,
    val maxTurns: Int,
    val difficulty: Difficulty
)

object AdventureLevels {
    // Fixed grid for all adventure levels — complexity drives difficulty, not size
    const val ROWS = 13
    const val COLS =12

    val all: List<AdventureLevel> = listOf(
        // ── EASY (1-5) ────────────────────────────────────────────────────────
        AdventureLevel(1,  "Warm Up",        1001L, 0.10f, 120, 30,  Difficulty.EASY),
        AdventureLevel(2,  "First Turn",     1002L, 0.15f, 110, 35,  Difficulty.EASY),
        AdventureLevel(3,  "Winding Roads",  1003L, 0.20f, 100, 40,  Difficulty.EASY),
        AdventureLevel(4,  "Getting Tricky", 1004L, 0.25f,  90, 45,  Difficulty.EASY),
        AdventureLevel(5,  "Branching Out",  1005L, 0.30f,  85, 50,  Difficulty.EASY),

        // ── MEDIUM (6-10) ─────────────────────────────────────────────────────
        AdventureLevel(6,  "Crossroads",     2001L, 0.38f,  80, 55,  Difficulty.MEDIUM),
        AdventureLevel(7,  "Dead Ends",      2002L, 0.44f,  75, 60,  Difficulty.MEDIUM),
        AdventureLevel(8,  "False Paths",    2003L, 0.50f,  70, 65,  Difficulty.MEDIUM),
        AdventureLevel(9,  "Many Choices",   2004L, 0.55f,  65, 70,  Difficulty.MEDIUM),
        AdventureLevel(10, "The Maze Grows", 2005L, 0.60f,  60, 75,  Difficulty.MEDIUM),

        // ── HARD (11-15) ──────────────────────────────────────────────────────
        AdventureLevel(11, "Deep Forest",    3001L, 0.65f,  55, 80,  Difficulty.HARD),
        AdventureLevel(12, "Labyrinth",      3002L, 0.70f,  50, 85,  Difficulty.HARD),
        AdventureLevel(13, "Tangled Web",    3003L, 0.74f,  45, 90,  Difficulty.HARD),
        AdventureLevel(14, "No Shortcuts",   3004L, 0.78f,  40, 95,  Difficulty.HARD),
        AdventureLevel(15, "Lost & Found",   3005L, 0.82f,  35, 100, Difficulty.HARD),

        // ── EXPERT (16-20) ────────────────────────────────────────────────────
        AdventureLevel(16, "The Gauntlet",   4001L, 0.86f,  30, 110, Difficulty.EXPERT),
        AdventureLevel(17, "Endless Turns",  4002L, 0.89f,  27, 120, Difficulty.EXPERT),
        AdventureLevel(18, "Mind Bender",    4003L, 0.92f,  24, 130, Difficulty.EXPERT),
        AdventureLevel(19, "Grand Labyrinth",4004L, 0.95f,  21, 145, Difficulty.EXPERT),
        AdventureLevel(20, "The Final Maze", 4005L, 1.00f,  18, 160, Difficulty.EXPERT)
    )

    fun byNumber(n: Int): AdventureLevel? = all.firstOrNull{ it.number == n }
    val maxLevel: Int get() = all.size
}