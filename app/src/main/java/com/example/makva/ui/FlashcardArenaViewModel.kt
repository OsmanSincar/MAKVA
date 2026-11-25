package com.example.makva.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.makva.data.local.CardEntity
import com.example.makva.data.repository.MakvaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ArenaUiState(
    val cards: List<CardEntity> = emptyList(),
    val currentIndex: Int = 0,
    val decisions: Map<Int, Boolean> = emptyMap(), // index -> isKnown
    val isSessionFinished: Boolean = false,
    val isLoading: Boolean = true
) {
    val currentCard: CardEntity?
        get() = cards.getOrNull(currentIndex)

    val totalCards: Int
        get() = cards.size

    val canGoBack: Boolean
        get() = currentIndex > 0

    val knownCountInSession: Int
        get() = decisions.values.count { it }

    val progressPercentage: Int
        get() = if (totalCards > 0) (((currentIndex + 1).toFloat() / totalCards) * 100).toInt() else 0
}

class FlashcardArenaViewModel(
    private val repository: MakvaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArenaUiState())
    val uiState: StateFlow<ArenaUiState> = _uiState.asStateFlow()

    init {
        loadSessionCards()
    }

    private fun loadSessionCards() {
        viewModelScope.launch {
            val sessionCards = repository.getSessionCards(limit = 5)
            _uiState.value = ArenaUiState(
                cards = sessionCards,
                currentIndex = 0,
                isLoading = false,
                isSessionFinished = sessionCards.isEmpty()
            )
        }
    }

    fun submitAnswer(isKnown: Boolean) {
        val currentState = _uiState.value
        if (currentState.currentCard == null) return

        val updatedDecisions = currentState.decisions.toMutableMap().apply {
            put(currentState.currentIndex, isKnown)
        }

        val nextIndex = currentState.currentIndex + 1
        if (nextIndex >= currentState.totalCards) {
            // Oturum bitti: Tüm kart kararlarını veritabanına işle
            viewModelScope.launch {
                currentState.cards.forEachIndexed { index, card ->
                    val decision = updatedDecisions[index] ?: false
                    repository.processCardReview(card, decision)
                }
                _uiState.value = currentState.copy(
                    decisions = updatedDecisions,
                    isSessionFinished = true
                )
            }
        } else {
            _uiState.value = currentState.copy(
                currentIndex = nextIndex,
                decisions = updatedDecisions
            )
        }
    }

    // FAZ 2: Yanlışlıkla geçilen önceki karta geri dön
    fun goToPreviousCard() {
        val currentState = _uiState.value
        if (currentState.currentIndex > 0) {
            _uiState.value = currentState.copy(
                currentIndex = currentState.currentIndex - 1
            )
        }
    }
}

class FlashcardArenaViewModelFactory(
    private val repository: MakvaRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FlashcardArenaViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FlashcardArenaViewModel(repository) as T
        }
        throw IllegalArgumentException("Bilinmeyen ViewModel sınıfı")
    }
}