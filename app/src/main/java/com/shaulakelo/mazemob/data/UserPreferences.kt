package com.shaulakelo.mazemob.data

import android.content.Context
import android.content.SharedPreferences

class UserPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("mazemob_prefs", Context.MODE_PRIVATE)

    var classicCompletedCount: Int
        get() = prefs.getInt("classic_count", 0)
        set(v) = prefs.edit().putInt("classic_count", v).apply()

    // ── Onboarding (FTUE) ───────────────────────────────────────────────────────

    /** True once the first-time tutorial has been completed or skipped. */
    var hasSeenOnboarding: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDED, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDED, value).apply()

    // ── Gems (soft currency) ────────────────────────────────────────────────────

    var gems: Int
        get() = prefs.getInt(KEY_GEMS, 0)
        set(value) = prefs.edit().putInt(KEY_GEMS, value.coerceAtLeast(0)).apply()

    /** Add [amount] gems (may be negative to spend); never drops below 0. */
    fun addGems(amount: Int) { gems += amount }

    // ── Ad-free window (bought with gems) ───────────────────────────────────────

    /** Epoch millis until which interstitial ads are suppressed (0 = never bought). */
    var adsFreeUntil: Long
        get() = prefs.getLong(KEY_ADS_FREE_UNTIL, 0L)
        set(value) = prefs.edit().putLong(KEY_ADS_FREE_UNTIL, value).apply()

    /** True while a paid ad-free window is still active. */
    fun isAdFree(nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis < adsFreeUntil

    // ── Leaderboard identity ────────────────────────────────────────────────────

    /**
     * Public nickname shown on the leaderboards. Auto-assigned on first read
     * (e.g. "user2343") so submitting never needs a prompt; editable in Settings.
     * This value is publicly visible to every player.
     */
    var nickname: String
        get() {
            prefs.getString(KEY_NICKNAME, null)?.let { return it }
            val generated = "user${(1000..9999).random()}"
            nickname = generated
            return generated
        }
        set(value) = prefs.edit().putString(KEY_NICKNAME, value.trim()).apply()

    // ── Daily Challenge ─────────────────────────────────────────────────────────

    /** Date key ("yyyyMMdd") of the last completed Daily Challenge, "" if none. */
    var dailyCompletedDate: String
        get() = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        private set(value) = prefs.edit().putString(KEY_DAILY_DATE, value).apply()

    /** Stars earned on the last completed daily. */
    var dailyStars: Int
        get() = prefs.getInt(KEY_DAILY_STARS, 0)
        private set(value) = prefs.edit().putInt(KEY_DAILY_STARS, value).apply()

    /** Time (seconds) of the last completed daily. */
    var dailyTimeSeconds: Int
        get() = prefs.getInt(KEY_DAILY_TIME, 0)
        private set(value) = prefs.edit().putInt(KEY_DAILY_TIME, value).apply()

    /** True if the Daily Challenge for [dateKey] ("yyyyMMdd") is already done. */
    fun isDailyDone(dateKey: String): Boolean = dailyCompletedDate == dateKey

    /** Record a completed daily for [dateKey]. */
    fun recordDaily(dateKey: String, stars: Int, seconds: Int) {
        dailyCompletedDate = dateKey
        dailyStars = stars
        dailyTimeSeconds = seconds
    }

    // ── Sound ─────────────────────────────────────────────────────────────────

    var isSoundMuted: Boolean
        get() = prefs.getBoolean(KEY_SOUND_MUTED, false)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_MUTED, value).apply()

    var isMusicMuted: Boolean
        get() = prefs.getBoolean(KEY_MUSIC_MUTED, false)
        set(value) = prefs.edit().putBoolean(KEY_MUSIC_MUTED, value).apply()

    // ── Adventure progress ────────────────────────────────────────────────────

    var lastCompletedAdventureLevel: Int
        get() = prefs.getInt(KEY_LAST_ADV_LEVEL, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_ADV_LEVEL, value).apply()

    val nextAdventureLevel: Int
        get() = (lastCompletedAdventureLevel + 1).coerceAtLeast(1)

    fun completeAdventureLevel(level: Int) {
        if (level > lastCompletedAdventureLevel) lastCompletedAdventureLevel = level
    }

    // ── Best times (seconds) per adventure level ──────────────────────────────

    fun getBestTime(level: Int): Int? {
        val  v = prefs.getInt(KEY_BEST_TIME + level, -1)
        return if (v == -1) null else v
    }

    fun updateBestTime(level: Int, seconds: Int) {
        val current = getBestTime(level)
        if (current == null || seconds < current) {
            prefs.edit().putInt(KEY_BEST_TIME + level, seconds).apply()
        }
    }

    // ── Best turns per adventure level (fewest wins) ───────────────────────────

    fun getBestTurns(level: Int): Int? {
        val v = prefs.getInt(KEY_BEST_TURNS + level, -1)
        return if (v == -1) null else v
    }

    fun updateBestTurns(level: Int, turns: Int) {
        val current = getBestTurns(level)
        if (current == null || turns < current) {
            prefs.edit().putInt(KEY_BEST_TURNS + level, turns).apply()
        }
    }

    // ── Stars (mastery) per adventure level ────────────────────────────────────

    /** Best stars earned on [level], 0 if never cleared. */
    fun getStars(level: Int): Int = prefs.getInt(KEY_STARS + level, 0)

    /** Store [stars] for [level], keeping the best result. */
    fun updateStars(level: Int, stars: Int) {
        if (stars > getStars(level)) {
            prefs.edit().putInt(KEY_STARS + level, stars).apply()
        }
    }

    // ── Achievements ──────────────────────────────────────────────────────────

    fun isAchievementUnlocked(id: String): Boolean =
        prefs.getBoolean(KEY_ACH + id, false)

    fun unlockAchievement(id: String) =
        prefs.edit().putBoolean(KEY_ACH + id, true).apply()

    fun allUnlockedAchievements(): Set<String> =
        prefs.all.keys
            .filter { it.startsWith(KEY_ACH) && prefs.getBoolean(it, false) }
            .map { it.removePrefix(KEY_ACH) }
            .toSet()

    // ── Keys ──────────────────────────────────────────────────────────────────

    companion object {
        private const val KEY_SOUND_MUTED = "sound_muted"
        private const val KEY_MUSIC_MUTED = "music_muted"
        private const val KEY_LAST_ADV_LEVEL = "last_adv_level"
        private const val KEY_BEST_TIME = "best_time_lvl_"
        private const val KEY_BEST_TURNS = "best_turns_lvl_"
        private const val KEY_NICKNAME = "nickname"
        private const val KEY_STARS = "stars_lvl_"
        private const val KEY_ACH = "ach__"
        private const val KEY_ONBOARDED = "onboarded"
        private const val KEY_GEMS = "gems"
        private const val KEY_ADS_FREE_UNTIL = "ads_free_until"
        private const val KEY_DAILY_DATE = "daily_date"
        private const val KEY_DAILY_STARS = "daily_stars"
        private const val KEY_DAILY_TIME = "daily_time"
    }

}