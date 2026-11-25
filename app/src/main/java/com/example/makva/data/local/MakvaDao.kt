package com.example.makva.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MakvaDao {

    @Query("SELECT COUNT(*) FROM flashcards")
    suspend fun getCardsCount(): Int

    @Query("SELECT * FROM flashcards WHERE examType = :examType")
    suspend fun getAllCardsByExam(examType: String): List<CardEntity>

    @Query("SELECT * FROM flashcards")
    suspend fun getAllCards(): List<CardEntity>

    @Query("SELECT * FROM flashcards WHERE topicId IN (:topicIds)")
    suspend fun getCardsByTopicIds(topicIds: List<Int>): List<CardEntity>

    // Seçilen sınav türü ve seçilen konu ID'lerine göre kesin filtre
    @Query("SELECT * FROM flashcards WHERE examType = :examType AND topicId IN (:topicIds)")
    suspend fun getCardsByExamAndTopicIds(examType: String, topicIds: List<Int>): List<CardEntity>

    @Query("SELECT * FROM flashcards WHERE examType = :examType AND topicTitle LIKE '%' || :keyword || '%'")
    suspend fun getCardsByExamAndKeyword(examType: String, keyword: String): List<CardEntity>

    @Query("SELECT * FROM topics WHERE examType = :examType ORDER BY subjectName ASC, topicName ASC")
    suspend fun getTopicsByExam(examType: String): List<TopicEntity>

    @Query("SELECT * FROM topics ORDER BY totalAnswered DESC")
    fun getAllTopicsFlow(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM topics WHERE totalAnswered > 0 AND successRate < 60 ORDER BY successRate ASC LIMIT 1")
    fun getWeakestTopicFlow(): Flow<TopicEntity?>

    @Query("SELECT * FROM topics WHERE totalAnswered > 0 ORDER BY successRate DESC, totalAnswered DESC LIMIT 1")
    fun getStrongestTopicFlow(): Flow<TopicEntity?>

    @Query("SELECT * FROM topics ORDER BY subjectName ASC, topicName ASC")
    suspend fun getAllTopicsOnce(): List<TopicEntity>

    @Query("SELECT * FROM user_progress WHERE id = 1")
    fun getUserProgressFlow(): Flow<UserProgressEntity?>

    @Query("SELECT * FROM user_progress WHERE id = 1")
    suspend fun getUserProgressOnce(): UserProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateUserProgress(progress: UserProgressEntity)

    @Query("SELECT * FROM daily_stats ORDER BY dayIndex ASC")
    fun getWeeklyStatsFlow(): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM daily_stats WHERE dayIndex = :dayIndex")
    suspend fun getDailyStatByDay(dayIndex: Int): DailyStatEntity?

    @Query("UPDATE daily_stats SET cardsSolved = cardsSolved + :count WHERE dayIndex = :dayIndex")
    suspend fun addDailyStats(dayIndex: Int, count: Int)

    @Query("UPDATE daily_stats SET cardsSolved = 0")
    suspend fun resetWeeklyStats()

    @Query("SELECT * FROM badges ORDER BY id ASC")
    fun getBadgesFlow(): Flow<List<BadgeEntity>>

    @Query("SELECT * FROM badges ORDER BY id ASC")
    suspend fun getBadgesOnce(): List<BadgeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBadges(badges: List<BadgeEntity>)

    @Query("UPDATE user_progress SET examTarget = :newTarget WHERE id = 1")
    suspend fun updateExamTarget(newTarget: String)

    @Query("SELECT COUNT(*) FROM flashcards WHERE nextReviewDate <= :currentTime")
    fun getDueCardsCountFlow(currentTime: Long): Flow<Int>

    @Query("SELECT * FROM flashcards WHERE examType = :examType AND nextReviewDate <= :currentTime ORDER BY leitnerBox ASC, nextReviewDate ASC LIMIT :limit")
    suspend fun getDueCards(examType: String, currentTime: Long, limit: Int = 15): List<CardEntity>

    @Query("SELECT * FROM flashcards WHERE examType = :examType ORDER BY RANDOM() LIMIT :limit")
    suspend fun getPracticeCards(examType: String, limit: Int = 15): List<CardEntity>

    @Update
    suspend fun updateCard(card: CardEntity)

    @Query("SELECT * FROM topics WHERE id = :topicId")
    suspend fun getTopicById(topicId: Int): TopicEntity?

    @Query("SELECT COUNT(*) FROM flashcards WHERE examType = :examType AND nextReviewDate <= :currentTime")
    fun getDueCardsCountFlow(examType: String, currentTime: Long): Flow<Int>

    @Update
    suspend fun updateTopic(topic: TopicEntity)

    @Query("UPDATE topics SET questionCount = :count WHERE id = :topicId")
    suspend fun updateTopicQuestionCount(topicId: Int, count: Int)

    @Query("UPDATE topics SET successRate = 0, totalAnswered = 0, correctAnswers = 0")
    suspend fun resetTopicProgress()

    @Query("UPDATE flashcards SET leitnerBox = 1, nextReviewDate = :now, lastResult = NULL")
    suspend fun resetCardProgress(now: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTopicsIgnoreExisting(topics: List<TopicEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCardsIgnoreExisting(cards: List<CardEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyStats(stats: List<DailyStatEntity>)

    // Hesap silme / Çıkış yapma durumunda yerel verileri sıfırlama
    @Query("DELETE FROM user_progress")
    suspend fun clearUserProgress()

    @Query("DELETE FROM daily_stats")
    suspend fun clearDailyStats()

    @Query("DELETE FROM flashcards")
    suspend fun clearCards()
}
