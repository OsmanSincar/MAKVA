package com.example.makva.ui

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.databinding.LayoutBottomSheetCreateRoomBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class CreateRoomBottomSheetFragment(
    private val onRoomCreatedCallback: ((String) -> Unit)? = null
) : BottomSheetDialogFragment() {

    private var _binding: LayoutBottomSheetCreateRoomBinding? = null
    private val binding get() = _binding!!

    private val socialManager = SocialArenaManager()

    private var selectedTopic = "Tarih"
    private var selectedQuestionCount = 10
    private var selectedCapacity = 4

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutBottomSheetCreateRoomBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnCloseCreateSheet.setOnClickListener { dismiss() }

        // 1. Konu Kartı Seçimleri
        binding.cardTopicTarih.setOnClickListener { selectTopic("Tarih") }
        binding.cardTopicCografya.setOnClickListener { selectTopic("Coğrafya") }
        binding.cardTopicGenelKultur.setOnClickListener { selectTopic("Genel Kültür") }

        // 2. Soru Sayısı Hızlı Hap Seçimleri (10, 25, 50, 100) + Slider (5..100)
        binding.pillQ10.setOnClickListener { updateQuestionCount(10, updateSlider = true) }
        binding.pillQ25.setOnClickListener { updateQuestionCount(25, updateSlider = true) }
        binding.pillQ50.setOnClickListener { updateQuestionCount(50, updateSlider = true) }
        binding.pillQ100.setOnClickListener { updateQuestionCount(100, updateSlider = true) }

        binding.sliderQuestionCount.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                updateQuestionCount(value.toInt(), updateSlider = false)
            }
        }

        // 3. Oda Kapasitesi Seçimleri (2, 4, 8 Kişi)
        binding.pillCap2.setOnClickListener { selectCapacity(2) }
        binding.pillCap4.setOnClickListener { selectCapacity(4) }
        binding.pillCap8.setOnClickListener { selectCapacity(8) }

        // 4. Odayı Kur Butonu
        binding.btnConfirmCreateRoom.setOnClickListener {
            binding.btnConfirmCreateRoom.isEnabled = false
            binding.btnConfirmCreateRoom.text = "⏳ Oda Kuruluyor..."

            viewLifecycleOwner.lifecycleScope.launch {
                val result = socialManager.createRoom(
                    hostId = socialManager.currentUid,
                    topic = selectedTopic,
                    capacity = selectedCapacity,
                    questionCount = selectedQuestionCount,
                )

                result.onSuccess { roomId ->
                    Toast.makeText(
                        requireContext(),
                        "Oda hazır: #$roomId ($selectedTopic • $selectedQuestionCount Soru)",
                        Toast.LENGTH_SHORT
                    ).show()

                    onRoomCreatedCallback?.invoke(roomId)

                    val navController = findNavController()
                    if (navController.currentDestination?.id != R.id.multiplayerLobbyFragment) {
                        val bundle = bundleOf("createdRoomId" to roomId)
                        navController.navigate(R.id.multiplayerLobbyFragment, bundle)
                    }
                    dismiss()
                }.onFailure { err ->
                    _binding?.let { b ->
                        b.btnConfirmCreateRoom.isEnabled = true
                        b.btnConfirmCreateRoom.text = "Odayı Kur ve Bekleme Odasına Geç"
                        Snackbar.make(
                            b.root,
                            "Hata: ${err.localizedMessage ?: "Bağlantı kontrol edilmeli"}",
                            Snackbar.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    private fun selectTopic(topic: String) {
        selectedTopic = topic

        val isTarih = topic == "Tarih"
        val isCografya = topic == "Coğrafya"
        val isGenel = topic == "Genel Kültür"

        binding.cardTopicTarih.setCardBackgroundColor(Color.parseColor(if (isTarih) "#FAF5FF" else "#FFFFFF"))
        binding.cardTopicTarih.strokeColor = Color.parseColor(if (isTarih) "#7C3AED" else "#E5E7EB")
        binding.checkTopicTarih.visibility = if (isTarih) View.VISIBLE else View.GONE

        binding.cardTopicCografya.setCardBackgroundColor(Color.parseColor(if (isCografya) "#FAF5FF" else "#FFFFFF"))
        binding.cardTopicCografya.strokeColor = Color.parseColor(if (isCografya) "#7C3AED" else "#E5E7EB")
        binding.checkTopicCografya.visibility = if (isCografya) View.VISIBLE else View.GONE

        binding.cardTopicGenelKultur.setCardBackgroundColor(Color.parseColor(if (isGenel) "#FAF5FF" else "#FFFFFF"))
        binding.cardTopicGenelKultur.strokeColor = Color.parseColor(if (isGenel) "#7C3AED" else "#E5E7EB")
        binding.checkTopicGenelKultur.visibility = if (isGenel) View.VISIBLE else View.GONE
    }

    private fun updateQuestionCount(count: Int, updateSlider: Boolean) {
        selectedQuestionCount = count.coerceIn(5, 100)
        if (updateSlider) {
            binding.sliderQuestionCount.value = selectedQuestionCount.toFloat()
        }

        val approxMinutes = ((selectedQuestionCount * 15) / 60).coerceAtLeast(1)
        binding.tvQuestionCountLabel.text = "Soru Sayısı: $selectedQuestionCount Soru"
        binding.tvEstimatedDuration.text = "Yaklaşık $approxMinutes dk."

        val pills = listOf(
            10 to binding.pillQ10,
            25 to binding.pillQ25,
            50 to binding.pillQ50,
            100 to binding.pillQ100
        )
        pills.forEach { (valNum, tv) ->
            styleSegmentedPill(tv, "$valNum", selectedQuestionCount == valNum)
        }
    }

    private fun selectCapacity(cap: Int) {
        selectedCapacity = cap
        styleSegmentedPill(binding.pillCap2, "2 kişi", cap == 2)
        styleSegmentedPill(binding.pillCap4, "4 kişi", cap == 4)
        styleSegmentedPill(binding.pillCap8, "8 kişi", cap == 8)
    }

    private fun styleSegmentedPill(tv: TextView, rawText: String, isSelected: Boolean) {
        if (isSelected) {
            tv.setBackgroundColor(Color.WHITE)
            tv.setTextColor(Color.parseColor("#6D28D9"))
            tv.text = "✓ $rawText"
        } else {
            tv.setBackgroundColor(Color.TRANSPARENT)
            tv.setTextColor(Color.parseColor("#4B5563"))
            tv.text = rawText
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}