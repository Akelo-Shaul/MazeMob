package com.shaulakelo.mazemob.data

/**
 * All possible achievements in the game.
 * [id]          — stable key stored in SharedPreferences
 * [title]       — display name
 * [description] — what the player did to earn it
 * [emoji]       — icon shown in the achievements screen
 */
data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val emoji: String
)

object Achievements {
    val all: List<Achievement> = listOf(
        // ── Progress ──────────────────────────────────────────────────────────
        Achievement("first_solve",    "First Steps",      "Complete your very first maze",            "🎯"),
        Achievement("lvl5_complete",  "Getting Warmed Up","Complete Adventure level 5",               "🔥"),
        Achievement("lvl10_complete", "Halfway There",    "Complete Adventure level 10",              "⭐"),
        Achievement("lvl15_complete", "Deep Diver",       "Complete Adventure level 15",              "🌊"),
        Achievement("lvl20_complete", "Maze Master",      "Complete all 20 Adventure levels",         "🏆"),

        // ── Speed ─────────────────────────────────────────────────────────────
        Achievement("speed_30",  "Speed Demon",    "Solve any maze in under 30 seconds",        "⚡"),
        Achievement("speed_60",  "Quick Thinker",  "Solve any maze in under 60 seconds",        "🚀"),
        Achievement("no_mistakes", "Perfect Run",  "Solve a maze without a single wrong turn",  "💎"),

        // ── Classic mode ──────────────────────────────────────────────────────
        Achievement("classic_5",  "Randomizer",     "Complete 5 Classic mazes",                 "🎲"),
        Achievement("classic_20", "Chaos Solver",   "Complete 20 Classic mazes",                "🌀"),

        // ── Misc ──────────────────────────────────────────────────────────────
        Achievement("comeback",   "Comeback Kid",   "Retry a maze and beat your previous time", "🔄"),
        Achievement("night_owl",  "Night Owl",      "Play after midnight",                      "🦉")
    )

    fun byId(id: String): Achievement? = all.firstOrNull{ it.id == id}
}