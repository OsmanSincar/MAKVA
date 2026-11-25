package com.example.makva.ui

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import com.example.makva.databinding.LayoutBottomSheetLeagueBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class LeagueDetailsBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: LayoutBottomSheetLeagueBinding? = null
    private val binding get() = _binding!!

    companion object {
        fun newInstance(leaguePoints: Int): LeagueDetailsBottomSheetFragment {
            return LeagueDetailsBottomSheetFragment().apply {
                arguments = bundleOf("rp" to leaguePoints)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutBottomSheetLeagueBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val rp = arguments?.getInt("rp", 0) ?: 0

        data class TierInfo(
            val index: Int,
            val name: String,
            val emoji: String,
            val minRp: Int,
            val nextRp: Int,
            val nextName: String
        )

        val currentTier = when {
            rp < 250 -> TierInfo(0, "Başlangıç Ligi", "🛡️", 0, 250, "Bronz Lig")
            rp < 500 -> TierInfo(1, "Bronz Lig", "🥉", 250, 500, "Gümüş Lig")
            rp < 1000 -> TierInfo(2, "Gümüş Lig", "🥈", 500, 1000, "Altın Lig")
            rp < 2500 -> TierInfo(3, "Altın Lig", "🥇", 1000, 2500, "Elmas Lig")
            else -> TierInfo(4, "Elmas Lig", "💎", 2500, 5000, "Zirve")
        }

        binding.tvShieldEmoji.text = currentTier.emoji
        binding.tvSheetLeagueName.text = "${currentTier.name} • $rp RP"

        if (currentTier.index < 4) {
            val span = (currentTier.nextRp - currentTier.minRp).coerceAtLeast(1)
            val earnedInTier = (rp - currentTier.minRp).coerceAtLeast(0)
            val percent = ((earnedInTier.toFloat() / span) * 100).toInt().coerceIn(0, 100)
            val remaining = (currentTier.nextRp - rp).coerceAtLeast(0)

            binding.tvNextLeagueTargetTitle.text = "${currentTier.nextName}'e doğru"
            binding.tvNextLeaguePercent.text = "%$percent"
            binding.progressLeagueNext.setProgressCompat(percent, true)
            binding.tvRangeMinLabel.text = "${currentTier.name.substringBefore(" ")} • ${currentTier.minRp} RP"
            binding.tvRangeMaxLabel.text = "${currentTier.nextName.substringBefore(" ")} • ${currentTier.nextRp} RP"
            binding.tvNextLeagueInfo.text = "${currentTier.nextName}'e terfi için $remaining RP kaldı"
        } else {
            binding.tvNextLeagueTargetTitle.text = "Elmas Lig Zirvesi 👑"
            binding.tvNextLeaguePercent.text = "%100"
            binding.progressLeagueNext.setProgressCompat(100, true)
            binding.tvRangeMinLabel.text = "Elmas • 2500 RP"
            binding.tvRangeMaxLabel.text = "Şampiyon"
            binding.tvNextLeagueInfo.text = "En üst ligdesin! Rekabeti domine ediyorsun."
        }

        val rows = listOf(
            Triple(binding.rowTier0, binding.tvTier0Title, binding.tvTier0Badge),
            Triple(binding.rowTier1, binding.tvTier1Title, binding.tvTier1Badge),
            Triple(binding.rowTier2, binding.tvTier2Title, binding.tvTier2Badge),
            Triple(binding.rowTier3, binding.tvTier3Title, binding.tvTier3Badge),
            Triple(binding.rowTier4, binding.tvTier4Title, binding.tvTier4Badge)
        )

        rows.forEachIndexed { idx, (rowLayout, titleTv, badgeTv) ->
            when {
                idx < currentTier.index -> {
                    rowLayout.setBackgroundColor(Color.TRANSPARENT)
                    titleTv.setTextColor(Color.parseColor("#0F172A"))
                    badgeTv.text = "✓"
                    badgeTv.setBackgroundColor(Color.TRANSPARENT)
                    badgeTv.setTextColor(Color.parseColor("#6D28D9"))
                }
                idx == currentTier.index -> {
                    // Figma'daki eflatun çerçeveli "Şu an" satırı
                    rowLayout.setBackgroundColor(Color.parseColor("#F3E8FF"))
                    titleTv.setTextColor(Color.parseColor("#6D28D9"))
                    badgeTv.text = "Şu an"
                    badgeTv.setBackgroundColor(Color.parseColor("#6D28D9"))
                    badgeTv.setTextColor(Color.WHITE)
                }
                else -> {
                    rowLayout.setBackgroundColor(Color.TRANSPARENT)
                    titleTv.setTextColor(Color.parseColor("#475569"))
                    badgeTv.text = "🔒"
                    badgeTv.setBackgroundColor(Color.TRANSPARENT)
                    badgeTv.setTextColor(Color.parseColor("#94A3B8"))
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}