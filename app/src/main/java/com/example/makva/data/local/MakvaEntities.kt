package com.example.makva.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "topics")
data class TopicEntity(
    @PrimaryKey val id: Int,
    val examType: String = "KPSS",     // "KPSS", "AGS"
    val subjectName: String,           // "Tarih", "Coğrafya"...
    val topicName: String,             // Ana Ünite: "İslamiyet Öncesi Türk Tarihi"
    val subTopicName: String = "",     // Alt Başlık: "Orta Asya Kültür Merkezleri ve İskitler"
    val questionCount: Int = 0,
    val successRate: Int = 0,
    val totalAnswered: Int = 0,
    val correctAnswers: Int = 0
)

/** Returns the user-facing subject name without repeating the exam name. */
fun TopicEntity.displaySubjectName(): String = when {
    examType.equals("AGS", ignoreCase = true) && subjectName.equals("AGS Tarih", ignoreCase = true) -> "Tarih"
    examType.equals("AGS", ignoreCase = true) && subjectName.equals("AGS Türkiye Coğrafyası", ignoreCase = true) -> "Coğrafya"
    else -> subjectName
}

@Entity(
    tableName = "flashcards",
    indices = [Index(value = ["externalId"], unique = true)]
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val externalId: String = "",
    val examType: String = "KPSS",
    val subjectName: String = "Tarih",
    val topicId: Int,                  // Alt başlığın (TopicEntity) benzersiz ID'si
    val topicTitle: String,            // "Tarih • İslamiyet Öncesi Türk Tarihi • Orta Asya..."
    val question: String,
    val answer: String,
    val optionsJson: String = "",
    val leitnerBox: Int = 1,
    val nextReviewDate: Long = System.currentTimeMillis(),
    val lastResult: Boolean? = null
)

@Entity(tableName = "user_progress")
data class UserProgressEntity(
    @PrimaryKey val id: Int = 1,
    val streakCount: Int = 0,
    val totalCardsReviewed: Int = 0,
    val correctAnswersCount: Int = 0,
    val dailyTarget: Int = 15,
    val leaguePoints: Int = 0,
    val examTarget: String = "KPSS 2026",
    val bossWins: Int = 0,
    val lastActiveDate: Long = System.currentTimeMillis()
) {
    val overallSuccessRate: Int
        get() = if (totalCardsReviewed > 0) {
            ((correctAnswersCount.toFloat() / totalCardsReviewed) * 100).toInt()
        } else 0

    val currentLevel: Int
        get() = (correctAnswersCount / 10) + 1

    val levelTitle: String
        get() = when {
            correctAnswersCount < 50 -> "Çırak Öğrenci"
            correctAnswersCount < 150 -> "Kalfa Öğrenci"
            correctAnswersCount < 300 -> "Kıdemli Öğrenci"
            else -> "Usta Bilgin"
        }

    val leagueName: String
        get() = when {
            leaguePoints < 250 -> "Başlangıç Ligi"
            leaguePoints < 500 -> "Bronz Lig"
            leaguePoints < 1000 -> "Gümüş Lig"
            leaguePoints < 2500 -> "Altın Lig"
            else -> "Elmas Lig"
        }

    val leagueBadgeEmoji: String
        get() = when {
            leaguePoints < 250 -> "🛡️"
            leaguePoints < 500 -> "🥉"
            leaguePoints < 1000 -> "🥈"
            leaguePoints < 2500 -> "🥇"
            else -> "💎"
        }
}

@Entity(tableName = "daily_stats")
data class DailyStatEntity(
    @PrimaryKey val dayIndex: Int,
    val dayLabel: String,
    val cardsSolved: Int
)

@Entity(tableName = "badges")
data class BadgeEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val category: String,
    val targetValue: Int,
    val currentValue: Int,
    val isUnlocked: Boolean,
    val accentColorHex: String
)
