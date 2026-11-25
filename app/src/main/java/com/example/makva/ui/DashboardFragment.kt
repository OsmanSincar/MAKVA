package com.example.makva.ui

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.remote.FirebaseSyncManager
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.databinding.FragmentDashboardBinding
import kotlinx.coroutines.launch

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: DashboardViewModel

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        val syncManager = FirebaseSyncManager(dao)
        val repository = MakvaRepository(dao, syncManager)
        val factory = DashboardViewModelFactory(repository, syncManager)
        viewModel = ViewModelProvider(this, factory)[DashboardViewModel::class.java]

        // Hemen Başla butonu
        binding.btnStartReview.setOnClickListener {
            findNavController().navigate(R.id.action_dashboardFragment_to_flashcardArenaFragment)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    // 1. Kullanıcı Adı ("Merhaba, Misafir 👋" veya gerçek isim)
                    binding.tvGreeting.text = "Merhaba, ${state.userName} 👋"
                    binding.tvDueBadge.text = "${state.dueCardsCount} Kart Bekliyor"

                    // 2. FAZ 3: Seri (Streak) 0 ise Gri Alev ve "0 Gün", >0 ise Turuncu Alev
                    if (state.streakCount > 0) {
                        binding.tvStreakCount.text = "🔥 ${state.streakCount} Gün"
                        binding.tvStreakCount.setTextColor(Color.parseColor("#EA580C"))
                        binding.cardStreak.setCardBackgroundColor(Color.parseColor("#FFF3E6"))
                    } else {
                        binding.tvStreakCount.text = "🩶 0 Gün"
                        binding.tvStreakCount.setTextColor(Color.parseColor("#9CA3AF"))
                        binding.cardStreak.setCardBackgroundColor(Color.parseColor("#F3F4F6"))
                    }

                    // 3. FAZ 1: Misafir Modu İstatistik Gizliliği
                    if (state.isGuest) {
                        binding.tvLearnedCardsCount.text = "Giriş Yap 🔒"
                        binding.tvLearnedCardsCount.textSize = 16f
                        binding.progressLearnedCards.setProgressCompat(0, true)

                        binding.tvSuccessRate.text = "Giriş Yap 🔒"
                        binding.tvSuccessRate.textSize = 16f
                        binding.progressSuccessRate.setProgressCompat(0, true)

                        binding.tvWeaknessText.text = state.weakestTopicText
                        binding.cardWeaknessAlert.setOnClickListener {
                            findNavController().navigate(R.id.authFragment)
                        }
                    } else {
                        binding.tvLearnedCardsCount.textSize = 24f
                        binding.tvLearnedCardsCount.text = state.totalCardsReviewed.toString()
                        val cardProgress = (state.totalCardsReviewed % 100).coerceAtLeast(5)
                        binding.progressLearnedCards.setProgressCompat(cardProgress, true)

                        binding.tvSuccessRate.textSize = 24f
                        binding.tvSuccessRate.text = "%${state.overallSuccessRate}"
                        binding.progressSuccessRate.setProgressCompat(state.overallSuccessRate, true)

                        binding.tvWeaknessText.text = state.weakestTopicText
                        binding.cardWeaknessAlert.setOnClickListener {
                            findNavController().navigate(R.id.action_dashboardFragment_to_flashcardArenaFragment)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}