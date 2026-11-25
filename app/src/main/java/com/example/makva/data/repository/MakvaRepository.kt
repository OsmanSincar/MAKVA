package com.example.makva.data.repository

import android.content.Context
import com.example.makva.data.local.*
import com.example.makva.data.remote.FirebaseSyncManager
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.concurrent.TimeUnit

class MakvaRepository(
    private val dao: MakvaDao,
    private val syncManager: FirebaseSyncManager = FirebaseSyncManager(dao)
) {
    val userProgressFlow: Flow<UserProgressEntity?> = dao.getUserProgressFlow()
    val weakestTopicFlow: Flow<TopicEntity?> = dao.getWeakestTopicFlow()
    val strongestTopicFlow: Flow<TopicEntity?> = dao.getStrongestTopicFlow()
    val allTopicsFlow: Flow<List<TopicEntity>> = dao.getAllTopicsFlow()
    val weeklyStatsFlow: Flow<List<DailyStatEntity>> = dao.getWeeklyStatsFlow()
    val badgesFlow: Flow<List<BadgeEntity>> = dao.getBadgesFlow()

    fun getDueCardsCountFlow(): Flow<Int> = dao.getDueCardsCountFlow(System.currentTimeMillis())

    suspend fun ensureSeeded() {
        if (dao.getUserProgressOnce() == null) {
            dao.insertOrUpdateUserProgress(MakvaSeedData.getInitialProgress())
            dao.insertBadges(MakvaSeedData.getInitialBadges())
            dao.insertDailyStats(MakvaSeedData.getInitialWeeklyStats())
        }
    }

    suspend fun syncJsonQuestionsIfNeeded(context: Context) {
        ensureSeeded()
        val (topics, cards) = MakvaSeedData.loadFromJson(context)
        if (topics.isNotEmpty()) {
            dao.insertTopicsIgnoreExisting(topics)
            topics.forEach { dao.updateTopicQuestionCount(it.id, it.questionCount) }
        }
        if (cards.isNotEmpty()) dao.insertCardsIgnoreExisting(cards)
    }

    suspend fun getAllTopicsOnce(examType: String = "ALL"): List<TopicEntity> {
        ensureSeeded()
        return if (examType == "ALL") dao.getAllTopicsOnce() else dao.getTopicsByExam(examType)
    }

    private suspend fun activeExam(): String =
        if (dao.getUserProgressOnce()?.examTarget?.startsWith("AGS", true) == true) "AGS" else "KPSS"

    suspend fun getSessionCards(limit: Int = 10): List<CardEntity> {
        ensureSeeded()
        val exam = activeExam()
        val due = dao.getDueCards(exam, System.currentTimeMillis(), limit)
        return due.ifEmpty { dao.getPracticeCards(exam, limit) }
    }

    suspend fun generateQuizQuestions(
        examType: String = "KPSS",
        questionCount: Int = 10,
        topicFilter: String? = null,
        selectedTopicIds: IntArray? = null
    ): List<QuizQuestion> {
        ensureSeeded()
        val sourceCards = when {
            selectedTopicIds != null && selectedTopicIds.isNotEmpty() -> {
                val selected = if (examType == "ALL") dao.getCardsByTopicIds(selectedTopicIds.toList())
                else dao.getCardsByExamAndTopicIds(examType, selectedTopicIds.toList())
                selected
            }
            !topicFilter.isNullOrBlank() && topicFilter != "Karışık" && topicFilter != "Tümü" -> {
                if (examType == "ALL") dao.getAllTopicsOnce()
                    .filter { it.topicName.contains(topicFilter, true) || it.subjectName.contains(topicFilter, true) }
                    .let { topics -> if (topics.isEmpty()) emptyList() else dao.getCardsByTopicIds(topics.map { it.id }) }
                else dao.getCardsByExamAndKeyword(examType, topicFilter)
            }
            examType == "ALL" -> dao.getAllCards()
            else -> dao.getAllCardsByExam(examType)
        }
        if (sourceCards.isEmpty()) return emptyList()

        // Havuz yetersizse soru sayısı havuz boyutuna iner; hiçbir soru aynı oturumda yinelenmez.
        val selectedCards = sourceCards.shuffled().take(questionCount.coerceAtLeast(1).coerceAtMost(sourceCards.size))
        val distractorPool = if (examType == "ALL") dao.getAllCards() else dao.getAllCardsByExam(examType)

        return selectedCards.map { card ->
            val extracted = MakvaSeedData.extractFourOptions(card)
            val options = if (extracted.size >= 4) extracted else {
                (distractorPool.asSequence()
                    .filter { it.id != card.id && it.answer != card.answer }
                    .map { it.answer }.distinct().shuffled().take(3).toList() + card.answer).shuffled()
            }
            QuizQuestion(card.id, card.topicId, card.topicTitle, card.question, options, card.answer)
        }
    }

    suspend fun updateExamTarget(target: String) {
        ensureSeeded()
        dao.updateExamTarget(target)
        syncManager.backupToCloud()
    }

    suspend fun processCardReview(card: CardEntity, isKnown: Boolean) {
        ensureSeeded()
        val now = System.currentTimeMillis()
        val box = if (isKnown) (card.leitnerBox + 1).coerceAtMost(5) else 1
        val delay = when (box) {
            1 -> TimeUnit.MINUTES.toMillis(10)
            2 -> TimeUnit.DAYS.toMillis(1)
            3 -> TimeUnit.DAYS.toMillis(3)
            4 -> TimeUnit.DAYS.toMillis(7)
            else -> TimeUnit.DAYS.toMillis(14)
        }
        dao.updateCard(card.copy(leitnerBox = box, nextReviewDate = now + delay, lastResult = isKnown))
        updateTopicScore(card.topicId, isKnown)
        val progress = dao.getUserProgressOnce() ?: MakvaSeedData.getInitialProgress()
        val updated = progress.copy(
            streakCount = updatedStreak(progress.lastActiveDate, now, progress.streakCount),
            totalCardsReviewed = progress.totalCardsReviewed + 1,
            correctAnswersCount = progress.correctAnswersCount + if (isKnown) 1 else 0,
            leaguePoints = progress.leaguePoints + if (isKnown) 5 else 0,
            lastActiveDate = now
        )
        dao.insertOrUpdateUserProgress(updated)
        incrementTodayChart(1, progress.lastActiveDate, now)
        evaluateBadges(updated)
        syncManager.backupToCloud()
    }

    suspend fun completeQuizSession(totalQuestions: Int, correctCount: Int, earnedRp: Int) {
        ensureSeeded()
        val progress = dao.getUserProgressOnce() ?: MakvaSeedData.getInitialProgress()
        val now = System.currentTimeMillis()
        val updated = progress.copy(
            streakCount = updatedStreak(progress.lastActiveDate, now, progress.streakCount),
            totalCardsReviewed = progress.totalCardsReviewed + totalQuestions,
            correctAnswersCount = progress.correctAnswersCount + correctCount,
            leaguePoints = (progress.leaguePoints + earnedRp).coerceAtLeast(0),
            lastActiveDate = now
        )
        dao.insertOrUpdateUserProgress(updated)
        incrementTodayChart(totalQuestions, progress.lastActiveDate, now)
        evaluateBadges(updated)
        syncManager.backupToCloud()
    }

    suspend fun recordQuizTopicAttempt(topicId: Int, isCorrect: Boolean) = updateTopicScore(topicId, isCorrect)

    private suspend fun updateTopicScore(topicId: Int, isCorrect: Boolean) {
        dao.getTopicById(topicId)?.let { topic ->
            val total = topic.totalAnswered + 1
            val correct = topic.correctAnswers + if (isCorrect) 1 else 0
            dao.updateTopic(topic.copy(totalAnswered = total, correctAnswers = correct, successRate = correct * 100 / total))
        }
    }

    private fun updatedStreak(lastActive: Long, now: Long, streak: Int): Int {
        val last = Calendar.getInstance().apply { timeInMillis = lastActive }.startOfDay()
        val today = Calendar.getInstance().apply { timeInMillis = now }.startOfDay()
        if (last.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            last.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) return streak.coerceAtLeast(1)
        last.add(Calendar.DAY_OF_YEAR, 1)
        return if (last.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            last.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) streak + 1 else 1
    }

    private suspend fun incrementTodayChart(count: Int, lastActive: Long, now: Long) {
        val lastWeek = Calendar.getInstance().apply { timeInMillis = lastActive }.startOfWeek()
        val thisWeek = Calendar.getInstance().apply { timeInMillis = now }.startOfWeek()
        if (lastActive > 0 && (lastWeek.get(Calendar.YEAR) != thisWeek.get(Calendar.YEAR) ||
                lastWeek.get(Calendar.DAY_OF_YEAR) != thisWeek.get(Calendar.DAY_OF_YEAR))) {
            dao.resetWeeklyStats()
        }
        val day = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.DAY_OF_WEEK)
        dao.addDailyStats(if (day == Calendar.SUNDAY) 7 else day - 1, count)
    }

    private fun Calendar.startOfDay(): Calendar = apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun Calendar.startOfWeek(): Calendar = startOfDay().apply {
        // Grafik etiketleri Pzt–Paz olduğu için cihazın dil/bölge ayarından bağımsız Pazartesi başlangıcı.
        val offset = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        add(Calendar.DAY_OF_YEAR, -offset)
    }

    private suspend fun evaluateBadges(progress: UserProgressEntity) {
        val badges = dao.getBadgesOnce().ifEmpty { MakvaSeedData.getInitialBadges() }
        dao.insertBadges(badges.map { badge ->
            val value = when (badge.category) {
                "STREAK_7", "STREAK_30" -> progress.streakCount
                "BOSS_1" -> progress.bossWins
                "CARDS_150" -> progress.totalCardsReviewed
                else -> badge.currentValue
            }
            badge.copy(currentValue = value, isUnlocked = value >= badge.targetValue)
        })
    }

    suspend fun clearAllLocalDataOnSignOut() {
        dao.clearUserProgress()
        dao.clearDailyStats()
        dao.resetTopicProgress()
        dao.resetCardProgress(System.currentTimeMillis())
        dao.insertOrUpdateUserProgress(MakvaSeedData.getInitialProgress())
        dao.insertDailyStats(MakvaSeedData.getInitialWeeklyStats())
        dao.insertBadges(MakvaSeedData.getInitialBadges())
    }
}
