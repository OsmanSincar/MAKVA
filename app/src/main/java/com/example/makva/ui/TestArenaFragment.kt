package com.example.makva.ui

import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.remote.ArenaRoomState
import com.example.makva.data.remote.RoomPlayer
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.data.repository.QuizQuestion
import com.example.makva.databinding.FragmentTestArenaBinding
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class TestArenaFragment : Fragment() {

    private var _binding: FragmentTestArenaBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: MakvaRepository
    private val socialManager = SocialArenaManager()

    private var roomCode: String = ""
    private var isOnlineMatch: Boolean = false
    private var isHostPlayer: Boolean = false

    private var questions: List<QuizQuestion> = emptyList()
    private var currentIndex = -1
    private var correctCount = 0
    private var earnedRp = 0
    private var remainingSeconds = 15
    private var isOptionLocked = false
    private var lastSelectedOptionIndex: Int = -1

    private var questionTimer: CountDownTimer? = null
    private var standingsTimer: CountDownTimer? = null
    private var onlineRoomJob: Job? = null
    private var isShowingStandings = false
    private var hasFinishedMatch = false

    private data class OptionUiHolder(
        val card: MaterialCardView,
        val badgeCard: MaterialCardView,
        val badgeText: TextView,
        val optionText: TextView,
        val checkIcon: TextView
    )

    private val optionHolders: List<OptionUiHolder>
        get() = listOf(
            OptionUiHolder(binding.cardOption1, binding.cardBadge1, binding.tvBadge1, binding.tvOption1, binding.tvCheck1),
            OptionUiHolder(binding.cardOption2, binding.cardBadge2, binding.tvBadge2, binding.tvOption2, binding.tvCheck2),
            OptionUiHolder(binding.cardOption3, binding.cardBadge3, binding.tvBadge3, binding.tvOption3, binding.tvCheck3),
            OptionUiHolder(binding.cardOption4, binding.cardBadge4, binding.tvBadge4, binding.tvOption4, binding.tvCheck4)
        )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTestArenaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        repository = MakvaRepository(dao)

        roomCode = arguments?.getString("roomCode").orEmpty()
        isOnlineMatch = roomCode.isNotBlank()

        // Çıkış (X) Butonu ve Geri Tuşu -> Çıkış Uyarı Overlay'ini (image_1780f8.png) açar!
        binding.btnCloseQuiz.setOnClickListener {
            binding.overlayExitWarning.visibility = View.VISIBLE
        }

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (binding.overlayExitWarning.visibility == View.VISIBLE) {
                        binding.overlayExitWarning.visibility = View.GONE
                    } else {
                        binding.overlayExitWarning.visibility = View.VISIBLE
                    }
                }
            }
        )

        binding.btnCancelExitDuel.setOnClickListener {
            binding.overlayExitWarning.visibility = View.GONE
        }

        binding.btnConfirmExitDuel.setOnClickListener {
            questionTimer?.cancel()
            standingsTimer?.cancel()
            if (isOnlineMatch) {
                CoroutineScope(Dispatchers.IO).launch {
                    socialManager.leaveOrDestroyRoom(roomCode)
                }
            }
            findNavController().navigateUp()
        }

        optionHolders.forEachIndexed { index, holder ->
            holder.card.setOnClickListener {
                if (!isOptionLocked && questions.isNotEmpty() && currentIndex in questions.indices) {
                    onOptionSelected(index)
                }
            }
        }

        // Offline modda kullanılan "Sonraki soru ->" butonu
        binding.btnNextQuestion.setOnClickListener {
            if (!isOnlineMatch) {
                if (currentIndex + 1 < questions.size) {
                    currentIndex++
                    displayCurrentQuestion()
                } else {
                    viewLifecycleOwner.lifecycleScope.launch {
                        finishQuizSession(null)
                    }
                }
            }
        }

        if (isOnlineMatch) {
            binding.tvArenaSmallTitle.text = "Online Canlı Düello • #$roomCode"
            binding.btnNextQuestion.visibility = View.GONE
            observeSynchronizedOnlineMatch()
        } else {
            val examType = arguments?.getString("examType", "KPSS") ?: "KPSS"
            val requestedCount = arguments?.getInt("questionCount", 10) ?: 10
            val selectedTopicIds = arguments?.getIntArray("selectedTopicIds")
            viewLifecycleOwner.lifecycleScope.launch {
                questions = repository.generateQuizQuestions(
                    examType = examType,
                    questionCount = requestedCount,
                    selectedTopicIds = selectedTopicIds
                )
                if (questions.isNotEmpty()) {
                    currentIndex = 0
                    displayCurrentQuestion()
                }
            }
        }
    }

    // KRİTİK HATA 1 ÇÖZÜMÜ: Firebase rooms/{roomId} üzerinden senkronize soru ve faz takibi
    private fun observeSynchronizedOnlineMatch() {
        onlineRoomJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                socialManager.observeRoomWithClosure(roomCode).collect { result ->
                    when (result) {
                        is com.example.makva.data.remote.RoomObserveResult.Closed -> {
                            if (!hasFinishedMatch) {
                                questionTimer?.cancel()
                                standingsTimer?.cancel()
                                android.widget.Toast.makeText(
                                    requireContext(),
                                    "⚠️ ${result.reason}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                                findNavController().navigateUp()
                            }
                        }
                        is com.example.makva.data.remote.RoomObserveResult.Active -> {
                            val roomState = result.room
                            isHostPlayer = (roomState.hostUid == socialManager.currentUid)

                            if (questions.isEmpty() && roomState.sharedQuestions.isNotEmpty()) {
                                questions = roomState.sharedQuestions
                            }
                            if (questions.isEmpty()) return@collect

                            val serverQIndex = roomState.gameState.currentQuestionIndex
                            val serverPhase = roomState.gameState.phase

                            when (serverPhase) {
                                "QUESTION" -> {
                                    standingsTimer?.cancel()
                                    isShowingStandings = false
                                    binding.overlayLiveStandings.visibility = View.GONE

                                    if (serverQIndex != currentIndex && serverQIndex < questions.size) {
                                        currentIndex = serverQIndex
                                        displayCurrentQuestion()
                                    }
                                }
                                "STANDINGS" -> {
                                    questionTimer?.cancel()
                                    if (!isShowingStandings) {
                                        isShowingStandings = true
                                        showFourSecondStandingsOverlay(roomState)
                                    } else {
                                        renderStandingsRows(roomState.players)
                                    }
                                }
                                "FINISHED" -> {
                                    if (!hasFinishedMatch) {
                                        hasFinishedMatch = true
                                        questionTimer?.cancel()
                                        standingsTimer?.cancel()
                                        finishQuizSession(roomState)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun displayCurrentQuestion() {
        isOptionLocked = false
        lastSelectedOptionIndex = -1
        val q = questions[currentIndex]

        binding.tvQuizQuestionCount.text = "Soru ${currentIndex + 1} / ${questions.size}"
        binding.tvQuizTopic.text = q.topicTitle.uppercase()
        binding.tvQuizQuestionText.text = q.question
        binding.tvQuizScoreBadge.text = "⚡ $earnedRp RP"

        binding.layoutFeedback.visibility = View.INVISIBLE
        binding.btnNextQuestion.visibility = View.INVISIBLE

        optionHolders.forEachIndexed { i, holder ->
            holder.optionText.text = q.options.getOrElse(i) { "" }
            holder.card.setCardBackgroundColor(Color.WHITE)
            holder.card.strokeColor = Color.parseColor("#E5E7EB")
            holder.badgeCard.setCardBackgroundColor(Color.parseColor("#F3F4F6"))
            holder.badgeText.setTextColor(Color.parseColor("#6B7280"))
            holder.optionText.setTextColor(Color.parseColor("#1F2937"))
            holder.checkIcon.visibility = View.GONE
        }

        startQuestionTimer()
    }

    private fun startQuestionTimer() {
        questionTimer?.cancel()
        remainingSeconds = 15
        binding.progressTimer.progress = 100

        questionTimer = object : CountDownTimer(25000, 100) {
            override fun onTick(millisUntilFinished: Long) {
                remainingSeconds = (millisUntilFinished / 1000).toInt() + 1
                val progress = ((millisUntilFinished.toFloat() / 25000f) * 100).toInt()
                _binding?.let {
                    it.tvTimerSeconds.text = "⏱ $remainingSeconds sn (Hız Bonusu: +${remainingSeconds * 2} RP)"
                    it.progressTimer.progress = progress
                }
            }

            override fun onFinish() {
                _binding?.let {
                    remainingSeconds = 0
                    it.tvTimerSeconds.text = "⏱ 0 sn (Süre Doldu!)"
                    it.progressTimer.progress = 0
                    if (!isOptionLocked) {
                        onOptionSelected(-1)
                    }
                }
            }
        }.start()
    }

    private fun onOptionSelected(selectedIndex: Int) {
        isOptionLocked = true
        lastSelectedOptionIndex = selectedIndex
        questionTimer?.cancel()

        val q = questions[currentIndex]
        val selectedAnswer = q.options.getOrNull(selectedIndex)
        val isTimeout = (selectedIndex == -1)
        val isCorrect = (!isTimeout && selectedAnswer == q.correctAnswer)
        val speedBonus = if (isCorrect) remainingSeconds * 2 else 0
        val deltaRp = if (isCorrect) (10 + speedBonus) else 0

        if (isCorrect) {
            correctCount++
            earnedRp += deltaRp
        }

        if (isOnlineMatch) {
            // ONLINE MOD: Doğru cevabı henüz gösterme! Sadece seçilen şıkkı Mor (Kilitlendi) yap.
            if (selectedIndex in optionHolders.indices) {
                val holder = optionHolders[selectedIndex]
                holder.card.setCardBackgroundColor(Color.parseColor("#FAF5FF"))
                holder.card.strokeColor = Color.parseColor("#7C3AED")
                holder.badgeCard.setCardBackgroundColor(Color.parseColor("#6D28D9"))
                holder.badgeText.setTextColor(Color.WHITE)
                holder.optionText.setTextColor(Color.parseColor("#4C1D95"))
                holder.checkIcon.text = "🔒"
                holder.checkIcon.setTextColor(Color.parseColor("#6D28D9"))
                holder.checkIcon.visibility = View.VISIBLE
            }

            binding.tvFeedbackStatus.text = if (isTimeout) {
                "⏱ Süre doldu!"
            } else {
                "🔒 Cevabın kilitlendi!"
            }
            binding.tvFeedbackStatus.setTextColor(Color.parseColor("#6D28D9"))
            binding.tvFeedbackBonus.text = "Diğer oyuncular bekleniyor..."
            binding.layoutFeedback.visibility = View.VISIBLE
            binding.btnNextQuestion.visibility = View.GONE
        } else {
            // OFFLINE MOD: Hemen doğru/yanlış şıkları ve puanı göster
            revealCorrectAndSelectedOptions()
            binding.btnNextQuestion.text = if (currentIndex + 1 == questions.size) "Sonucu Gör  →" else "Sonraki soru  →"
            binding.btnNextQuestion.visibility = View.VISIBLE
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repository.recordQuizTopicAttempt(q.topicId, isCorrect)
            if (isOnlineMatch) {
                socialManager.submitOnlineAnswer(
                    roomId = roomCode,
                    questionIndex = currentIndex,
                    isCorrect = isCorrect,
                    isTimeout = isTimeout,
                    deltaRp = deltaRp
                )
            }
        }
    }

    // 4 SANİYELİK SORU ARASI CANLI PUAN DURUMU (image_1780f8.png)
    private fun showFourSecondStandingsOverlay(roomState: ArenaRoomState) {
        // 1. Herkes cevapladığı için artık şıkların gerçek rengini (Yeşil/Kırmızı) aç!
        revealCorrectAndSelectedOptions()

        val qNum = currentIndex + 1
        binding.tvStandingsCompletedHeader.text = "Soru $qNum / ${questions.size} Tamamlandı"
        binding.tvStandingsCardTitle.text = "⚡ Anlık Sıralama ($qNum. Soru Sonu)"
        binding.tvStandingsPlayerSub.text = "${roomState.players.size} oyuncu • Toplam puan"

        renderStandingsRows(roomState.players)

        standingsTimer?.cancel()
        // Toplam 5.5 saniye: İlk 1.5 saniye oyuncular doğru şıkkı görür, kalan 4 saniye sıralama tablosu ekranda kalır
        standingsTimer = object : CountDownTimer(5500, 250) {
            override fun onTick(millisUntilFinished: Long) {
                val b = _binding ?: return
                if (millisUntilFinished <= 4000L) {
                    if (b.overlayLiveStandings.visibility != View.VISIBLE) {
                        b.overlayLiveStandings.visibility = View.VISIBLE
                    }
                    val sec = (millisUntilFinished / 1000).toInt() + 1
                    b.tvStandingsCountdownPill.text = "⏱ Sonraki soruya geçiş: $sec sn..."
                }
            }

            override fun onFinish() {
                if (isHostPlayer) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        socialManager.advanceToNextQuestionOrFinish(
                            roomId = roomCode,
                            nextIndex = currentIndex + 1,
                            totalQuestions = questions.size
                        )
                    }
                }
            }
        }.start()
    }

    private fun revealCorrectAndSelectedOptions() {
        if (currentIndex !in questions.indices) return
        val q = questions[currentIndex]
        val selectedAnswer = q.options.getOrNull(lastSelectedOptionIndex)
        val isTimeout = (lastSelectedOptionIndex == -1)
        val isCorrect = (!isTimeout && selectedAnswer == q.correctAnswer)
        val speedBonus = if (isCorrect) remainingSeconds * 2 else 0

        binding.tvQuizScoreBadge.text = "⚡ $earnedRp RP"

        if (isCorrect) {
            binding.tvFeedbackStatus.text = "✨ Doğru cevap!"
            binding.tvFeedbackStatus.setTextColor(Color.parseColor("#059669"))
            binding.tvFeedbackBonus.text = "+$speedBonus RP hız bonusu"
        } else {
            binding.tvFeedbackStatus.text = if (isTimeout) "⏱ Süre doldu!" else "❌ Yanlış cevap!"
            binding.tvFeedbackStatus.setTextColor(Color.parseColor("#DC2626"))
            binding.tvFeedbackBonus.text = "+0 RP"
        }

        optionHolders.forEachIndexed { index, holder ->
            val optionText = q.options.getOrNull(index)
            if (optionText == q.correctAnswer) {
                holder.card.setCardBackgroundColor(Color.parseColor("#ECFDF5"))
                holder.card.strokeColor = Color.parseColor("#10B981")
                holder.badgeCard.setCardBackgroundColor(Color.parseColor("#10B981"))
                holder.badgeText.setTextColor(Color.WHITE)
                holder.optionText.setTextColor(Color.parseColor("#047857"))
                holder.checkIcon.text = "✓"
                holder.checkIcon.setTextColor(Color.parseColor("#10B981"))
                holder.checkIcon.visibility = View.VISIBLE
            } else if (index == lastSelectedOptionIndex) {
                holder.card.setCardBackgroundColor(Color.parseColor("#FEF2F2"))
                holder.card.strokeColor = Color.parseColor("#EF4444")
                holder.badgeCard.setCardBackgroundColor(Color.parseColor("#EF4444"))
                holder.badgeText.setTextColor(Color.WHITE)
                holder.optionText.setTextColor(Color.parseColor("#B91C1C"))
                holder.checkIcon.text = "✕"
                holder.checkIcon.setTextColor(Color.parseColor("#EF4444"))
                holder.checkIcon.visibility = View.VISIBLE
            }
        }
        binding.layoutFeedback.visibility = View.VISIBLE
    }

    private fun renderStandingsRows(players: List<RoomPlayer>) {
        val container = binding.containerStandingsRows
        container.removeAllViews()
        val myUid = socialManager.currentUid

        players.sortedByDescending { it.score }.forEachIndexed { idx, player ->
            val isMe = (player.uid == myUid)
            val card = MaterialCardView(requireContext()).apply {
                radius = 36f
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor(if (isMe) "#F5F3FF" else "#FFFFFF"))
                strokeWidth = if (isMe) 3 else 0
                strokeColor = Color.parseColor("#DDD6FE")
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
                layoutParams = params
            }

            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(32, 24, 32, 24)
            }

            val rankTv = TextView(requireContext()).apply {
                text = "${idx + 1}"
                textSize = 15f
                setTextColor(Color.parseColor(if (idx == 0) "#B45309" else "#6B7280"))
                setPadding(16, 8, 28, 8)
            }

            val midCol = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val nameTv = TextView(requireContext()).apply {
                val icon = if (idx == 0) "👑" else "⚔️"
                text = if (isMe) "$icon ${player.name} (Sen)" else "$icon ${player.name}"
                textSize = 15f
                setTextColor(Color.parseColor("#111827"))
            }

            val statusTv = TextView(requireContext()).apply {
                when (player.lastAnswerStatus) {
                    "CORRECT" -> {
                        text = "● Doğru (+${player.lastDeltaRp} RP)"
                        setTextColor(Color.parseColor("#059669"))
                    }
                    "WRONG" -> {
                        text = "● Yanlış (+0 RP)"
                        setTextColor(Color.parseColor("#EF4444"))
                    }
                    else -> {
                        text = "● Süre Doldu"
                        setTextColor(Color.parseColor("#6B7280"))
                    }
                }
                textSize = 12f
            }

            midCol.addView(nameTv)
            midCol.addView(statusTv)

            val rpTv = TextView(requireContext()).apply {
                text = "${player.score} RP"
                textSize = 18f
                setTextColor(Color.parseColor(if (isMe) "#6D28D9" else "#111827"))
            }

            row.addView(rankTv)
            row.addView(midCol)
            row.addView(rpTv)
            card.addView(row)
            container.addView(card)
        }
    }

    private suspend fun finishQuizSession(finalRoomState: ArenaRoomState?) {
        repository.completeQuizSession(
            totalQuestions = questions.size,
            correctCount = correctCount,
            earnedRp = earnedRp
        )

        // Oyuncu sıralamasını JSON/String listesi olarak sonuç ekranına aktar ve arkadaki odayı Firebase'den temizle!
        val playersSnapshotArray = finalRoomState?.players
            ?.sortedByDescending { it.score }
            ?.map { "${it.uid}|${it.name}|${it.correctCount}|${it.wrongCount}|${it.score}" }
            ?.toTypedArray() ?: emptyArray()

        if (isOnlineMatch && finalRoomState != null) {
            val isWinner = finalRoomState.players.maxByOrNull { it.score }?.uid == socialManager.currentUid
            val progress = MakvaDatabase.getDatabase(requireContext()).makvaDao().getUserProgressOnce()
            socialManager.updatePlayerMatchStats(
                isWinner = isWinner,
                newTotalRp = progress?.leaguePoints ?: earnedRp,
                favoriteSubject = finalRoomState.topicName.substringBefore("•").trim()
            )
            // MODÜL 1: Maç bittiğinde sonuç ekranına geçerken arkada kalan aktif odayı Firebase'den temizle!
            if (isHostPlayer) {
                socialManager.cleanupRoomAfterMatchEnd(roomCode)
            }
        }

        if (!isAdded) return
        val bundle = bundleOf(
            "modeTitle" to if (isOnlineMatch) "ONLINE DÜELLO SONA ERDİ" else "Test Arenası Düellosu",
            "totalCount" to questions.size,
            "correctCount" to correctCount,
            "earnedRp" to earnedRp,
            "isOnlineMatch" to isOnlineMatch,
            "roomCode" to roomCode,
            "topicSummary" to (finalRoomState?.topicName ?: "KPSS • Test Arenası"),
            "playersSnapshot" to playersSnapshotArray
        )
        findNavController().navigate(R.id.testResultFragment, bundle)
    }

    override fun onDestroyView() {
        questionTimer?.cancel()
        standingsTimer?.cancel()
        onlineRoomJob?.cancel()
        super.onDestroyView()
        _binding = null
    }
}
