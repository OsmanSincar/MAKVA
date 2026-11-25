package com.example.makva.data.remote

import com.example.makva.data.local.BadgeEntity
import com.example.makva.data.local.MakvaDao
import com.example.makva.data.local.MakvaSeedData
import com.example.makva.data.local.UserProgressEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseSyncManager(
    private val dao: MakvaDao,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val isLoggedIn: Boolean
        get() = auth.currentUser != null

    // YENİ (FAZ 1): Kullanıcının giriş/çıkış durumunu tüm ekranlara canlı yayınlayan Flow
    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun registerWithEmail(name: String, email: String, pass: String): Result<FirebaseUser> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            val user = result.user ?: throw Exception("Kullanıcı oluşturulamadı.")

            val profileUpdates = userProfileChangeRequest {
                displayName = name.trim()
            }
            user.updateProfile(profileUpdates).await()

            backupToCloud()
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loginWithEmail(email: String, pass: String): Result<FirebaseUser> {
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val user = result.user ?: throw Exception("Giriş başarısız.")

            restoreFromCloud()
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogleToken(idToken: String): Result<FirebaseUser> {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: throw Exception("Google girişi başarısız.")

            restoreFromCloud()
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }

    suspend fun backupToCloud(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Oturum açık değil"))
        return try {
            val progress = dao.getUserProgressOnce() ?: MakvaSeedData.getInitialProgress()
            val badges = dao.getBadgesOnce()

            val userDocData = hashMapOf(
                "uid" to user.uid,
                "displayName" to (user.displayName ?: "Kullanıcı"),
                "email" to (user.email ?: ""),
                "streakCount" to progress.streakCount,
                "totalCardsReviewed" to progress.totalCardsReviewed,
                "correctAnswersCount" to progress.correctAnswersCount,
                "dailyTarget" to progress.dailyTarget,
                "leaguePoints" to progress.leaguePoints,
                "examTarget" to progress.examTarget,
                "bossWins" to progress.bossWins,
                "lastSyncedAt" to System.currentTimeMillis(),
                "unlockedBadgeIds" to badges.filter { it.isUnlocked }.map { it.id }
            )

            firestore.collection("users")
                .document(user.uid)
                .set(userDocData, SetOptions.merge())
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromCloud(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("Oturum açık değil"))
        return try {
            val snapshot = firestore.collection("users")
                .document(user.uid)
                .get()
                .await()

            if (!snapshot.exists()) {
                return backupToCloud()
            }

            val localProgress = dao.getUserProgressOnce() ?: MakvaSeedData.getInitialProgress()

            val cloudReviewed = snapshot.getLong("totalCardsReviewed")?.toInt() ?: 0
            val cloudCorrect = snapshot.getLong("correctAnswersCount")?.toInt() ?: 0
            val cloudRp = snapshot.getLong("leaguePoints")?.toInt() ?: 1000
            val cloudStreak = snapshot.getLong("streakCount")?.toInt() ?: 0
            val cloudTarget = snapshot.getString("examTarget") ?: localProgress.examTarget
            val cloudBossWins = snapshot.getLong("bossWins")?.toInt() ?: 0

            val mergedProgress = UserProgressEntity(
                id = 1,
                streakCount = maxOf(localProgress.streakCount, cloudStreak),
                totalCardsReviewed = maxOf(localProgress.totalCardsReviewed, cloudReviewed),
                correctAnswersCount = maxOf(localProgress.correctAnswersCount, cloudCorrect),
                dailyTarget = localProgress.dailyTarget,
                leaguePoints = maxOf(localProgress.leaguePoints, cloudRp),
                examTarget = cloudTarget,
                bossWins = maxOf(localProgress.bossWins, cloudBossWins),
                lastActiveDate = System.currentTimeMillis()
            )
            dao.insertOrUpdateUserProgress(mergedProgress)

            val currentBadges = dao.getBadgesOnce().ifEmpty { MakvaSeedData.getInitialBadges() }
            val updatedBadges: List<BadgeEntity> = currentBadges.map { badge ->
                val currentVal = when (badge.category) {
                    "STREAK_7", "STREAK_30" -> mergedProgress.streakCount
                    "BOSS_1" -> mergedProgress.bossWins
                    "CARDS_150" -> mergedProgress.totalCardsReviewed
                    else -> badge.currentValue
                }
                badge.copy(
                    currentValue = currentVal,
                    isUnlocked = currentVal >= badge.targetValue
                )
            }
            dao.insertBadges(updatedBadges)

            backupToCloud()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}