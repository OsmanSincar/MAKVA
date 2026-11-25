package com.example.makva.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.makva.data.local.DailyStatEntity
import com.example.makva.data.local.displaySubjectName
import com.example.makva.data.repository.MakvaRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AnalyticsUiState(
    val weeklyStats: List<DailyStatEntity> = emptyList(),
    val weeklyTotalCards: Int = 0,
    val trendBadgeText: String = "📈 Yeni Başlangıç",
    val strongSubjectTitle: String = "Henüz Veri Yok",
    val strongSubjectRate: Int = 0,
    val weakSubjectTitle: String = "Henüz Veri Yok",
    val weakSubjectRate: Int = 0,
    val totalSolvedAllTime: Int = 0,
    val accuracyAllTime: Int = 0,
    val estimatedHours: String = "0.0dk"
)

class AnalyticsViewModel(
    repository: MakvaRepository
) : ViewModel() {

    val uiState: StateFlow<AnalyticsUiState> = combine(
        repository.weeklyStatsFlow,
        repository.strongestTopicFlow,
        repository.weakestTopicFlow,
        repository.userProgressFlow
    ) { weeklyList, strongest, weakest, progress ->

        val weeklySum = weeklyList.sumOf { it.cardsSolved }
        val totalReviewed = progress?.totalCardsReviewed ?: 0
        val overallAcc = progress?.overallSuccessRate ?: 0

        // Her soru ortalama 20 saniye sürse toplam çalışma dakikası/saati
        val totalMinutes = (totalReviewed * 20) / 60
        val durationText = if (totalMinutes < 60) {
            "${totalMinutes}dk"
        } else {
            String.format("%.1fs", totalMinutes / 60f)
        }

        val strongTitle = if (strongest != null) {
            "${strongest.displaySubjectName()} %${strongest.successRate}"
        } else "Veri Bekleniyor"

        val weakTitle = when {
            weakest != null -> "${weakest.displaySubjectName()} %${weakest.successRate}"
            totalReviewed > 0 -> "Zayıf Konu Yok 🎉"
            else -> "Veri Bekleniyor"
        }

        val trendText = if (weeklySum > 0) "📈 +$weeklySum Bu Hafta" else "📈 Hazır"

        AnalyticsUiState(
            weeklyStats = weeklyList,
            weeklyTotalCards = weeklySum,
            trendBadgeText = trendText,
            strongSubjectTitle = strongTitle,
            strongSubjectRate = strongest?.successRate ?: 0,
            weakSubjectTitle = weakTitle,
            weakSubjectRate = weakest?.successRate ?: 0,
            totalSolvedAllTime = totalReviewed,
            accuracyAllTime = overallAcc,
            estimatedHours = durationText
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AnalyticsUiState()
    )
}

class AnalyticsViewModelFactory(
    private val repository: MakvaRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AnalyticsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AnalyticsViewModel(repository) as T
        }
        throw IllegalArgumentException("Bilinmeyen ViewModel sınıfı")
    }
}
