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
import com.example.makva.data.local.DailyStatEntity
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.remote.FirebaseSyncManager
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.databinding.FragmentAnalyticsBinding
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import kotlinx.coroutines.launch

class AnalyticsFragment : Fragment() {

    private var _binding: FragmentAnalyticsBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AnalyticsViewModel
    private lateinit var syncManager: FirebaseSyncManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAnalyticsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        syncManager = FirebaseSyncManager(dao)
        val factory = AnalyticsViewModelFactory(MakvaRepository(dao, syncManager))
        viewModel = ViewModelProvider(this, factory)[AnalyticsViewModel::class.java]

        setupBarChartAppearance()

        binding.btnLoginFromAnalytics.setOnClickListener {
            findNavController().navigate(R.id.authFragment)
        }

        // FAZ 1: Kullanıcının giriş durumunu kontrol et
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                syncManager.authStateFlow.collect { user ->
                    if (user == null) {
                        // Misafir Modu: tvUsername = "Misafir", grafikler GONE, Placeholder VISIBLE
                        binding.tvUsername.text = "Misafir"
                        binding.layoutAnalyticsContent.visibility = View.GONE
                        binding.cardGuestPlaceholder.visibility = View.VISIBLE
                    } else {
                        // Giriş Yapılmış: Gerçek kullanıcı adı ve grafikler VISIBLE
                        binding.tvUsername.text = user.displayName?.takeIf { it.isNotBlank() } ?: "Öğrenci"
                        binding.cardGuestPlaceholder.visibility = View.GONE
                        binding.layoutAnalyticsContent.visibility = View.VISIBLE
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.tvWeeklyTotalCards.text = state.weeklyTotalCards.toString()
                    binding.tvTrendBadge.text = state.trendBadgeText

                    binding.tvStrongSubject.text = state.strongSubjectTitle
                    binding.progressStrong.setProgressCompat(state.strongSubjectRate, true)

                    binding.tvWeakSubject.text = state.weakSubjectTitle
                    binding.progressWeak.setProgressCompat(state.weakSubjectRate, true)

                    binding.tvTotalSolvedStat.text = state.totalSolvedAllTime.toString()
                    binding.tvAccuracyStat.text = "%${state.accuracyAllTime}"
                    binding.tvTotalHoursStat.text = state.estimatedHours

                    if (state.weeklyStats.isNotEmpty()) {
                        updateBarChartData(state.weeklyStats)
                    }
                }
            }
        }
    }

    private fun setupBarChartAppearance() {
        binding.chartAnalytics.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setDrawGridBackground(false)
            setDrawBarShadow(false)
            setScaleEnabled(false)
            setTouchEnabled(true)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(false)
                granularity = 1f
                textColor = Color.parseColor("#6B7280")
                textSize = 12f
            }

            axisLeft.apply {
                axisMinimum = 0f
                setDrawAxisLine(false)
                gridColor = Color.parseColor("#F3F4F6")
                textColor = Color.parseColor("#9CA3AF")
            }

            axisRight.isEnabled = false
        }
    }

    private fun updateBarChartData(weeklyStats: List<DailyStatEntity>) {
        val entries = weeklyStats.mapIndexed { index, stat ->
            BarEntry(index.toFloat(), stat.cardsSolved.toFloat())
        }
        val labels = weeklyStats.map { it.dayLabel }

        val maxCount = weeklyStats.maxOfOrNull { it.cardsSolved } ?: 0
        val barColors = weeklyStats.map { stat ->
            if (stat.cardsSolved == maxCount && maxCount > 0) {
                Color.parseColor("#6D28D9")
            } else {
                Color.parseColor("#C4B5FD")
            }
        }

        val dataSet = BarDataSet(entries, "Günlük Çözülen").apply {
            colors = barColors
            valueTextColor = Color.parseColor("#4B5563")
            valueTextSize = 10f
        }

        binding.chartAnalytics.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
        binding.chartAnalytics.data = BarData(dataSet).apply {
            barWidth = 0.55f
        }
        binding.chartAnalytics.animateY(600)
        binding.chartAnalytics.invalidate()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}