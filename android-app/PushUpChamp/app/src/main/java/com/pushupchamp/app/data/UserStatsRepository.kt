package com.pushupchamp.app.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Firestore schema:
 *
 *   users/{uid}
 *     displayName: String
 *     photoUrl: String
 *     totalPushups: Long          (all-time, atomic increment)
 *     currentStreak: Long         (consecutive days with >=1 workout)
 *     lastWorkoutDate: String     ("yyyy-MM-dd")
 *     createdAt: Timestamp
 *
 *   users/{uid}/dailyStats/{yyyy-MM-dd}
 *     date: String                (denormalized, used to query across users)
 *     uid: String                 (denormalized)
 *     displayName: String         (denormalized, so the leaderboard needs
 *                                  no extra per-row lookup)
 *     photoUrl: String            (denormalized)
 *     count: Long                 (reps for that day, atomic increment)
 *
 * The leaderboard is a Firestore **collection group** query across every
 * user's `dailyStats` subcollection, filtered to today's date and sorted
 * by count — the standard Firestore pattern for daily/weekly leaderboards
 * without needing a Cloud Function to reset counters. The first time this
 * query runs, Firestore will prompt you (in Logcat, with a console link)
 * to create the required composite index — click it once and you're set.
 */
class UserStatsRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE // yyyy-MM-dd

    private fun today(): String = LocalDate.now().format(dateFormatter)
    private fun yesterday(): String = LocalDate.now().minusDays(1).format(dateFormatter)

    /** Call once right after a successful sign-in to ensure the user doc exists. */
    suspend fun ensureUserDocument(uid: String, displayName: String?, photoUrl: String?) {
        val userRef = db.collection("users").document(uid)
        val snapshot = userRef.get().await()
        if (!snapshot.exists()) {
            val data = hashMapOf(
                "displayName" to (displayName ?: "Anonymous"),
                "photoUrl" to (photoUrl ?: ""),
                "totalPushups" to 0L,
                "currentStreak" to 0L,
                "lastWorkoutDate" to "",
                "createdAt" to FieldValue.serverTimestamp()
            )
            userRef.set(data).await()
        } else {
            // Keep profile fields fresh in case the user's Google avatar/name changed.
            userRef.set(
                mapOf("displayName" to (displayName ?: "Anonymous"), "photoUrl" to (photoUrl ?: "")),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        }
    }

    /**
     * Records the reps from a finished workout round:
     *  - atomically increments all-time total
     *  - atomically increments (or creates) today's dailyStats doc
     *  - recomputes the daily streak
     */
    suspend fun recordWorkout(uid: String, displayName: String?, photoUrl: String?, repsThisSession: Int) {
        if (repsThisSession <= 0) return

        val userRef = db.collection("users").document(uid)
        val todayKey = today()
        val dailyRef = userRef.collection("dailyStats").document(todayKey)

        // 1) Atomic increments — safe to run outside a transaction.
        userRef.update("totalPushups", FieldValue.increment(repsThisSession.toLong())).await()
        dailyRef.set(
            mapOf(
                "date" to todayKey,
                "uid" to uid,
                "displayName" to (displayName ?: "Anonymous"),
                "photoUrl" to (photoUrl ?: ""),
                "count" to FieldValue.increment(repsThisSession.toLong())
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()

        // 2) Streak logic needs to read-then-write consistently, so it runs
        // in a transaction to avoid a race if the user finishes two rounds
        // back to back.
        db.runTransaction { txn ->
            val snapshot = txn.get(userRef)
            val lastWorkoutDate = snapshot.getString("lastWorkoutDate") ?: ""
            val currentStreak = snapshot.getLong("currentStreak") ?: 0L

            val newStreak = when (lastWorkoutDate) {
                todayKey -> currentStreak            // already logged today, streak unchanged
                yesterday() -> currentStreak + 1      // consecutive day
                else -> 1L                            // streak broken (or first ever workout)
            }

            txn.update(userRef, mapOf("lastWorkoutDate" to todayKey, "currentStreak" to newStreak))
        }.await()
    }

    /** Top N users for today's leaderboard, across the whole `dailyStats` collection group. */
    suspend fun getTodayLeaderboard(limit: Long = 50): List<LeaderboardEntry> {
        val todayKey = today()
        val snapshot = db.collectionGroup("dailyStats")
            .whereEqualTo("date", todayKey)
            .orderBy("count", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(limit)
            .get()
            .await()

        return snapshot.documents.mapIndexedNotNull { index, doc ->
            val uid = doc.getString("uid") ?: return@mapIndexedNotNull null
            LeaderboardEntry(
                rank = index + 1,
                uid = uid,
                displayName = doc.getString("displayName") ?: "Anonymous",
                photoUrl = doc.getString("photoUrl") ?: "",
                count = (doc.getLong("count") ?: 0L).toInt()
            )
        }
    }
}

data class LeaderboardEntry(
    val rank: Int,
    val uid: String,
    val displayName: String,
    val photoUrl: String,
    val count: Int
)
