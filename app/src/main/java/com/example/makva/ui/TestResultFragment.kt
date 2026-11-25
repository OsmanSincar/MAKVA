package com.example.makva.ui

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.remote.RoomPlayer
import com.example.makva.data.remote.RoomObserveResult
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.databinding.FragmentTestResultBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TestResultFragment : Fragment() {

    private var _binding: FragmentTestResultBinding? = null
    private val binding get() = _binding!!

    private val socialManager = SocialArenaManager()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTestResultBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val isOnlineMatch = arguments?.getBoolean("isOnlineMatch", false) ?: false
        val roomCode = arguments?.getString("roomCode").orEmpty()
        val topicSummary = arguments?.getString("topicSummary") ?: "KPSS • Test Arenası"
        val totalCount = arguments?.getInt("totalCount", 10) ?: 10
        val correctCount = arguments?.getInt("correctCount", 0) ?: 0
        val earnedRp = arguments?.getInt("earnedRp", 0) ?: 0
        val wrongCount = (totalCount - correctCount).coerceAtLeast(0)
        val percentage = if (totalCount > 0) ((correctCount.toFloat() / totalCount) * 100).toInt() else 0


        val snapshotArray = arguments?.getStringArray("playersSnapshot") ?: emptyArray()
        val parsedPlayers = snapshotArray.mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size >= 5) {
                RoomPlayer(
                    uid = parts[0],
                    name = parts[1],
                    correctCount = parts[2].toIntOrNull() ?: 0,
                    wrongCount = parts[3].toIntOrNull() ?: 0,
                    score = parts[4].toIntOrNull() ?: 0
                )
            } else null
        }
        if (parsedPlayers.isNotEmpty()) {
            renderOnlinePodiumAndNetTable(parsedPlayers)
        }

        binding.tvResultSubtitle.text = "$topicSummary ($totalCount Soru)"

        if (isOnlineMatch && roomCode.isNotBlank()) {
            // ONLINE MAÇ SONU PODYUM VE NET TABLOSU (image_17e9fb.png)
            binding.layoutOfflineResultContainer.visibility = View.GONE
            binding.layoutOnlineScoreboard.visibility = View.VISIBLE

            val params = binding.btnResultPrimary.layoutParams as ConstraintLayout.LayoutParams
            params.topToBottom = R.id.layoutOnlineScoreboard
            binding.btnResultPrimary.layoutParams = params

            binding.btnResultPrimary.text = "🔄 Aynı Odada Rövanş Oyna"
            binding.btnResultAnalytics.text = "Lobiye Dön"

            viewLifecycleOwner.lifecycleScope.launch {
                val roomResult = socialManager.observeRoomWithClosure(roomCode).first()
                if (roomResult is RoomObserveResult.Active) {
                    renderOnlinePodiumAndNetTable(roomResult.room.players)
                }
            }

            binding.btnResultPrimary.setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    val resetResult = socialManager.resetRoomForRematch(roomCode)
                    if (resetResult.isFailure) {
                        Toast.makeText(
                            requireContext(),
                            resetResult.exceptionOrNull()?.message ?: "Rövanş odası hazırlanamadı.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    val navOptions = NavOptions.Builder()
                        .setPopUpTo(R.id.multiplayerLobbyFragment, true)
                        .build()
                    findNavController().navigate(
                        R.id.multiplayerLobbyFragment,
                        bundleOf("createdRoomId" to roomCode),
                        navOptions
                    )
                }
            }

            binding.btnResultAnalytics.setOnClickListener {
                CoroutineScope(Dispatchers.IO).launch {
                    socialManager.leaveOrDestroyRoom(roomCode)
                }
                val navOptions = NavOptions.Builder()
                    .setPopUpTo(R.id.arenaFragment, false)
                    .build()
                findNavController().navigate(R.id.multiplayerLobbyFragment, null, navOptions)
            }
        } else {
            // OFFLINE SONUÇ EKRANI
            binding.layoutOnlineScoreboard.visibility = View.GONE
            binding.layoutOfflineResultContainer.visibility = View.VISIBLE

            val params = binding.btnResultPrimary.layoutParams as ConstraintLayout.LayoutParams
            params.topToBottom = R.id.layoutOfflineResultContainer
            binding.btnResultPrimary.layoutParams = params

            binding.tvResultModeBadge.text = "OTURUM TAMAMLANDI"
            binding.tvResultPercent.text = "%$percentage"
            binding.circularProgressResult.setProgressCompat(percentage, true)
            binding.tvResultCorrectVal.text = "✅ $correctCount Doğru"
            binding.tvResultWrongVal.text = "❌ $wrongCount Yanlış"
            binding.tvResultEarnedRp.text = "⚡ +$earnedRp RP Lig Puanı Kazandın"

            binding.btnResultPrimary.text = "Ana Sayfaya Dön"
            binding.btnResultAnalytics.text = "📊 Detaylı Analizleri İncele"

            binding.btnResultPrimary.setOnClickListener {
                val navOptions = NavOptions.Builder().setPopUpTo(R.id.dashboardFragment, false).build()
                findNavController().navigate(R.id.dashboardFragment, null, navOptions)
            }
            binding.btnResultAnalytics.setOnClickListener {
                val navOptions = NavOptions.Builder().setPopUpTo(R.id.dashboardFragment, false).build()
                findNavController().navigate(R.id.analyticsFragment, null, navOptions)
            }
        }
    }

    private fun renderOnlinePodiumAndNetTable(players: List<RoomPlayer>) {
        val sorted = players.sortedByDescending { it.score }
        val myUid = socialManager.currentUid
        val myRank = sorted.indexOfFirst { it.uid == myUid } + 1

        binding.tvResultTitle.text = if (myRank == 1) "Tebrikler, 1. Oldun! 🏆" else "Maçı $myRank. Tamamladın! ⚔️"
        binding.tvTablePlayerCount.text = "👥 ${sorted.size} oyuncu"

        // Podyum İsim ve RP'leri
        sorted.getOrNull(0)?.let { p1 ->
            binding.tvPodium1Name.text = if (p1.uid == myUid) "${p1.name} (Sen)" else p1.name
            binding.tvPodium1Rp.text = "+${p1.score} RP"
        }
        sorted.getOrNull(1)?.let { p2 ->
            binding.tvPodium2Name.text = if (p2.uid == myUid) "${p2.name} (Sen)" else p2.name
            binding.tvPodium2Rp.text = "+${p2.score} RP"
        }
        sorted.getOrNull(2)?.let { p3 ->
            binding.tvPodium3Name.text = if (p3.uid == myUid) "${p3.name} (Sen)" else p3.name
            binding.tvPodium3Rp.text = "+${p3.score} RP"
        }

        // Detaylı Net Tablosu Satırları (Sıra/Oyuncu | Doğru | Yanlış | Net (4Y=1D) | Kazanılan RP)
        val container = binding.containerMatchTableRows
        container.removeAllViews()

        sorted.forEachIndexed { idx, p ->
            val isMe = (p.uid == myUid)
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor(if (isMe) "#EDE9FE" else "#FFFFFF"))
                setPadding(20, 24, 20, 24)
            }

            val nameTv = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.8f)
                text = if (isMe) "${idx + 1}. ${p.name} (Sen)" else "${idx + 1}. ${p.name}"
                textSize = 12.5f
                setTextColor(Color.parseColor(if (isMe) "#6D28D9" else "#111827"))
            }

            val correctTv = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f)
                gravity = Gravity.CENTER
                text = "${p.correctCount} D"
                textSize = 12.5f
                setTextColor(Color.parseColor("#059669"))
            }

            val wrongTv = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f)
                gravity = Gravity.CENTER
                text = "${p.wrongCount} Y"
                textSize = 12.5f
                setTextColor(Color.parseColor("#EF4444"))
            }

            val netTv = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.1f)
                gravity = Gravity.CENTER
                text = String.format("%.1f Net", p.netScore)
                textSize = 12.5f
                setTextColor(Color.parseColor("#111827"))
            }

            val rpTv = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.1f)
                gravity = Gravity.END
                text = "+${p.score} RP"
                textSize = 12.5f
                setTextColor(Color.parseColor("#6D28D9"))
            }

            row.addView(nameTv)
            row.addView(correctTv)
            row.addView(wrongTv)
            row.addView(netTv)
            row.addView(rpTv)
            container.addView(row)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
