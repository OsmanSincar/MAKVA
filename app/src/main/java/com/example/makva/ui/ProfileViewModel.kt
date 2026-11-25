package com.example.makva.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.makva.data.local.BadgeEntity
import com.example.makva.data.repository.MakvaRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val userName: String = "Osman",
    val levelBadgeText: String = "✨ Seviye 13 - Kıdemli Öğrenci",
    val leagueTitleText: String = "Altın Lig • 1250 RP",
    val examTarget: String = "KPSS 2026",
    val badges: List<BadgeEntity> = emptyList(),
    val unlockedCount: Int = 2,
    val totalBadges: Int = 4
)

class ProfileViewModel(
    private val repository: MakvaRepository
) : ViewModel() {

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.userProgressFlow,
        repository.badgesFlow
    ) { progress, badgeList ->

        val level = progress?.currentLevel ?: 13
        val title = progress?.levelTitle ?: "Kıdemli Öğrenci"
        val league = progress?.leagueName ?: "Altın Lig"
        val rp = progress?.leaguePoints ?: 1250
        val target = progress?.examTarget ?: "KPSS 2026"
        val unlocked = badgeList.count { it.isUnlocked }

        ProfileUiState(
            levelBadgeText = "✨ Seviye $level - $title",
            leagueTitleText = "$league • $rp RP",
            examTarget = target,
            badges = badgeList,
            unlockedCount = unlocked,
            totalBadges = if (badgeList.isNotEmpty()) badgeList.size else 4
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    fun updateExamTarget(newTarget: String) {
        viewModelScope.launch {
            repository.updateExamTarget(newTarget)
        }
    }
}

class ProfileViewModelFactory(
    private val repository: MakvaRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ProfileViewModel(repository) as T
        }
        throw IllegalArgumentException("Bilinmeyen ViewModel sınıfı")
    }
}