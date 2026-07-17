package com.shaulakelo.mazemob.leaderboard

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Public leaderboards backed by Firestore.
 *
 * Layout:
 *   dailyScores/{yyyyMMdd}/entries/{uid} → one row per player per day
 *   adventureScores/{uid}                → one rolling row per player
 *
 * Identity is an anonymous Firebase Auth uid, so every install gets a stable id
 * with no login UI. Everything here is world-readable by design; writes are
 * restricted to the caller's own uid by the security rules (see FIREBASE_SETUP.md).
 *
 * Note: scores are client-submitted and therefore trustable only as far as the
 * client is — rules can enforce "only your own row", not "this time is real".
 */
class LeaderboardRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    companion object {
        private const val DAILY = "dailyScores"
        private const val ENTRIES = "entries"
        private const val ADVENTURE = "adventureScores"
        const val PAGE_SIZE = 50L
    }

    /** Anonymous sign-in — stable uid per install, no login flow. */
    suspend fun uid(): String =
        auth.currentUser?.uid ?: auth.signInAnonymously().await().user!!.uid

    // ── Daily Challenge ────────────────────────────────────────────────────────

    suspend fun submitDaily(
        dateKey: String,
        name: String,
        timeSeconds: Int,
        turns: Int,
        stars: Int
    ) {
        val id = uid()
        db.collection(DAILY).document(dateKey).collection(ENTRIES).document(id)
            .set(
                mapOf(
                    "uid" to id,
                    "name" to name,
                    "timeSeconds" to timeSeconds,
                    "turns" to turns,
                    "stars" to stars,
                    "completedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    /** Today's board, fastest first. Single-field order — no composite index needed. */
    suspend fun fetchDaily(dateKey: String): List<DailyEntry> =
        db.collection(DAILY).document(dateKey).collection(ENTRIES)
            .orderBy("timeSeconds", Query.Direction.ASCENDING)
            .limit(PAGE_SIZE)
            .get()
            .await()
            .documents.map { d ->
                DailyEntry(
                    uid = d.getString("uid") ?: d.id,
                    name = d.getString("name").orEmpty().ifBlank { "player" },
                    timeSeconds = (d.getLong("timeSeconds") ?: 0L).toInt(),
                    turns = (d.getLong("turns") ?: 0L).toInt(),
                    stars = (d.getLong("stars") ?: 0L).toInt()
                )
            }

    // ── Adventure ──────────────────────────────────────────────────────────────

    suspend fun submitAdventure(
        name: String,
        levelsCompleted: Int,
        totalStars: Int,
        totalTimeSeconds: Int,
        totalTurns: Int
    ) {
        val id = uid()
        db.collection(ADVENTURE).document(id)
            .set(
                mapOf(
                    "uid" to id,
                    "name" to name,
                    "levelsCompleted" to levelsCompleted,
                    "totalStars" to totalStars,
                    "totalTimeSeconds" to totalTimeSeconds,
                    "totalTurns" to totalTurns,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    /**
     * Most levels first, then most stars, then fastest total time.
     * The three-field ordering needs a composite index — see FIREBASE_SETUP.md.
     */
    suspend fun fetchAdventure(): List<AdventureEntry> =
        db.collection(ADVENTURE)
            .orderBy("levelsCompleted", Query.Direction.DESCENDING)
            .orderBy("totalStars", Query.Direction.DESCENDING)
            .orderBy("totalTimeSeconds", Query.Direction.ASCENDING)
            .limit(PAGE_SIZE)
            .get()
            .await()
            .documents.map { d ->
                AdventureEntry(
                    uid = d.getString("uid") ?: d.id,
                    name = d.getString("name").orEmpty().ifBlank { "player" },
                    levelsCompleted = (d.getLong("levelsCompleted") ?: 0L).toInt(),
                    totalStars = (d.getLong("totalStars") ?: 0L).toInt(),
                    totalTimeSeconds = (d.getLong("totalTimeSeconds") ?: 0L).toInt(),
                    totalTurns = (d.getLong("totalTurns") ?: 0L).toInt()
                )
            }

    /** Push the player's current nickname onto their existing rows. */
    suspend fun updateNickname(name: String, dateKey: String) {
        val id = uid()
        runCatching {
            db.collection(ADVENTURE).document(id)
                .update("name", name).await()
        }
        runCatching {
            db.collection(DAILY).document(dateKey).collection(ENTRIES).document(id)
                .update("name", name).await()
        }
    }
}
