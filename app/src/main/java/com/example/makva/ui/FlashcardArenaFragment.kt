package com.example.makva.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.local.CardEntity
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.databinding.FragmentFlashcardArenaBinding
import kotlinx.coroutines.launch

class FlashcardArenaFragment : Fragment() {

    private var _binding: FragmentFlashcardArenaBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FlashcardArenaViewModel by viewModels {
        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        FlashcardArenaViewModelFactory(MakvaRepository(dao))
    }

    private var isShowingBack = false
    private var isAnimating = false
    private var lastDisplayedCardId: Int = -1
    private var hasNavigatedToResult = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFlashcardArenaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val scale = resources.displayMetrics.density
        binding.cardContainer.cameraDistance = 8000 * scale

        binding.btnClose.setOnClickListener {
            findNavController().navigateUp()
        }

        // Sol üst "← Önceki" butonu
        binding.btnPrevCard.setOnClickListener {
            if (!isAnimating) {
                viewModel.goToPreviousCard()
            }
        }

        // Telefonun fiziksel geri tuşuna basıldığında da önceki karta dönsün (ilk karttaysa çıksın)
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (viewModel.uiState.value.canGoBack) {
                        viewModel.goToPreviousCard()
                    } else {
                        isEnabled = false
                        findNavController().navigateUp()
                    }
                }
            }
        )

        binding.cardContainer.setOnClickListener {
            if (!isAnimating) {
                flipCard()
            }
        }

        binding.btnReview.setOnClickListener {
            if (!isAnimating) {
                viewModel.submitAnswer(isKnown = false)
            }
        }

        binding.btnGotIt.setOnClickListener {
            if (!isAnimating) {
                viewModel.submitAnswer(isKnown = true)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (state.isLoading) return@collect

                    if (state.isSessionFinished && !hasNavigatedToResult) {
                        hasNavigatedToResult = true
                        val bundle = bundleOf(
                            "modeTitle" to "Günlük Kart Tekrarı",
                            "totalCount" to state.totalCards,
                            "correctCount" to state.knownCountInSession,
                            "earnedRp" to (state.knownCountInSession * 5)
                        )
                        findNavController().navigate(R.id.testResultFragment, bundle)
                        return@collect
                    }

                    binding.btnPrevCard.visibility = if (state.canGoBack) View.VISIBLE else View.INVISIBLE

                    state.currentCard?.let { card ->
                        updateCardUi(card, state.currentIndex, state.totalCards, state.progressPercentage)
                    }
                }
            }
        }
    }

    private fun updateCardUi(card: CardEntity, index: Int, total: Int, progress: Int) {
        binding.tvTopicName.text = card.topicTitle
        binding.tvCounter.text = "${index + 1} / $total"
        binding.progressBar.setProgressCompat(progress, true)

        if (card.id != lastDisplayedCardId) {
            lastDisplayedCardId = card.id
            resetCardToFront()
        }

        binding.tvQuestion.text = card.question
        binding.tvAnswer.text = card.answer
        binding.tvLeitnerBadgeFront.text = "Leitner Kutu ${card.leitnerBox}"
    }

    private fun flipCard() {
        isAnimating = true
        binding.cardContainer.animate()
            .rotationY(90f)
            .setDuration(150)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction {
                if (isShowingBack) {
                    binding.cardBack.visibility = View.GONE
                    binding.cardFront.visibility = View.VISIBLE
                    isShowingBack = false
                } else {
                    binding.cardFront.visibility = View.GONE
                    binding.cardBack.visibility = View.VISIBLE
                    isShowingBack = true
                }

                binding.cardContainer.rotationY = -90f
                binding.cardContainer.animate()
                    .rotationY(0f)
                    .setDuration(150)
                    .setInterpolator(DecelerateInterpolator())
                    .withEndAction {
                        isAnimating = false
                    }
                    .start()
            }
            .start()
    }

    private fun resetCardToFront() {
        isShowingBack = false
        binding.cardContainer.rotationY = 0f
        binding.cardBack.visibility = View.GONE
        binding.cardFront.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}