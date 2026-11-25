package com.example.makva.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.remote.ChatMessage
import com.example.makva.data.remote.FriendRequest
import com.example.makva.data.remote.FriendUser
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.databinding.LayoutBottomSheetFriendsBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class FriendsBottomSheetFragment : BottomSheetDialogFragment() {

    private var _binding: LayoutBottomSheetFriendsBinding? = null
    private val binding get() = _binding!!

    private val socialManager = SocialArenaManager()
    private var directChatJob: Job? = null
    private var selectedFriend: FriendUser? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutBottomSheetFriendsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val myCode = socialManager.myInviteCode
        binding.tvMyInviteCode.text = myCode

        binding.cardCopyMyCode.setOnClickListener {
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Makva Davet Kodu", myCode))
            Toast.makeText(requireContext(), "Davet kodun kopyalandı: $myCode 📋", Toast.LENGTH_SHORT).show()
        }

        binding.btnAddFriendSubmit.setOnClickListener {
            val targetCode = binding.etFriendCode.text?.toString()?.trim().orEmpty()
            if (targetCode.isEmpty()) {
                binding.tilFriendCode.error = "Lütfen bir davet kodu girin"
                return@setOnClickListener
            }
            binding.tilFriendCode.error = null
            binding.btnAddFriendSubmit.isEnabled = false

            viewLifecycleOwner.lifecycleScope.launch {
                socialManager.addFriendByCode(targetCode)
                    .onSuccess { friendName ->
                        binding.etFriendCode.setText("")
                        Toast.makeText(requireContext(), "$friendName adlı kişiye arkadaşlık isteği gönderildi.", Toast.LENGTH_LONG).show()
                    }
                    .onFailure { err ->
                        binding.tilFriendCode.error = err.localizedMessage ?: "Oyuncu bulunamadı"
                    }
                binding.btnAddFriendSubmit.isEnabled = true
            }
        }

        // Arkadaş detayından listeye geri dönüş
        binding.btnBackToFriendsList.setOnClickListener {
            directChatJob?.cancel()
            selectedFriend = null
            binding.layoutFriendDetailAndChat.visibility = View.GONE
            binding.layoutFriendsMain.visibility = View.VISIBLE
        }

        // 1'e 1 Mesaj Gönder
        binding.btnSendDirectChat.setOnClickListener {
            val friend = selectedFriend ?: return@setOnClickListener
            val text = binding.etDirectChatInput.text?.toString().orEmpty()
            if (text.isNotBlank()) {
                binding.etDirectChatInput.setText("")
                viewLifecycleOwner.lifecycleScope.launch {
                    socialManager.sendDirectMessage(friend.uid, text)
                }
            }
        }

        // SOHBET İÇİNDEN HIZLI DÜELLOYA DAVET ET BUTONU
        binding.btnQuickDuelInvite.setOnClickListener {
            val friend = selectedFriend ?: return@setOnClickListener
            binding.btnQuickDuelInvite.isEnabled = false

            viewLifecycleOwner.lifecycleScope.launch {
                val roomRes = socialManager.createRoom(
                    hostId = socialManager.currentUid,
                    topic = friend.favoriteSubject.ifBlank { "Tarih" },
                    capacity = 2,
                    questionCount = 10,
                    examType = "KPSS"
                )
                roomRes.onSuccess { roomId ->
                    // Hem uygulama içi üst bildirim (invitations) hem de sohbet mesajı olarak gönder
                    socialManager.sendRoomInviteToFriend(friend.uid, roomId, "KPSS", friend.favoriteSubject)
                    socialManager.sendDirectMessage(
                        friendUid = friend.uid,
                        text = "⚔️ Seni #$roomId kodlu düello odasına davet ettim! Katılmak için dokun.",
                        inviteRoomId = roomId
                    )
                    dismiss()
                    findNavController().navigate(
                        R.id.multiplayerLobbyFragment,
                        bundleOf("createdRoomId" to roomId)
                    )
                }.onFailure {
                    binding.btnQuickDuelInvite.isEnabled = true
                    Toast.makeText(requireContext(), "Oda kurulamadı.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // Arkadaş listesini ve canlı Presence durumlarını dinle
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    socialManager.observeFriendsWithLivePresence().collect { friends ->
                        renderFriendsList(friends)
                    }
                }
                launch {
                    socialManager.observeIncomingFriendRequests().collect { requests ->
                        renderIncomingRequests(requests)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val sheet = dialog?.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return
        sheet.layoutParams = sheet.layoutParams.apply {
            height = (resources.displayMetrics.heightPixels * 0.88f).toInt()
        }
        BottomSheetBehavior.from(sheet).apply {
            state = BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
        }
    }

    private fun renderIncomingRequests(requests: List<FriendRequest>) {
        val container = binding.containerIncomingRequests
        container.removeAllViews()
        binding.tvFriendRequestsHeader.visibility = if (requests.isEmpty()) View.GONE else View.VISIBLE
        requests.forEach { request ->
            val card = MaterialCardView(requireContext()).apply {
                radius = 22f
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor("#F5F3FF"))
                strokeWidth = 1
                strokeColor = Color.parseColor("#DDD6FE")
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 8 }
            }
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 14, 16, 14)
            }
            val title = TextView(requireContext()).apply {
                text = "${request.fromName} sana arkadaşlık isteği gönderdi"
                textSize = 14f
                setTextColor(Color.parseColor("#211B3B"))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val actions = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                setPadding(0, 8, 0, 0)
            }
            val reject = TextView(requireContext()).apply {
                text = "Reddet"
                textSize = 13f
                setTextColor(Color.parseColor("#6B647A"))
                setPadding(14, 10, 14, 10)
                setOnClickListener { respondToRequest(request, accept = false) }
            }
            val accept = TextView(requireContext()).apply {
                text = "Kabul et"
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(16, 10, 16, 10)
                setBackgroundColor(Color.parseColor("#6D28D9"))
                setOnClickListener { respondToRequest(request, accept = true) }
            }
            actions.addView(reject)
            actions.addView(accept)
            row.addView(title)
            row.addView(actions)
            card.addView(row)
            container.addView(card)
        }
    }

    private fun respondToRequest(request: FriendRequest, accept: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            socialManager.respondToFriendRequest(request, accept)
                .onSuccess {
                    val message = if (accept) "${request.fromName} arkadaş listene eklendi." else "İstek reddedildi."
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                }
                .onFailure { error ->
                    Toast.makeText(requireContext(), error.localizedMessage ?: "İşlem tamamlanamadı.", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun renderFriendsList(friends: List<FriendUser>) {
        val container = binding.containerFriendsItems
        container.removeAllViews()

        if (friends.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Henüz arkadaş eklemedin. Yukarıdan kod girerek ilk arkadaşını ekle!"
                setTextColor(Color.parseColor("#6B7280"))
                textSize = 13f
                setPadding(16, 24, 16, 24)
            }
            container.addView(emptyTv)
            return
        }

        friends.forEach { friend ->
            val card = MaterialCardView(requireContext()).apply {
                radius = 36f
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor("#F8F9FE"))
                strokeWidth = 2
                strokeColor = Color.parseColor("#E5E7EB")
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
                layoutParams = params
                setOnClickListener {
                    openFriendProfileAndChat(friend)
                }
            }

            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(32, 24, 32, 24)
            }

            // Renkli Presence İkonu (Çevrimiçi: Yeşil, Maçta: Turuncu, Çevrimdışı: Gri)
            val (presenceDot, presenceLabel, presenceColor) = when (friend.presenceState) {
                "ONLINE" -> Triple("🟢", "Çevrimiçi", "#10B981")
                "IN_MATCH" -> Triple("🟠", "Maçta ⚔️", "#EA580C")
                else -> Triple("⚪", "Çevrimdışı", "#9CA3AF")
            }

            val infoCol = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val nameTv = TextView(requireContext()).apply {
                text = "$presenceDot  ${friend.displayName} (${friend.inviteCode})"
                textSize = 14.5f
                setTextColor(Color.parseColor("#111827"))
            }

            val subTv = TextView(requireContext()).apply {
                text = "$presenceLabel  •  ${friend.leagueName} (${friend.leaguePoints} RP)"
                textSize = 12f
                setTextColor(Color.parseColor(presenceColor))
            }

            infoCol.addView(nameTv)
            infoCol.addView(subTv)

            val actionTv = TextView(requireContext()).apply {
                text = "💬 Sohbet ›"
                textSize = 12.5f
                setTextColor(Color.parseColor("#6D28D9"))
            }

            row.addView(infoCol)
            row.addView(actionTv)
            card.addView(row)
            container.addView(card)
        }
    }

    private fun openFriendProfileAndChat(friend: FriendUser) {
        selectedFriend = friend
        binding.layoutFriendsMain.visibility = View.GONE
        binding.layoutFriendDetailAndChat.visibility = View.VISIBLE

        binding.tvDetailFriendName.text = friend.displayName
        val (dot, label, colorHex) = when (friend.presenceState) {
            "ONLINE" -> Triple("🟢", "Çevrimiçi", "#10B981")
            "IN_MATCH" -> Triple("🟠", "Şu an Maçta", "#EA580C")
            else -> Triple("⚪", "Çevrimdışı", "#6B7280")
        }
        binding.tvDetailFriendPresence.text = "$dot $label"
        binding.tvDetailFriendPresence.setTextColor(Color.parseColor(colorHex))

        // Firebase'den en güncel Lig, Win Rate ve Favori Branşı çek
        viewLifecycleOwner.lifecycleScope.launch {
            val freshProfile = socialManager.fetchUserProfile(friend.uid)
            binding.tvDetailFriendLeague.text = "${freshProfile.leagueName}\n(${freshProfile.leaguePoints} RP)"
            binding.tvDetailFriendWinRate.text = "%${freshProfile.winRate} Zafer\n(${freshProfile.winsCount}/${freshProfile.totalMatches})"
            binding.tvDetailFriendSubject.text = "🏛️ ${freshProfile.favoriteSubject}"
        }

        // chats/{chatId} üzerinden canlı mesajları dinle
        directChatJob?.cancel()
        directChatJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                socialManager.observeDirectChat(friend.uid).collect { messages ->
                    renderDirectChatBubbles(messages)
                }
            }
        }
    }

    private fun renderDirectChatBubbles(messages: List<ChatMessage>) {
        val container = binding.containerDirectChatMessages
        container.removeAllViews()

        if (messages.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Henüz mesaj yok. Merhaba de veya sağ üstten düelloya davet et!"
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(16, 32, 16, 32)
            }
            container.addView(emptyTv)
            return
        }

        val myUid = socialManager.currentUid
        messages.forEach { msg ->
            val isMe = (msg.senderUid == myUid)
            val wrapper = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = if (isMe) Gravity.END else Gravity.START
                setPadding(6, 6, 6, 6)
            }

            val card = MaterialCardView(requireContext()).apply {
                radius = 32f
                cardElevation = 0f
                val bgHex = when {
                    msg.inviteRoomId.isNotBlank() -> "#FEF3C7"
                    isMe -> "#EDE9FE"
                    else -> "#FFFFFF"
                }
                setCardBackgroundColor(Color.parseColor(bgHex))
                strokeWidth = 2
                strokeColor = Color.parseColor(if (msg.inviteRoomId.isNotBlank()) "#F59E0B" else "#E5E7EB")

                if (msg.inviteRoomId.isNotBlank()) {
                    setOnClickListener {
                        dismiss()
                        findNavController().navigate(
                            R.id.multiplayerLobbyFragment,
                            bundleOf("joinRoomId" to msg.inviteRoomId)
                        )
                    }
                }
            }

            val tv = TextView(requireContext()).apply {
                text = msg.message
                textSize = 13f
                setTextColor(Color.parseColor("#1F2937"))
                setPadding(32, 20, 32, 20)
            }

            card.addView(tv)
            wrapper.addView(card)
            container.addView(wrapper)
        }

        binding.scrollDirectChat.post {
            binding.scrollDirectChat.fullScroll(View.FOCUS_DOWN)
        }
    }

    override fun onDestroyView() {
        directChatJob?.cancel()
        super.onDestroyView()
        _binding = null
    }
}
