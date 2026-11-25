package com.example.makva.data.remote

import android.os.Parcelable
import android.util.Log
import com.example.makva.data.repository.QuizQuestion
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

data class FriendUser(
    val uid: String = "",
    val displayName: String = "",
    val inviteCode: String = "",
    val leaguePoints: Int = 0,
    val presenceState: String = "OFFLINE", // "ONLINE", "IN_MATCH", "OFFLINE"
    val winRate: Int = 0,
    val totalMatches: Int = 0,
    val winsCount: Int = 0,
    val favoriteSubject: String = "Tarih"
) {
    val leagueName: String
        get() = when {
            leaguePoints < 250 -> "Başlangıç Ligi"
            leaguePoints < 500 -> "Bronz Lig"
            leaguePoints < 1000 -> "Gümüş Lig"
            leaguePoints < 2500 -> "Altın Lig"
            else -> "Elmas Lig"
        }
}

data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val message: String = "",
    val inviteRoomId: String = "", // Düello daveti mesajıysa oda kodu dolu gelir
    val timestamp: Long = System.currentTimeMillis()
)

data class RoomPlayer(
    val uid: String = "",
    val name: String = "",
    val score: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val lastDeltaRp: Int = 0,
    val lastAnswerStatus: String = "WAITING",
    val answeredQuestionIndex: Int = -1,
    val isHost: Boolean = false
) {
    val netScore: Double
        get() = (correctCount - (wrongCount / 4.0)).coerceAtLeast(0.0)
}

fun haveAllPlayersAnswered(players: List<RoomPlayer>, questionIndex: Int): Boolean =
    players.isNotEmpty() && players.all { it.answeredQuestionIndex >= questionIndex }

fun chooseNextRoomHost(players: List<RoomPlayer>, leavingUid: String): RoomPlayer? =
    players.asSequence()
        .filter { it.uid.isNotBlank() && it.uid != leavingUid }
        .sortedWith(compareByDescending<RoomPlayer> { it.score }.thenBy { it.uid })
        .firstOrNull()

data class MultiplayerGameState(
    val currentQuestionIndex: Int = 0,
    val phase: String = "QUESTION", // "QUESTION", "STANDINGS", "FINISHED"
    val questionStartTime: Long = System.currentTimeMillis()
)

fun nextMultiplayerGameState(currentQuestionIndex: Int, totalQuestions: Int, now: Long): MultiplayerGameState {
    val nextIndex = currentQuestionIndex + 1
    return if (nextIndex >= totalQuestions) {
        MultiplayerGameState(currentQuestionIndex = currentQuestionIndex, phase = "FINISHED", questionStartTime = now)
    } else {
        MultiplayerGameState(currentQuestionIndex = nextIndex, phase = "QUESTION", questionStartTime = now)
    }
}

data class ArenaRoomState(
    val roomId: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val examType: String = "KPSS",
    val topicName: String = "Tarih",
    val selectedTopicIds: List<Int> = emptyList(),
    val questionCount: Int = 10,
    val capacity: Int = 2,
    val status: String = "waiting",
    val createdAt: Long = System.currentTimeMillis(),
    val gameState: MultiplayerGameState = MultiplayerGameState(),
    val sharedQuestions: List<QuizQuestion> = emptyList(),
    val players: List<RoomPlayer> = emptyList(),
    val messages: List<ChatMessage> = emptyList()
) {
    val currentPlayersCount: Int
        get() = players.size

    val hasSpace: Boolean
        get() = currentPlayersCount < capacity && status.equals("waiting", ignoreCase = true)
}

// Misafir oyuncunun odanın kapandığını (silindiğini) anında yakalaması için Sealed Class
sealed class RoomObserveResult {
    data class Active(val room: ArenaRoomState) : RoomObserveResult()
    data class Closed(val reason: String) : RoomObserveResult()
}

data class RoomInvitation(
    val inviteId: String = "",
    val roomId: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val examType: String = "KPSS",
    val topicName: String = "Tarih",
    val timestamp: Long = System.currentTimeMillis()
)

data class FriendRequest(
    val fromUid: String = "",
    val fromName: String = "Oyuncu",
    val timestamp: Long = System.currentTimeMillis()
)

class SocialArenaManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val rtdb: FirebaseDatabase = FirebaseDatabase.getInstance()
) {

    val currentUid: String
        get() {
            val rawUid = auth.currentUser?.uid ?: "guest_${android.os.Build.ID}"
            return rawUid.replace(Regex("[.#$\\[\\]/]"), "_")
        }

    val isAuthenticated: Boolean
        get() = auth.currentUser != null

    val currentUserName: String
        get() = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Oyuncu_${currentUid.takeLast(4)}"

    val myInviteCode: String
        get() {
            val hash = abs(currentUid.hashCode() % 9000) + 1000
            return "MKV-$hash"
        }

    private fun sanitizeKey(key: String): String {
        return key.trim().uppercase().replace(Regex("[.#$\\[\\]/]"), "_")
    }

    // 1. GERÇEK ZAMANLI PRESENCE (/.info/connected Trigger ile Çevrimiçi / Maçta / Çevrimdışı)
    fun setupRealtimePresence(leaguePoints: Int, favoriteSubject: String = "Tarih") {
        val safeUid = currentUid
        val safeInvite = sanitizeKey(myInviteCode)
        val userDirRef = rtdb.reference.child("user_directory").child(safeUid)
        val connectedRef = rtdb.getReference(".info/connected")

        connectedRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (connected) {
                    // Bağlantı koptuğu anda sunucu tarafında otomatik OFFLINE yap
                    userDirRef.child("presenceState").onDisconnect().setValue("OFFLINE")
                    userDirRef.child("lastSeen").onDisconnect().setValue(ServerValue.TIMESTAMP)

                    val updates = mapOf(
                        "uid" to safeUid,
                        "displayName" to currentUserName,
                        "inviteCode" to safeInvite,
                        "leaguePoints" to leaguePoints,
                        "favoriteSubject" to favoriteSubject,
                        "presenceState" to "ONLINE"
                    )
                    userDirRef.updateChildren(updates)
                    rtdb.reference.child("invite_codes").child(safeInvite).setValue(safeUid)
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    suspend fun setMyPresenceStatus(status: String) {
        try {
            rtdb.reference.child("user_directory")
                .child(currentUid)
                .child("presenceState")
                .setValue(status)
                .await()
        } catch (ignored: Exception) {}
    }

    // Maç bittiğinde oyuncunun Win Rate, Lig Puanı ve Favori Branşını güncelle
    suspend fun updatePlayerMatchStats(isWinner: Boolean, newTotalRp: Int, favoriteSubject: String) {
        try {
            val userRef = rtdb.reference.child("user_directory").child(currentUid)
            val snap = userRef.get().await()
            val prevMatches = snap.child("totalMatches").getValue(Int::class.java) ?: 0
            val prevWins = snap.child("winsCount").getValue(Int::class.java) ?: 0

            val newMatches = prevMatches + 1
            val newWins = if (isWinner) prevWins + 1 else prevWins
            val newWinRate = ((newWins.toFloat() / newMatches) * 100).toInt()

            val updates = mapOf(
                "leaguePoints" to newTotalRp,
                "totalMatches" to newMatches,
                "winsCount" to newWins,
                "winRate" to newWinRate,
                "favoriteSubject" to favoriteSubject,
                "presenceState" to "ONLINE"
            )
            userRef.updateChildren(updates).await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 2. ODA KURMA + ZOMBİ ODA KORUMASI
    suspend fun createRoom(
        hostId: String = currentUid,
        topic: String,
        capacity: Int,
        questionCount: Int = 10,
        examType: String = "KPSS",
        selectedTopicIds: List<Int> = emptyList()
    ): Result<String> {
        return try {
            val safeHostId = hostId.replace(Regex("[.#$\\[\\]/]"), "_")
            val randomNum = (1000..9999).random()
            val roomId = "ODA-$randomNum"
            val roomRef = rtdb.reference.child("rooms").child(roomId)

            val initialPlayer = mapOf(
                "uid" to safeHostId,
                "name" to currentUserName,
                "score" to 0,
                "correctCount" to 0,
                "wrongCount" to 0,
                "lastDeltaRp" to 0,
                "lastAnswerStatus" to "WAITING",
                "answeredQuestionIndex" to -1,
                "isHost" to true
            )

            val roomInitialState = mapOf(
                "roomId" to roomId,
                "hostUid" to safeHostId,
                "hostName" to currentUserName,
                "topicName" to topic,
                "examType" to examType,
                "selectedTopicIds" to selectedTopicIds,
                "questionCount" to questionCount,
                "capacity" to capacity,
                "status" to "waiting",
                "createdAt" to System.currentTimeMillis(),
                "gameState" to mapOf(
                    "currentQuestionIndex" to 0,
                    "phase" to "QUESTION",
                    "questionStartTime" to System.currentTimeMillis()
                ),
                "players" to mapOf(
                    safeHostId to initialPlayer
                )
            )

            withTimeout(8000L) {
                roomRef.setValue(roomInitialState).await()
                // Host düşerse odayı sunucudan kalıcı olarak sil
                roomRef.onDisconnect().removeValue()
            }

            Result.success(roomId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 3. FIREBASE TRANSACTION İLE RACE CONDITION ÖNLEYİCİ ODAYA KATILMA
    suspend fun joinExistingRoomWithTransaction(roomId: String): Result<String> {
        val cleanRoomId = sanitizeKey(roomId)
        val roomRef = rtdb.reference.child("rooms").child(cleanRoomId)

        return try {
            val roomSnapshot = roomRef.get().await()
            if (!roomSnapshot.exists()) return Result.failure(Exception("Bu oda artık mevcut değil."))
            val initialStatus = roomSnapshot.child("status").getValue(String::class.java) ?: "waiting"
            val capacity = roomSnapshot.child("capacity").getValue(Int::class.java) ?: 2
            val initialPlayerCount = roomSnapshot.child("players").childrenCount.toInt()
            val hostUid = roomSnapshot.child("hostUid").getValue(String::class.java) ?: ""
            val playerRef = roomRef.child("players").child(currentUid)
            withTimeout(8000L) {
                suspendCancellableCoroutine { continuation ->
                    playerRef.runTransaction(object : Transaction.Handler {
                        override fun doTransaction(currentData: MutableData): Transaction.Result {
                            if (currentData.value != null) return Transaction.success(currentData)
                            if (!initialStatus.equals("waiting", ignoreCase = true)) {
                                return Transaction.abort()
                            }

                            val newPlayer = RoomPlayer(
                                uid = currentUid,
                                name = currentUserName,
                                score = 0,
                                isHost = (hostUid == currentUid)
                            )
                            currentData.value = newPlayer
                            return Transaction.success(currentData)
                        }

                        override fun onComplete(
                            error: DatabaseError?,
                            committed: Boolean,
                            currentData: DataSnapshot?
                        ) {
                            if (!continuation.isActive) return
                            when {
                                error != null -> {
                                    continuation.resume(Result.failure(Exception("Bağlantı hatası: ${error.message}")))
                                }
                                !committed -> {
                                    val msg = when {
                                        !initialStatus.equals("waiting", ignoreCase = true) -> "Maç çoktan başladı."
                                        initialPlayerCount >= capacity -> "Oda dolu."
                                        else -> "Odaya katılma işlemi tamamlanamadı."
                                    }
                                    continuation.resume(Result.failure(Exception(msg)))
                                }
                                else -> {
                                    // Katılımcı koptuğunda kendi kaydını silsin
                                    if (hostUid == currentUid) {
                                        roomRef.onDisconnect().removeValue()
                                    } else {
                                        playerRef.onDisconnect().removeValue()
                                    }
                                    continuation.resume(Result.success(cleanRoomId))
                                }
                            }
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 4. ZOMBİ ODA TEMİZLİĞİ (Host çıkarsa odayı kalıcı sil, misafir çıkarsa oyuncuyu düşür)
    suspend fun leaveOrDestroyRoom(roomId: String) {
        if (roomId.isBlank()) return
        try {
            val cleanRoomId = sanitizeKey(roomId)
            val roomRef = rtdb.reference.child("rooms").child(cleanRoomId)
            val snap = roomRef.get().await()
            if (!snap.exists()) return

            val hostUid = snap.child("hostUid").getValue(String::class.java) ?: ""
            if (hostUid == currentUid) {
                roomRef.onDisconnect().cancel().await()
                withTimeout(8000L) {
                    suspendCancellableCoroutine<Unit> { continuation ->
                        roomRef.runTransaction(object : Transaction.Handler {
                            override fun doTransaction(currentData: MutableData): Transaction.Result {
                                if (currentData.value == null) return Transaction.success(currentData)
                                val currentHost = currentData.child("hostUid").getValue(String::class.java)
                                if (currentHost != currentUid) return Transaction.abort()

                                val players = currentData.child("players").children.mapNotNull { player ->
                                    val uid = player.key ?: return@mapNotNull null
                                    val model = player.getValue(RoomPlayer::class.java) ?: return@mapNotNull null
                                    model.copy(uid = uid)
                                }
                                val nextHost = chooseNextRoomHost(players, currentUid) ?: run {
                                    currentData.value = null
                                    return Transaction.success(currentData)
                                }
                                currentData.child("hostUid").value = nextHost.uid
                                currentData.child("hostName").value = nextHost.name
                                currentData.child("players").child(currentUid).value = null
                                currentData.child("players").child(nextHost.uid).child("isHost").value = true
                                return Transaction.success(currentData)
                            }

                            override fun onComplete(error: DatabaseError?, committed: Boolean, currentData: DataSnapshot?) {
                                if (!continuation.isActive) return
                                when {
                                    error != null -> continuation.resumeWithException(Exception(error.message))
                                    !committed -> continuation.resumeWithException(Exception("Oda liderliği devredilemedi."))
                                    else -> continuation.resume(Unit)
                                }
                            }
                        }, false)
                    }
                }
            } else {
                val playerRef = roomRef.child("players").child(currentUid)
                playerRef.onDisconnect().cancel()
                playerRef.removeValue().await()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 5. MAÇ SONU AKTİF ODAYI FIREBASE'DEN KALICI TEMİZLEME
    suspend fun cleanupRoomAfterMatchEnd(roomId: String) {
        if (roomId.isBlank()) return
        try {
            val cleanRoomId = sanitizeKey(roomId)
            val roomRef = rtdb.reference.child("rooms").child(cleanRoomId)
            roomRef.onDisconnect().cancel()
            roomRef.removeValue().await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** Resets the finished room so its players can return to the lobby for a rematch. */
    suspend fun resetRoomForRematch(roomId: String): Result<Unit> {
        if (roomId.isBlank()) return Result.failure(IllegalArgumentException("Oda kodu boş olamaz."))
        return try {
            val roomRef = rtdb.reference.child("rooms").child(sanitizeKey(roomId))
            val snapshot = roomRef.get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("Rövanş odası artık mevcut değil."))
            }

            val players = snapshot.child("players").children
            val resetPlayers = players.associate { player ->
                val uid = player.child("uid").getValue(String::class.java) ?: player.key.orEmpty()
                uid to mapOf(
                    "score" to 0,
                    "correctCount" to 0,
                    "wrongCount" to 0,
                    "lastDeltaRp" to 0,
                    "lastAnswerStatus" to "WAITING",
                    "answeredQuestionIndex" to -1
                )
            }
            val now = System.currentTimeMillis()
            roomRef.updateChildren(
                mapOf(
                    "status" to "waiting",
                    "sharedQuestions" to null,
                    "gameState" to mapOf(
                        "currentQuestionIndex" to 0,
                        "phase" to "QUESTION",
                        "questionStartTime" to now
                    ),
                    "players" to resetPlayers
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // 6. ODAYI VE KAPANDIĞI (SİLİNDİĞİ) ANLARI CANLI DİNLEME
    fun observeRoomWithClosure(roomId: String): Flow<RoomObserveResult> = callbackFlow {
        val cleanRoomId = sanitizeKey(roomId)
        val roomRef = rtdb.reference.child("rooms").child(cleanRoomId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    // Oda Host tarafından silindi veya kapandı!
                    trySend(RoomObserveResult.Closed("Oda kurucu tarafından kapatıldı."))
                    return
                }
                val parsed = parseRoomSnapshot(snapshot)
                if (parsed == null || parsed.players.none { it.isHost || it.uid == parsed.hostUid }) {
                    // Kurucu odadan düştüyse odayı sil ve misafiri lobiye gönder
                    roomRef.removeValue()
                    trySend(RoomObserveResult.Closed("Oda kurucusu ayrıldığı için oda kapatıldı."))
                } else {
                    if (parsed.hostUid == currentUid) {
                        val successor = parsed.players.firstOrNull { it.uid != currentUid }
                        val handoffKey = successor?.uid ?: "__REMOVE_ROOM__"
                        if (registeredHandoffByRoom[cleanRoomId] != handoffKey) {
                            launch {
                                try {
                                    registerHostHandoff(cleanRoomId, roomRef, parsed)
                                } catch (e: Exception) {
                                    Log.w("SocialArena", "Ayrılma devri kaydedilemedi: ${e.message}")
                                }
                            }
                        }
                    }
                    trySend(RoomObserveResult.Active(parsed))
                }
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(RoomObserveResult.Closed("Bağlantı kesildi."))
            }
        }
        roomRef.addValueEventListener(listener)
        awaitClose { roomRef.removeEventListener(listener) }
    }

    private val registeredHandoffByRoom = ConcurrentHashMap<String, String>()

    private suspend fun registerHostHandoff(
        roomId: String,
        roomRef: DatabaseReference,
        room: ArenaRoomState
    ) {
        if (room.hostUid != currentUid) return
        val successor = chooseNextRoomHost(room.players, currentUid)
        val handoffKey = successor?.uid ?: "__REMOVE_ROOM__"
        if (registeredHandoffByRoom[roomId] == handoffKey) return

        if (successor == null) {
            roomRef.onDisconnect().removeValue().await()
        } else {
            roomRef.onDisconnect().updateChildren(
                mapOf(
                    "hostUid" to successor.uid,
                    "hostName" to successor.name,
                    "players/$currentUid" to null,
                    "players/${successor.uid}/isHost" to true
                )
            ).await()
        }
        registeredHandoffByRoom[roomId] = handoffKey
    }

    suspend fun startSynchronizedMatch(roomId: String, sharedQuestions: List<QuizQuestion>): Result<Unit> {
        return try {
            val cleanRoomId = sanitizeKey(roomId)
            val roomRef = rtdb.reference.child("rooms").child(cleanRoomId)
            val roomSnapshot = roomRef.get().await()
            val room = parseRoomSnapshot(roomSnapshot)
                ?: return Result.failure(Exception("Oda artık bulunamıyor."))
            registerHostHandoff(cleanRoomId, roomRef, room)
            setMyPresenceStatus("IN_MATCH")

            val serializedQuestions = sharedQuestions.map { q ->
                mapOf(
                    "cardId" to q.cardId,
                    "topicId" to q.topicId,
                    "topicTitle" to q.topicTitle,
                    "question" to q.question,
                    "options" to q.options,
                    "correctAnswer" to q.correctAnswer
                )
            }

            val updates = mapOf(
                "sharedQuestions" to serializedQuestions,
                "status" to "started",
                "gameState" to mapOf(
                    "currentQuestionIndex" to 0,
                    "phase" to "QUESTION",
                    "questionStartTime" to System.currentTimeMillis()
                )
            )
            roomRef.updateChildren(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitOnlineAnswer(
        roomId: String,
        questionIndex: Int,
        isCorrect: Boolean,
        isTimeout: Boolean,
        deltaRp: Int
    ) {
        if (roomId.isBlank()) return
        try {
            val cleanRoomId = sanitizeKey(roomId)
            val roomRef = rtdb.reference.child("rooms").child(cleanRoomId)
            val snap = roomRef.get().await()
            if (!snap.exists()) return

            val playerSnap = snap.child("players").child(currentUid)
            val currentScore = playerSnap.child("score").getValue(Int::class.java) ?: 0
            val currentCorrect = playerSnap.child("correctCount").getValue(Int::class.java) ?: 0
            val currentWrong = playerSnap.child("wrongCount").getValue(Int::class.java) ?: 0

            val statusText = when {
                isTimeout -> "TIMEOUT"
                isCorrect -> "CORRECT"
                else -> "WRONG"
            }

            val playerUpdates = mapOf(
                "score" to (currentScore + deltaRp),
                "correctCount" to if (isCorrect) currentCorrect + 1 else currentCorrect,
                "wrongCount" to if (!isCorrect && !isTimeout) currentWrong + 1 else currentWrong,
                "lastDeltaRp" to deltaRp,
                "lastAnswerStatus" to statusText,
                "answeredQuestionIndex" to questionIndex
            )

            roomRef.child("players").child(currentUid).updateChildren(playerUpdates).await()

            val updatedSnap = roomRef.get().await()
            val allPlayers = updatedSnap.child("players").children.mapNotNull {
                it.getValue(RoomPlayer::class.java)
            }
            val currentPhase = updatedSnap.child("gameState").child("phase").getValue(String::class.java) ?: "QUESTION"

            if (currentPhase == "QUESTION" && haveAllPlayersAnswered(allPlayers, questionIndex)) {
                roomRef.child("gameState").child("phase").setValue("STANDINGS").await()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun advanceToNextQuestionOrFinish(roomId: String, nextIndex: Int, totalQuestions: Int) {
        if (roomId.isBlank()) return
        try {
            val cleanRoomId = sanitizeKey(roomId)
            val roomRef = rtdb.reference.child("rooms").child(cleanRoomId)
            val state = nextMultiplayerGameState(nextIndex - 1, totalQuestions, System.currentTimeMillis())

            if (state.phase == "FINISHED") {
                val endUpdates = mapOf(
                    "status" to "finished",
                    "gameState/phase" to "FINISHED"
                )
                roomRef.updateChildren(endUpdates).await()
            } else {
                val nextUpdates = mapOf(
                    "currentQuestionIndex" to state.currentQuestionIndex,
                    "phase" to state.phase,
                    "questionStartTime" to state.questionStartTime
                )
                roomRef.child("gameState").updateChildren(nextUpdates).await()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun observePublicRooms(): Flow<List<ArenaRoomState>> = callbackFlow {
        val roomsRef = rtdb.reference.child("rooms")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = System.currentTimeMillis()
                val roomList = snapshot.children.mapNotNull { roomSnap ->
                    val parsed = parseRoomSnapshot(roomSnap)
                    // Kurucusu olmayan veya süresi geçmiş zombi odaları anında sil
                    if (parsed != null && (parsed.players.none { it.isHost || it.uid == parsed.hostUid } || (now - parsed.createdAt > 3600_000L))) {
                        roomSnap.ref.removeValue()
                        null
                    } else {
                        parsed
                    }
                }.filter {
                    it.status.equals("waiting", ignoreCase = true) && it.players.isNotEmpty()
                }.sortedByDescending { it.createdAt }

                trySend(roomList)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        roomsRef.addValueEventListener(listener)
        awaitClose { roomsRef.removeEventListener(listener) }
    }

    private fun parseRoomSnapshot(snapshot: DataSnapshot): ArenaRoomState? {
        if (!snapshot.exists()) return null
        val roomId = snapshot.child("roomId").getValue(String::class.java) ?: snapshot.key ?: ""
        val hostUid = snapshot.child("hostUid").getValue(String::class.java) ?: ""
        val hostName = snapshot.child("hostName").getValue(String::class.java) ?: "Kurucu"
        val examType = snapshot.child("examType").getValue(String::class.java) ?: "KPSS"
        val topicName = snapshot.child("topicName").getValue(String::class.java) ?: "Tarih"
        val questionCount = snapshot.child("questionCount").getValue(Int::class.java) ?: 10
        val capacity = snapshot.child("capacity").getValue(Int::class.java) ?: 2
        val status = snapshot.child("status").getValue(String::class.java) ?: "waiting"
        val createdAt = snapshot.child("createdAt").getValue(Long::class.java) ?: 0L

        val topicIds = snapshot.child("selectedTopicIds").children.mapNotNull {
            it.getValue(Int::class.java)
        }

        val gsSnap = snapshot.child("gameState")
        val gameState = MultiplayerGameState(
            currentQuestionIndex = gsSnap.child("currentQuestionIndex").getValue(Int::class.java) ?: 0,
            phase = gsSnap.child("phase").getValue(String::class.java) ?: "QUESTION",
            questionStartTime = gsSnap.child("questionStartTime").getValue(Long::class.java) ?: 0L
        )

        val sharedQuestions = snapshot.child("sharedQuestions").children.mapNotNull { qSnap ->
            val opts = qSnap.child("options").children.mapNotNull { it.getValue(String::class.java) }
            QuizQuestion(
                cardId = qSnap.child("cardId").getValue(Int::class.java) ?: 0,
                topicId = qSnap.child("topicId").getValue(Int::class.java) ?: 1,
                topicTitle = qSnap.child("topicTitle").getValue(String::class.java) ?: topicName,
                question = qSnap.child("question").getValue(String::class.java) ?: "",
                options = opts,
                correctAnswer = qSnap.child("correctAnswer").getValue(String::class.java) ?: ""
            )
        }

        val players = snapshot.child("players").children.mapNotNull { playerSnapshot ->
            playerSnapshot.getValue(RoomPlayer::class.java)?.let { player ->
                // Firebase keys preserve the owner's UID even in older records without isHost.
                val playerUid = player.uid.ifBlank { playerSnapshot.key.orEmpty() }
                player.copy(
                    uid = playerUid,
                    isHost = player.isHost || playerUid == hostUid
                )
            }
        }.sortedByDescending { it.score }

        val messages = snapshot.child("messages").children.mapNotNull {
            it.getValue(ChatMessage::class.java)
        }.takeLast(30)

        return ArenaRoomState(
            roomId = roomId,
            hostUid = hostUid,
            hostName = hostName,
            examType = examType,
            topicName = topicName,
            selectedTopicIds = topicIds,
            questionCount = questionCount,
            capacity = capacity,
            status = status,
            createdAt = createdAt,
            gameState = gameState,
            sharedQuestions = sharedQuestions,
            players = players,
            messages = messages
        )
    }

    // 7. ARKADAŞ EKLEME, CANLI DURUM VE DETAYLI PROFİL ÇEKME
    suspend fun addFriendByCode(targetCode: String): Result<String> {
        return try {
            val cleanCode = sanitizeKey(targetCode)
            if (cleanCode == myInviteCode) {
                return Result.failure(Exception("Kendini arkadaş olarak ekleyemezsin."))
            }

            val uidSnap = withTimeout(6000L) {
                rtdb.reference.child("invite_codes").child(cleanCode).get().await()
            }
            val targetUid = uidSnap.getValue(String::class.java)
                ?: return Result.failure(Exception("Bu koda sahip bir oyuncu bulunamadı."))
            sendFriendRequest(targetUid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(targetUid: String): Result<String> {
        if (!isAuthenticated) return Result.failure(Exception("Arkadaşlık isteği için giriş yapmalısın."))
        if (targetUid.isBlank() || targetUid == currentUid) {
            return Result.failure(Exception("Kendine arkadaşlık isteği gönderemezsin."))
        }
        return try {
            val existingFriend = rtdb.reference.child("friends").child(currentUid).child(targetUid).get().await()
            if (existingFriend.exists()) return Result.failure(Exception("Bu oyuncu zaten arkadaş listende."))
            val requestRef = rtdb.reference.child("friend_requests").child(targetUid).child(currentUid)
            if (requestRef.get().await().exists()) return Result.failure(Exception("Bu oyuncuya zaten istek göndermişsin."))
            val request = FriendRequest(
                fromUid = currentUid,
                fromName = currentUserName,
                timestamp = System.currentTimeMillis()
            )
            rtdb.reference.updateChildren(
                mapOf(
                    "friend_requests/$targetUid/$currentUid" to request,
                    "friend_requests_sent/$currentUid/$targetUid" to request.timestamp
                )
            ).await()
            Result.success(fetchUserProfile(targetUid).displayName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeIncomingFriendRequests(): Flow<List<FriendRequest>> = callbackFlow {
        val ref = rtdb.reference.child("friend_requests").child(currentUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.children.mapNotNull { child ->
                    child.getValue(FriendRequest::class.java)?.copy(fromUid = child.key ?: "")
                }.sortedByDescending { it.timestamp })
            }
            override fun onCancelled(error: DatabaseError) { trySend(emptyList()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun respondToFriendRequest(request: FriendRequest, accept: Boolean): Result<Unit> {
        return try {
            if (accept) {
                val friend = fetchUserProfile(request.fromUid)
                val me = fetchUserProfile(currentUid)
                rtdb.reference.updateChildren(
                    mapOf(
                        "friends/$currentUid/${request.fromUid}" to friend,
                        "friends/${request.fromUid}/$currentUid" to me,
                        "friend_requests/$currentUid/${request.fromUid}" to null,
                        "friend_requests_sent/${request.fromUid}/$currentUid" to null
                    )
                ).await()
            } else {
                rtdb.reference.updateChildren(
                    mapOf(
                        "friend_requests/$currentUid/${request.fromUid}" to null,
                        "friend_requests_sent/${request.fromUid}/$currentUid" to null
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Arkadaşın güncel Presence durumunu, Win Rate'ini ve Favori Branşını user_directory'den çeker
    suspend fun fetchUserProfile(targetUid: String): FriendUser {
        return try {
            val snap = rtdb.reference.child("user_directory").child(targetUid).get().await()
            FriendUser(
                uid = targetUid,
                displayName = snap.child("displayName").getValue(String::class.java) ?: "Oyuncu",
                inviteCode = snap.child("inviteCode").getValue(String::class.java) ?: "MKV-0000",
                leaguePoints = snap.child("leaguePoints").getValue(Int::class.java) ?: 0,
                presenceState = snap.child("presenceState").getValue(String::class.java) ?: "OFFLINE",
                winRate = snap.child("winRate").getValue(Int::class.java) ?: 0,
                totalMatches = snap.child("totalMatches").getValue(Int::class.java) ?: 0,
                winsCount = snap.child("winsCount").getValue(Int::class.java) ?: 0,
                favoriteSubject = snap.child("favoriteSubject").getValue(String::class.java) ?: "Tarih"
            )
        } catch (e: Exception) {
            FriendUser(uid = targetUid, displayName = "Oyuncu")
        }
    }

    fun observeFriendsWithLivePresence(): Flow<List<FriendUser>> = callbackFlow {
        val friendsRef = rtdb.reference.child("friends").child(currentUid)
        val directoryRef = rtdb.reference.child("user_directory")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val friendUids = snapshot.children.mapNotNull { it.key }
                if (friendUids.isEmpty()) {
                    trySend(emptyList())
                    return
                }
                directoryRef.get().addOnSuccessListener { dirSnap ->
                    val enriched = friendUids.map { fUid ->
                        val uSnap = dirSnap.child(fUid)
                        FriendUser(
                            uid = fUid,
                            displayName = uSnap.child("displayName").getValue(String::class.java)
                                ?: snapshot.child(fUid).child("displayName").getValue(String::class.java)
                                ?: "Oyuncu",
                            inviteCode = uSnap.child("inviteCode").getValue(String::class.java) ?: "",
                            leaguePoints = uSnap.child("leaguePoints").getValue(Int::class.java) ?: 0,
                            presenceState = uSnap.child("presenceState").getValue(String::class.java) ?: "OFFLINE",
                            winRate = uSnap.child("winRate").getValue(Int::class.java) ?: 0,
                            totalMatches = uSnap.child("totalMatches").getValue(Int::class.java) ?: 0,
                            winsCount = uSnap.child("winsCount").getValue(Int::class.java) ?: 0,
                            favoriteSubject = uSnap.child("favoriteSubject").getValue(String::class.java) ?: "Tarih"
                        )
                    }
                    trySend(enriched)
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        friendsRef.addValueEventListener(listener)
        awaitClose { friendsRef.removeEventListener(listener) }
    }

    // 8. 1'E 1 GERÇEK ZAMANLI SOHBET (chats/{chatId}) VE HIZLI DÜELLO DAVETİ
    fun getDirectChatId(friendUid: String): String {
        val sorted = listOf(currentUid, friendUid).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun observeDirectChat(friendUid: String): Flow<List<ChatMessage>> = callbackFlow {
        val chatId = getDirectChatId(friendUid)
        val chatRef = rtdb.reference.child("chats").child(chatId).child("messages")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val msgs = snapshot.children.mapNotNull { it.getValue(ChatMessage::class.java) }.takeLast(40)
                trySend(msgs)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        chatRef.addValueEventListener(listener)
        awaitClose { chatRef.removeEventListener(listener) }
    }

    suspend fun sendDirectMessage(friendUid: String, text: String, inviteRoomId: String = "") {
        if (text.isBlank() && inviteRoomId.isBlank()) return
        val chatId = getDirectChatId(friendUid)
        val msgRef = rtdb.reference.child("chats").child(chatId).child("messages").push()
        val msg = ChatMessage(
            id = msgRef.key ?: "",
            senderUid = currentUid,
            senderName = currentUserName,
            message = text.trim(),
            inviteRoomId = inviteRoomId,
            timestamp = System.currentTimeMillis()
        )
        msgRef.setValue(msg).await()
    }

    suspend fun sendRoomMessage(roomId: String, text: String) {
        if (text.isBlank()) return
        val cleanRoomId = sanitizeKey(roomId)
        val msgRef = rtdb.reference.child("rooms").child(cleanRoomId).child("messages").push()
        val msg = ChatMessage(
            id = msgRef.key ?: "",
            senderUid = currentUid,
            senderName = currentUserName,
            message = text.trim(),
            timestamp = System.currentTimeMillis()
        )
        msgRef.setValue(msg).await()
    }

    suspend fun sendRoomInviteToFriend(
        friendUid: String,
        roomId: String,
        examType: String,
        topicName: String
    ): Result<Unit> {
        return try {
            val invRef = rtdb.reference.child("invitations").child(friendUid).push()
            val invite = RoomInvitation(
                inviteId = invRef.key ?: "",
                roomId = roomId,
                fromUid = currentUid,
                fromName = currentUserName,
                examType = examType,
                topicName = topicName,
                timestamp = System.currentTimeMillis()
            )
            val inviteId = invite.inviteId
            rtdb.reference.updateChildren(
                mapOf(
                    "invitations/$friendUid/$inviteId" to invite,
                    "invitations_sent/$currentUid/$inviteId" to mapOf(
                        "inviteId" to inviteId,
                        "recipientUid" to friendUid
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeIncomingInvitations(): Flow<List<RoomInvitation>> = callbackFlow {
        val ref = rtdb.reference.child("invitations").child(currentUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(RoomInvitation::class.java) }
                trySend(list)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun removeInvitation(inviteId: String) {
        if (inviteId.isBlank()) return
        val inviteRef = rtdb.reference.child("invitations").child(currentUid).child(inviteId)
        inviteRef.removeValue().await()
    }
}
