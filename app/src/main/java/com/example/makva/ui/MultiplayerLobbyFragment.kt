package com.example.makva.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.makva.R
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.remote.ArenaRoomState
import com.example.makva.data.remote.ChatMessage
import com.example.makva.data.remote.RoomPlayer
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.databinding.FragmentMultiplayerLobbyBinding
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MultiplayerLobbyFragment : Fragment() {

    private var _binding: FragmentMultiplayerLobbyBinding? = null
    private val binding get() = _binding!!

    private val socialManager = SocialArenaManager()
    private lateinit var repository: MakvaRepository
    private lateinit var roomAdapter: ArenaRoomAdapter

    private var allOpenRooms: List<ArenaRoomState> = emptyList()
    private var selectedCategoryFilter: String = "ALL"

    private var activeRoomState: ArenaRoomState? = null
    private var roomObserverJob: Job? = null
    private var hasNavigatedToMatch = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMultiplayerLobbyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        repository = MakvaRepository(dao)

        binding.btnCloseLobby.setOnClickListener {
            cleanupAndExitRoomIfAny()
            findNavController().navigateUp()
        }

        // Bekleme odasından sol üst ok ile çıkarken odayı temizle (Hayalet oda önleme)
        binding.btnBackToLobbyList.setOnClickListener {
            leaveCurrentWaitingRoomToBrowser()
        }

        // Fiziksel geri tuşunu yakala: Bekleme odasındaysa odayı temizleyip lobiye dön
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (activeRoomState != null) {
                        leaveCurrentWaitingRoomToBrowser()
                    } else {
                        isEnabled = false
                        findNavController().navigateUp()
                    }
                }
            }
        )

        roomAdapter = ArenaRoomAdapter { selectedRoom ->
            joinRoomById(selectedRoom.roomId)
        }
        binding.rvPublicRooms.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPublicRooms.adapter = roomAdapter

        binding.chipFilterAll.setOnClickListener { applyCategoryFilter("ALL") }
        binding.chipFilterTarih.setOnClickListener { applyCategoryFilter("Tarih") }
        binding.chipFilterGenel.setOnClickListener { applyCategoryFilter("Genel") }
        binding.chipFilterCografya.setOnClickListener { applyCategoryFilter("Coğrafya") }

        // "＋ Oda kur" -> Çoklu Konu ve Sınav Seçim Penceresini açar
        binding.btnOpenCreateRoomSheet.setOnClickListener {
            TopicFilterBottomSheetFragment(
                isMultiplayerHost = true,
                onOnlineRoomCreated = { createdRoomId ->
                    openWaitingRoom(createdRoomId)
                }
            ).show(parentFragmentManager, "CreateRoomTopicSheet")
        }

        binding.tvActiveRoomCode.setOnClickListener {
            val code = activeRoomState?.roomId ?: return@setOnClickListener
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Oda Kodu", code))
            Toast.makeText(requireContext(), "Oda kodu kopyalandı: #$code 📋", Toast.LENGTH_SHORT).show()
        }

        binding.btnInviteFriendToRoom.setOnClickListener {
            val room = activeRoomState ?: return@setOnClickListener
            showInviteFriendPicker(room)
        }

        binding.btnSendMessage.setOnClickListener {
            val room = activeRoomState ?: return@setOnClickListener
            val msg = binding.etChatMessage.text?.toString().orEmpty()
            if (msg.isNotBlank()) {
                binding.etChatMessage.setText("")
                viewLifecycleOwner.lifecycleScope.launch {
                    socialManager.sendRoomMessage(room.roomId, msg)
                }
            }
        }

        // EN AZ 2 KİŞİ KONTROLÜ İLE SAVAŞI BAŞLATMA
        binding.btnStartOnlineDuel.setOnClickListener {
            val room = activeRoomState ?: return@setOnClickListener

            if (room.currentPlayersCount < 2) {
                Toast.makeText(
                    requireContext(),
                    "⚠️ Online düelloyu başlatmak için odada en az 2 oyuncu olmalı!",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }

            if (room.hostUid != socialManager.currentUid) {
                Toast.makeText(
                    requireContext(),
                    "Sadece oda sahibi (${room.hostName}) savaşı başlatabilir!",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            binding.btnStartOnlineDuel.isEnabled = false
            binding.btnStartOnlineDuel.text = "⏳ Ortak Sorular Hazırlanıyor..."

            viewLifecycleOwner.lifecycleScope.launch {
                val topicIdsArray = room.selectedTopicIds.toIntArray().takeIf { it.isNotEmpty() }
                val sharedQuestions = repository.generateQuizQuestions(
                    examType = room.examType,
                    questionCount = room.questionCount,
                    topicFilter = room.topicName,
                    selectedTopicIds = topicIdsArray
                )
                socialManager.startSynchronizedMatch(room.roomId, sharedQuestions)
            }
        }

        observeLobbyStreams()

        arguments?.getString("createdRoomId")?.let { newRoomId ->
            arguments?.remove("createdRoomId")
            openWaitingRoom(newRoomId)
        }
        arguments?.getString("joinRoomId")?.let { joinRoomById(it) }
    }

    private fun leaveCurrentWaitingRoomToBrowser() {
        val leavingRoomId = activeRoomState?.roomId
        roomObserverJob?.cancel()
        activeRoomState = null
        binding.layoutWaitingRoom.visibility = View.GONE
        binding.layoutLobbyBrowser.visibility = View.VISIBLE

        if (!leavingRoomId.isNullOrBlank()) {
            CoroutineScope(Dispatchers.IO).launch {
                socialManager.leaveOrDestroyRoom(leavingRoomId)
            }
        }
    }

    private fun cleanupAndExitRoomIfAny() {
        val roomId = activeRoomState?.roomId
        if (!roomId.isNullOrBlank() && !hasNavigatedToMatch) {
            CoroutineScope(Dispatchers.IO).launch {
                socialManager.leaveOrDestroyRoom(roomId)
            }
        }
    }

    private fun applyCategoryFilter(filter: String) {
        selectedCategoryFilter = filter
        val chips = listOf(
            "ALL" to binding.chipFilterAll,
            "Tarih" to binding.chipFilterTarih,
            "Genel" to binding.chipFilterGenel,
            "Coğrafya" to binding.chipFilterCografya
        )
        chips.forEach { (key, tv) ->
            val selected = (key == filter)
            tv.setBackgroundColor(Color.parseColor(if (selected) "#6D28D9" else "#FFFFFF"))
            tv.setTextColor(Color.parseColor(if (selected) "#FFFFFF" else "#4B5563"))
        }
        renderFilteredRooms()
    }

    private fun renderFilteredRooms() {
        val filtered = if (selectedCategoryFilter == "ALL") {
            allOpenRooms
        } else {
            allOpenRooms.filter { it.topicName.contains(selectedCategoryFilter, ignoreCase = true) }
        }
        roomAdapter.submitList(filtered)
        binding.tvOpenRoomsCountBadge.text = filtered.size.toString()
        binding.tvEmptyRoomsHint.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        binding.rvPublicRooms.visibility = if (filtered.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun observeLobbyStreams() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    socialManager.observePublicRooms().collect { rooms ->
                        allOpenRooms = rooms
                        renderFilteredRooms()
                    }
                }

                launch {
                    socialManager.observeIncomingInvitations().collect { invites ->
                        val latest = invites.lastOrNull()
                        if (latest != null) {
                            binding.cardIncomingInviteBanner.visibility = View.VISIBLE
                            binding.tvInviteBannerText.text =
                                "🔔 ${latest.fromName} seni ${latest.topicName} odasına davet etti!"
                            binding.btnAcceptInvite.setOnClickListener {
                                viewLifecycleOwner.lifecycleScope.launch {
                                    socialManager.removeInvitation(latest.inviteId)
                                    binding.cardIncomingInviteBanner.visibility = View.GONE
                                    joinRoomById(latest.roomId)
                                }
                            }
                        } else {
                            binding.cardIncomingInviteBanner.visibility = View.GONE
                        }
                    }
                }
            }
        }
    }

    private fun joinRoomById(roomId: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            // MODÜL 1: Firebase Transaction ile Race Condition Korumalı Katılım
            socialManager.joinExistingRoomWithTransaction(roomId)
                .onSuccess { cleanId ->
                    openWaitingRoom(cleanId)
                }
                .onFailure { err ->
                    Toast.makeText(requireContext(), err.localizedMessage ?: "Katılınamadı", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun openWaitingRoom(roomId: String) {
        binding.layoutLobbyBrowser.visibility = View.GONE
        binding.layoutWaitingRoom.visibility = View.VISIBLE

        hasNavigatedToMatch = false
        roomObserverJob?.cancel()
        roomObserverJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                socialManager.observeRoomWithClosure(roomId).collect { result ->
                    when (result) {
                        is com.example.makva.data.remote.RoomObserveResult.Closed -> {
                            // Kurucu çıktığında misafir oyuncuyu anında uyar ve Lobiye postala!
                            if (!hasNavigatedToMatch) {
                                activeRoomState = null
                                binding.layoutWaitingRoom.visibility = View.GONE
                                binding.layoutLobbyBrowser.visibility = View.VISIBLE
                                Toast.makeText(requireContext(), "⚠️ ${result.reason}", Toast.LENGTH_LONG).show()
                                roomObserverJob?.cancel()
                            }
                        }
                        is com.example.makva.data.remote.RoomObserveResult.Active -> {
                            val state = result.room
                            activeRoomState = state

                            binding.tvActiveRoomCode.text = "#${state.roomId} 📋"
                            binding.tvWaitingTopicTitle.text = state.topicName
                            binding.tvWaitingQuestionBadge.text = "📚 ${state.questionCount} Soru"
                            binding.tvActiveRoomSpecs.text = "${state.currentPlayersCount}/${state.capacity} katıldı"
                            binding.tvOnlineCountBadge.text = "● ${state.currentPlayersCount} çevrimiçi"

                            val hostPlayer = state.players.firstOrNull { it.uid == state.hostUid }
                            val otherPlayers = state.players.filter { it.uid != state.hostUid }
                            binding.tvSlot1Name.text = hostPlayer?.name ?: state.hostName
                            binding.tvSlot1Role.text = if (hostPlayer?.uid == socialManager.currentUid) "Sen • Oda sahibi" else "Oda sahibi • Dokun"
                            binding.tvSlot1Name.setOnClickListener {
                                hostPlayer?.let { showPlayerActions(it) }
                            }

                            val p2 = otherPlayers.firstOrNull()
                            if (p2 != null) {
                                binding.tvSlot2Emoji.text = "🧑"
                                binding.tvSlot2Name.text = p2.name
                                binding.tvSlot2Status.text = "Hazır ✓"
                                binding.tvSlot2Status.setTextColor(Color.parseColor("#10B981"))
                                binding.tvSlot2Name.setOnClickListener { showPlayerActions(p2) }
                            } else {
                                binding.tvSlot2Emoji.text = "⏳"
                                binding.tvSlot2Name.text = "Bekleniyor"
                                binding.tvSlot2Status.text = "Boş slot"
                                binding.tvSlot2Status.setTextColor(Color.parseColor("#6B7280"))
                                binding.tvSlot2Name.setOnClickListener(null)
                            }

                            renderAdditionalPlayers(otherPlayers.drop(1))

                            val emptyCount = (state.capacity - state.currentPlayersCount).coerceAtLeast(0)
                            binding.tvConnectedPlayers.text = "$emptyCount boş yer"

                            val isHost = (state.hostUid == socialManager.currentUid)
                            if (state.currentPlayersCount < 2) {
                                binding.btnStartOnlineDuel.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#D1D5DB"))
                                binding.btnStartOnlineDuel.setTextColor(Color.parseColor("#4B5563"))
                                binding.btnStartOnlineDuel.text = "⏳ Rakip Bekleniyor (${state.currentPlayersCount}/2 Min)"
                            } else if (!isHost) {
                                binding.btnStartOnlineDuel.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#EDE9FE"))
                                binding.btnStartOnlineDuel.setTextColor(Color.parseColor("#6D28D9"))
                                binding.btnStartOnlineDuel.text = "✅ Hazırsın! Ev Sahibinin Başlatması Bekleniyor"
                            } else {
                                binding.btnStartOnlineDuel.isEnabled = true
                                binding.btnStartOnlineDuel.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
                                binding.btnStartOnlineDuel.setTextColor(Color.parseColor("#064E3B"))
                                binding.btnStartOnlineDuel.text = "⚔️  Savaşı Başlat (${state.currentPlayersCount} Oyuncu)"
                            }

                            renderChatBubbles(state.messages)

                            if (state.status.equals("started", ignoreCase = true) && !hasNavigatedToMatch) {
                                hasNavigatedToMatch = true
                                val bundle = bundleOf(
                                    "roomCode" to state.roomId,
                                    "questionCount" to state.questionCount,
                                    "isOnlineMatch" to true
                                )
                                findNavController().navigate(R.id.testArenaFragment, bundle)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun renderChatBubbles(messages: List<ChatMessage>) {
        val container = binding.chatBubblesContainer
        container.removeAllViews()

        val sysHint = TextView(requireContext()).apply {
            text = "⇥ Oyuncular odaya katıldı. Kadro tamamlanıyor!"
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 16)
        }
        container.addView(sysHint)

        val myUid = socialManager.currentUid
        messages.forEach { msg ->
            val isMe = (msg.senderUid == myUid)
            val wrapper = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = if (isMe) Gravity.END else Gravity.START
                setPadding(8, 6, 8, 6)
            }

            val senderLabel = TextView(requireContext()).apply {
                text = if (isMe) "Sen ✓" else msg.senderName
                textSize = 11f
                setTextColor(Color.parseColor(if (isMe) "#7C3AED" else "#6B7280"))
                setPadding(12, 0, 12, 4)
                if (!isMe) setOnClickListener {
                    showPlayerActions(RoomPlayer(uid = msg.senderUid, name = msg.senderName))
                }
            }

            val bubbleCard = MaterialCardView(requireContext()).apply {
                radius = 36f
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor(if (isMe) "#EDE9FE" else "#FFFFFF"))
                strokeWidth = if (isMe) 0 else 2
                strokeColor = Color.parseColor("#E5E7EB")
            }

            val msgText = TextView(requireContext()).apply {
                text = msg.message
                textSize = 13.5f
                setTextColor(Color.parseColor(if (isMe) "#4C1D95" else "#1F2937"))
                setPadding(36, 22, 36, 22)
            }

            bubbleCard.addView(msgText)
            wrapper.addView(senderLabel)
            wrapper.addView(bubbleCard)
            container.addView(wrapper)
        }

        binding.scrollChat.post {
            binding.scrollChat.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun renderAdditionalPlayers(players: List<RoomPlayer>) {
        val container = binding.containerAdditionalPlayers
        container.removeAllViews()
        if (players.isEmpty()) return

        val header = TextView(requireContext()).apply {
            text = "Diğer oyuncular • dokunarak istek gönder"
            textSize = 11f
            setTextColor(Color.parseColor("#C4B5FD"))
            setPadding(4, 4, 4, 6)
        }
        container.addView(header)
        players.forEach { player ->
            val chip = TextView(requireContext()).apply {
                text = "👤  ${player.name}   ·   ${player.score} RP"
                textSize = 12f
                setTextColor(Color.WHITE)
                setPadding(12, 9, 12, 9)
                setBackgroundColor(Color.parseColor("#29263D"))
                isClickable = true
                isFocusable = true
                setOnClickListener { showPlayerActions(player) }
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
            container.addView(chip, params)
        }
    }

    private fun showPlayerActions(player: RoomPlayer) {
        if (player.uid.isBlank() || player.uid == socialManager.currentUid) return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(player.name)
            .setMessage("Bu oyuncuya arkadaşlık isteği göndermek ister misin?")
            .setPositiveButton("Arkadaşlık isteği gönder") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    socialManager.sendFriendRequest(player.uid)
                        .onSuccess { name ->
                            Toast.makeText(requireContext(), "$name adlı kişiye istek gönderildi.", Toast.LENGTH_SHORT).show()
                        }
                        .onFailure { error ->
                            Toast.makeText(requireContext(), error.localizedMessage ?: "İstek gönderilemedi.", Toast.LENGTH_LONG).show()
                        }
                }
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun showInviteFriendPicker(room: ArenaRoomState) {
        viewLifecycleOwner.lifecycleScope.launch {
            val friends = socialManager.observeFriendsWithLivePresence().first()
            if (friends.isEmpty()) {
                Toast.makeText(
                    requireContext(),
                    "Arkadaş listen boş! Profil veya Oyun Merkezi'nden arkadaş ekleyebilirsin.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }

            val names = friends.map { "👤 ${it.displayName} (${it.inviteCode})" }.toTypedArray()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Odaya Arkadaş Davet Et 📨")
                .setItems(names) { _, which ->
                    val targetFriend = friends[which]
                    viewLifecycleOwner.lifecycleScope.launch {
                        socialManager.sendRoomInviteToFriend(
                            friendUid = targetFriend.uid,
                            roomId = room.roomId,
                            examType = room.examType,
                            topicName = room.topicName
                        ).onSuccess {
                            Toast.makeText(
                                requireContext(),
                                "${targetFriend.displayName} adlı arkadaşına davet gönderildi! 🔔",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                .setNegativeButton("İptal", null)
                .show()
        }
    }

    override fun onDestroyView() {
        roomObserverJob?.cancel()
        super.onDestroyView()
        _binding = null
    }
}
