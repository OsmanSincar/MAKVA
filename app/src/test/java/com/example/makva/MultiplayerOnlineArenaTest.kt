package com.example.makva

import com.example.makva.data.remote.RoomPlayer
import com.example.makva.data.remote.chooseNextRoomHost
import com.example.makva.data.remote.haveAllPlayersAnswered
import com.example.makva.data.remote.nextMultiplayerGameState
import org.junit.Assert.*
import org.junit.Test

class MultiplayerOnlineArenaTest {

    @Test
    fun netScoreCalculation_isAccurate_withFourWrongsDeductingOneCorrect() {
        // 4 yanlış 1 doğruyu götürür kuralı doğrulaması
        val player = RoomPlayer(
            uid = "user_1",
            name = "TestPlayer",
            correctCount = 10,
            wrongCount = 4
        )
        // 10 - (4 / 4) = 9.0 Net olmalı
        assertEquals(9.0, player.netScore, 0.001)
    }

    @Test
    fun netScoreCalculation_neverBecomesNegative() {
        val player = RoomPlayer(
            uid = "user_2",
            name = "StrugglingPlayer",
            correctCount = 1,
            wrongCount = 12
        )
        // 1 - 3 = -2 yerine 0.0'a kırpılmalı (coerceAtLeast)
        assertEquals(0.0, player.netScore, 0.001)
    }

    @Test
    fun allPlayersAnswered_triggersStandingsPhaseCondition() {
        val players = listOf(
            RoomPlayer(uid = "p1", answeredQuestionIndex = 2),
            RoomPlayer(uid = "p2", answeredQuestionIndex = 2)
        )
        assertTrue("Tüm oyuncular 2. soruyu cevapladığında Standings fazı tetiklenmeli",
            haveAllPlayersAnswered(players, questionIndex = 2))
    }

    @Test
    fun partialAnswered_doesNotTriggerStandingsPhase() {
        val players = listOf(
            RoomPlayer(uid = "p1", answeredQuestionIndex = 2),
            RoomPlayer(uid = "p2", answeredQuestionIndex = 1) // Henüz cevaplamadı
        )
        assertFalse("Tüm oyuncular cevaplamadan Standings fazına geçilmemeli",
            haveAllPlayersAnswered(players, questionIndex = 2))
    }

    @Test
    fun emptyPlayerList_doesNotTriggerStandings() {
        assertFalse(haveAllPlayersAnswered(emptyList(), questionIndex = 0))
    }

    @Test
    fun gameState_nextQuestion_advancesIndexCorrectly() {
        val state = nextMultiplayerGameState(currentQuestionIndex = 0, totalQuestions = 10, now = 123L)
        assertEquals(1, state.currentQuestionIndex)
        assertEquals("QUESTION", state.phase)
    }

    @Test
    fun gameState_lastQuestionFinishesMatch() {
        val state = nextMultiplayerGameState(currentQuestionIndex = 9, totalQuestions = 10, now = 123L)
        assertEquals(9, state.currentQuestionIndex)
        assertEquals("FINISHED", state.phase)
    }

    @Test
    fun hostLeaving_transfersToHighestScoringRemainingPlayer() {
        val players = listOf(
            RoomPlayer(uid = "host", name = "Host", score = 10),
            RoomPlayer(uid = "p2", name = "Second", score = 80),
            RoomPlayer(uid = "p3", name = "Third", score = 40)
        )
        assertEquals("p2", chooseNextRoomHost(players, leavingUid = "host")?.uid)
    }

    @Test
    fun hostLeavingWithNoOtherPlayers_returnsNoSuccessor() {
        val players = listOf(RoomPlayer(uid = "host", name = "Host"))
        assertEquals(null, chooseNextRoomHost(players, leavingUid = "host"))
    }
}
