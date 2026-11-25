package com.example.makva.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.makva.data.remote.ArenaRoomState
import com.example.makva.databinding.ItemArenaRoomBinding

class ArenaRoomAdapter(
    private val onJoinClicked: (ArenaRoomState) -> Unit
) : RecyclerView.Adapter<ArenaRoomAdapter.RoomViewHolder>() {

    private val rooms = mutableListOf<ArenaRoomState>()

    fun submitList(newRooms: List<ArenaRoomState>) {
        rooms.clear()
        rooms.addAll(newRooms)
        notifyDataSetChanged()
    }

    inner class RoomViewHolder(private val binding: ItemArenaRoomBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(room: ArenaRoomState) {
            // Konuya göre renkli rozet (Tarih: Kehribar, Coğrafya: Yeşil, Diğer: Mavi)
            when {
                room.topicName.contains("Tarih", ignoreCase = true) -> {
                    binding.tvItemExamTopicBadge.text = "🏛️ ${room.examType} Tarih"
                    binding.tvItemExamTopicBadge.setBackgroundColor(Color.parseColor("#FEF3C7"))
                    binding.tvItemExamTopicBadge.setTextColor(Color.parseColor("#B45309"))
                }
                room.topicName.contains("Coğrafya", ignoreCase = true) -> {
                    binding.tvItemExamTopicBadge.text = "🗺️ ${room.examType} Coğrafya"
                    binding.tvItemExamTopicBadge.setBackgroundColor(Color.parseColor("#D1FAE5"))
                    binding.tvItemExamTopicBadge.setTextColor(Color.parseColor("#047857"))
                }
                else -> {
                    binding.tvItemExamTopicBadge.text = "🌐 ${room.topicName}"
                    binding.tvItemExamTopicBadge.setBackgroundColor(Color.parseColor("#DBEAFE"))
                    binding.tvItemExamTopicBadge.setTextColor(Color.parseColor("#1D4ED8"))
                }
            }

            val shortCode = room.roomId.replace("ODA-", "")
            binding.tvItemRoomCode.text = "#$shortCode"
            binding.tvItemHostName.text = room.hostName
            binding.tvItemCapacity.text = "👥 ${room.currentPlayersCount}/${room.capacity}"

            val fillPercent = ((room.currentPlayersCount.toFloat() / room.capacity.coerceAtLeast(1)) * 100).toInt()
            binding.progressRoomFill.setProgressCompat(fillPercent, true)

            val emptySlots = (room.capacity - room.currentPlayersCount).coerceAtLeast(0)
            binding.tvEmptySlotsText.text = if (emptySlots > 0) "$emptySlots yer boş" else "Oda dolu"

            binding.tvRoomModeType.text = if (room.capacity <= 2) "DÜELLO" else "ÇOK OYUNCULU"
            binding.tvItemQuestionCount.text = "${room.questionCount} soru"

            if (room.hasSpace) {
                binding.btnJoinItemRoom.isEnabled = true
                binding.btnJoinItemRoom.text = "Katıl  →"
                binding.btnJoinItemRoom.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#6D28D9"))
            } else {
                binding.btnJoinItemRoom.isEnabled = false
                binding.btnJoinItemRoom.text = "Dolu"
                binding.btnJoinItemRoom.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#9CA3AF"))
            }

            binding.btnJoinItemRoom.setOnClickListener {
                if (room.hasSpace) {
                    onJoinClicked(room)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RoomViewHolder {
        val binding = ItemArenaRoomBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return RoomViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RoomViewHolder, position: Int) {
        holder.bind(rooms[position])
    }

    override fun getItemCount(): Int = rooms.size
}