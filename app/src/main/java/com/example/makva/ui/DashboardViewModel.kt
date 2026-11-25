package com.example.makva.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.makva.data.remote.FirebaseSyncManager
import com.example.makva.data.local.displaySubjectName
import com.example.makva.data.repository.MakvaRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val isGuest: Boolean = true,
    val userName: String = "Misafir",
    val streakCount: Int = 0,
    val dueCardsCount: Int = 15,
    val totalCardsReviewed: Int = 0,
    val overallSuccessRate: Int = 0,
    val weakestTopicText: String = "Veri analizi için soru çözmeye başla.",
    val hasWeakTopic: Boolean = false
)

class DashboardViewModel(
    private val repository: MakvaRepository,
    private val syncManager: FirebaseSyncManager
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        syncManager.authStateFlow,
        repository.userProgressFlow,
        repository.weakestTopicFlow,
        repository.getDueCardsCountFlow()
    ) { user, progress, weakestTopic, dueCount ->

        val isGuest = (user == null)
        val displayName = if (isGuest) {
            "Misafir"
        } else {
            user?.displayName?.takeIf { it.isNotBlank() } ?: "Öğrenci"
        }

        val reviewed = if (isGuest) 0 else (progress?.totalCardsReviewed ?: 0)
        val successRate = if (isGuest) 0 else (progress?.overallSuccessRate ?: 0)
        val streak = if (isGuest) 0 else (progress?.streakCount ?: 0)

        val weakText = when {
            isGuest -> "🔒 Detaylı konu analizi ve ilerleme takibi için giriş yapmalısın."
            weakestTopic != null -> "⚠️ ${weakestTopic.displaySubjectName()} - ${weakestTopic.topicName} (%${weakestTopic.successRate} Başarı • Tekrar Gerekli)"
            reviewed == 0 -> "💡 Henüz soru çözmedin. Hemen başlayıp ilk analizini oluştur!"
            else -> "✅ Tüm konularda %60 üzeri başarıdasın! Harika gidiyorsun."
        }

        DashboardUiState(
            isGuest = isGuest,
            userName = displayName,
            streakCount = streak,
            dueCardsCount = if (dueCount > 0) dueCount else 15,
            totalCardsReviewed = reviewed,
            overallSuccessRate = successRate,
            weakestTopicText = weakText,
            hasWeakTopic = !isGuest && weakestTopic != null
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )
}

class DashboardViewModelFactory(
    private val repository: MakvaRepository,
    private val syncManager: FirebaseSyncManager
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return DashboardViewModel(repository, syncManager) as T
    }
}
