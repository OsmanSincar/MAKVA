package com.example.makva.ui

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.makva.R
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.local.TopicEntity
import com.example.makva.data.local.displaySubjectName
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.databinding.ItemSubtopicSelectableBinding
import com.example.makva.databinding.ItemTopicHeaderBinding
import com.example.makva.databinding.LayoutBottomSheetTopicFilterBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

sealed class CurriculumListItem {
    data class TopicGroupHeader(
        val subjectName: String,
        val topicName: String,
        val subTopics: List<TopicEntity>
    ) : CurriculumListItem()

    data class SubTopicRow(
        val entity: TopicEntity
    ) : CurriculumListItem()
}

class TopicFilterBottomSheetFragment(
    private val isMultiplayerHost: Boolean = false,
    private val onOnlineRoomCreated: ((String) -> Unit)? = null
) : BottomSheetDialogFragment() {

    private var _binding: LayoutBottomSheetTopicFilterBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: MakvaRepository
    private val socialManager = SocialArenaManager()

    private var allTopics: List<TopicEntity> = emptyList()
    private val selectedTopicIds = linkedSetOf<Int>()

    private var currentExamFilter: String = "KPSS"
    private var currentSubjectFilter: String = "Tümü"
    private var selectedQuestionCount: Int = 25
    private var selectedCapacity: Int = 2

    private lateinit var curriculumAdapter: CurriculumGroupedAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutBottomSheetTopicFilterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        repository = MakvaRepository(dao)

        if (isMultiplayerHost) {
            binding.tvFilterSheetTitle.text = "Oda Konusu & Ayarları"
            binding.layoutOnlineCapacityRow.visibility = View.VISIBLE
            binding.btnConfirmStartOrCreate.text = "Odayı Kur ve Bekleme Odasına Geç →"
        }

        curriculumAdapter = CurriculumGroupedAdapter(
            onToggleSubTopic = { subTopic ->
                if (subTopic.questionCount <= 0) {
                    Snackbar.make(
                        binding.root,
                        "⏳ '${subTopic.subTopicName}' alt başlığına ait sorular yakında eklenecek!",
                        Snackbar.LENGTH_SHORT
                    ).show()
                    return@CurriculumGroupedAdapter
                }
                if (selectedTopicIds.contains(subTopic.id)) {
                    selectedTopicIds.remove(subTopic.id)
                } else {
                    selectedTopicIds.add(subTopic.id)
                }
                refreshGroupedList()
            },
            onToggleWholeMainTopic = { groupHeader ->
                val activeSubs = groupHeader.subTopics.filter { it.questionCount > 0 }
                if (activeSubs.isEmpty()) {
                    Snackbar.make(
                        binding.root,
                        "⏳ '${groupHeader.topicName}' ünitesinde henüz aktif soru bulunmuyor.",
                        Snackbar.LENGTH_SHORT
                    ).show()
                    return@CurriculumGroupedAdapter
                }
                val allSelected = activeSubs.all { selectedTopicIds.contains(it.id) }
                if (allSelected) {
                    activeSubs.forEach { selectedTopicIds.remove(it.id) }
                } else {
                    activeSubs.forEach { selectedTopicIds.add(it.id) }
                }
                refreshGroupedList()
            }
        )

        binding.rvSubtopics.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSubtopics.adapter = curriculumAdapter

        // 1. SINAV TÜRÜ SEKMELERİ
        binding.tabExamKpss.setOnClickListener { selectExamTab("KPSS") }
        binding.tabExamAgs.setOnClickListener { selectExamTab("AGS") }
        binding.tabExamAll.setOnClickListener { selectExamTab("ALL") }

        // 2. SINAV BAŞINDA "TÜM SINAVI SEÇ / KALDIR" TUŞU
        binding.btnSelectAllExam.setOnClickListener {
            val activeInExam = getExamFilteredTopics().filter { it.questionCount > 0 }
            if (activeInExam.isEmpty()) {
                Toast.makeText(requireContext(), "Bu sınav türünde henüz aktif soru yok.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val allSelected = activeInExam.all { selectedTopicIds.contains(it.id) }
            if (allSelected) {
                activeInExam.forEach { selectedTopicIds.remove(it.id) }
            } else {
                activeInExam.forEach { selectedTopicIds.add(it.id) }
            }
            refreshGroupedList()
        }

        // 3. DERS BAŞINDA "TÜM DERSİ SEÇ / KALDIR" TUŞU
        binding.btnSelectAllSubject.setOnClickListener {
            val activeInSubject = getSubjectFilteredTopics().filter { it.questionCount > 0 }
            if (activeInSubject.isEmpty()) {
                Toast.makeText(requireContext(), "Bu derste henüz aktif soru yok.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val allSelected = activeInSubject.all { selectedTopicIds.contains(it.id) }
            if (allSelected) {
                activeInSubject.forEach { selectedTopicIds.remove(it.id) }
            } else {
                activeInSubject.forEach { selectedTopicIds.add(it.id) }
            }
            refreshGroupedList()
        }

        binding.sliderQuestionCount.addOnChangeListener { _, value, _ ->
            selectedQuestionCount = value.toInt()
            binding.tvSliderQuestionLabel.text = "Soru Sayısı: $selectedQuestionCount Soru (Maks: 100)"
        }

        binding.pillCap2.setOnClickListener { selectCapacity(2) }
        binding.pillCap4.setOnClickListener { selectCapacity(4) }
        binding.pillCap8.setOnClickListener { selectCapacity(8) }

        binding.btnConfirmStartOrCreate.setOnClickListener {
            val validSelected = allTopics.filter { selectedTopicIds.contains(it.id) && it.questionCount > 0 }
            if (validSelected.isEmpty()) {
                Snackbar.make(binding.root, "Lütfen en az 1 alt başlık veya konu seçin!", Snackbar.LENGTH_LONG).show()
                return@setOnClickListener
            }

            if (!isMultiplayerHost) {
                val bundle = bundleOf(
                    "examType" to currentExamFilter,
                    "questionCount" to selectedQuestionCount,
                    "selectedTopicIds" to validSelected.map { it.id }.toIntArray(),
                    "isOnlineMatch" to false
                )
                dismiss()
                findNavController().navigate(R.id.testArenaFragment, bundle)
            } else {
                createOnlineRoomWithSelectedTopics(validSelected)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            repository.syncJsonQuestionsIfNeeded(requireContext())
            allTopics = repository.getAllTopicsOnce()

            // Varsayılan olarak ilk ana ünitenin aktif alt başlıklarını seçili başlat
            val firstMainTopic = allTopics.firstOrNull { it.questionCount > 0 }?.topicName
            if (firstMainTopic != null) {
                allTopics.filter { it.topicName == firstMainTopic && it.questionCount > 0 }
                    .forEach { selectedTopicIds.add(it.id) }
            }

            selectExamTab("KPSS")
        }
    }

    private fun selectExamTab(exam: String) {
        currentExamFilter = exam
        val tabs = listOf(
            "KPSS" to binding.tabExamKpss,
            "AGS" to binding.tabExamAgs,
            "ALL" to binding.tabExamAll
        )
        tabs.forEach { (key, tv) ->
            val selected = (key == exam)
            tv.setBackgroundColor(Color.parseColor(if (selected) "#6D28D9" else "#00000000"))
            tv.setTextColor(Color.parseColor(if (selected) "#FFFFFF" else "#4B5563"))
            val label = if (key == "ALL") "Tümü" else key
            tv.text = if (selected) "✓ $label" else label
        }

        val examTopics = getExamFilteredTopics()
        val subjects = examTopics.map { it.displaySubjectName() }.distinct()
        binding.tvSubjectCountLabel.text = "(${subjects.size} ders)"

        currentSubjectFilter = subjects.firstOrNull() ?: "Tümü"
        renderSubjectChips(subjects)
        refreshGroupedList()
    }

    private fun renderSubjectChips(subjects: List<String>) {
        val container = binding.containerSubjectChips
        container.removeAllViews()

        val allSubjectsWithAllOption = listOf("Tümü") + subjects
        allSubjectsWithAllOption.forEach { subject ->
            val isSelected = (subject == currentSubjectFilter)
            val emoji = when {
                subject.contains("Tarih", true) -> "🏛️"
                subject.contains("Coğrafya", true) -> "🌍"
                subject.contains("Vatandaşlık", true) || subject.contains("Mevzuat", true) -> "⚖️"
                subject.contains("Matematik", true) || subject.contains("Mantık", true) -> "📐"
                subject.contains("Güncel", true) -> "🌐"
                subject.contains("Eğitim", true) -> "🎓"
                else -> "✨"
            }

            val card = MaterialCardView(requireContext()).apply {
                radius = 40f
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor(if (isSelected) "#FAF5FF" else "#F8F9FE"))
                strokeWidth = 3
                strokeColor = Color.parseColor(if (isSelected) "#7C3AED" else "#E5E7EB")
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = 16 }
                layoutParams = params
                setOnClickListener {
                    currentSubjectFilter = subject
                    renderSubjectChips(subjects)
                    refreshGroupedList()
                }
            }

            val tv = TextView(requireContext()).apply {
                text = if (isSelected && subject != "Tümü") "$emoji $subject ✓" else "$emoji $subject"
                setTextColor(Color.parseColor(if (isSelected) "#6D28D9" else "#374151"))
                textSize = 12.5f
                setPadding(32, 18, 32, 18)
            }
            card.addView(tv)
            container.addView(card)
        }
    }

    private fun getExamFilteredTopics(): List<TopicEntity> {
        return if (currentExamFilter == "ALL") {
            allTopics
        } else {
            allTopics.filter { it.examType.equals(currentExamFilter, ignoreCase = true) }
        }
    }

    private fun getSubjectFilteredTopics(): List<TopicEntity> {
        val byExam = getExamFilteredTopics()
        return if (currentSubjectFilter == "Tümü") {
            byExam
        } else {
            byExam.filter { it.displaySubjectName().equals(currentSubjectFilter, ignoreCase = true) }
        }
    }

    private fun refreshGroupedList() {
        val filtered = getSubjectFilteredTopics()

        // Ana Üniteye (topicName) göre grupla ve her grubun altına kendi alt başlıklarını (subTopicName) diz!
        val groupedItems = mutableListOf<CurriculumListItem>()
        val groupedByMainTopic = filtered.groupBy { "${it.displaySubjectName()}|${it.topicName}" }

        groupedByMainTopic.forEach { (_, subTopicsList) ->
            val first = subTopicsList.first()
            groupedItems.add(
                CurriculumListItem.TopicGroupHeader(
                    subjectName = first.displaySubjectName(),
                    topicName = first.topicName,
                    subTopics = subTopicsList
                )
            )
            subTopicsList.forEach { sub ->
                groupedItems.add(CurriculumListItem.SubTopicRow(sub))
            }
        }

        curriculumAdapter.submitList(groupedItems)
        updateTopButtonsAndSummary()
    }

    private fun updateTopButtonsAndSummary() {
        val activeExamTopics = getExamFilteredTopics().filter { it.questionCount > 0 }
        val isAllExamSelected = activeExamTopics.isNotEmpty() && activeExamTopics.all { selectedTopicIds.contains(it.id) }
        binding.btnSelectAllExam.text = if (isAllExamSelected) "✓ Tümü Seçili" else "☐ Tümü"
        binding.btnSelectAllExam.setBackgroundColor(Color.parseColor(if (isAllExamSelected) "#EDE9FE" else "#F3F4F6"))
        binding.btnSelectAllExam.setTextColor(Color.parseColor(if (isAllExamSelected) "#6D28D9" else "#374151"))

        val activeSubjTopics = getSubjectFilteredTopics().filter { it.questionCount > 0 }
        val isAllSubjSelected = activeSubjTopics.isNotEmpty() && activeSubjTopics.all { selectedTopicIds.contains(it.id) }
        binding.btnSelectAllSubject.text = if (isAllSubjSelected) "✓ Ders Seçili" else "☐ Dersin Tümü"
        binding.btnSelectAllSubject.setBackgroundColor(Color.parseColor(if (isAllSubjSelected) "#DCFCE7" else "#EDE9FE"))
        binding.btnSelectAllSubject.setTextColor(Color.parseColor(if (isAllSubjSelected) "#047857" else "#6D28D9"))

        val selectedEntities = allTopics.filter { selectedTopicIds.contains(it.id) && it.questionCount > 0 }
        val poolCount = selectedEntities.sumOf { it.questionCount }
        binding.tvSelectedPoolBadge.text = "${selectedEntities.size} Alt Başlık Seçildi • $poolCount Soru"
    }

    private fun selectCapacity(cap: Int) {
        selectedCapacity = cap
        val map = listOf(2 to binding.pillCap2, 4 to binding.pillCap4, 8 to binding.pillCap8)
        map.forEach { (c, tv) ->
            val sel = (c == cap)
            tv.setBackgroundColor(Color.parseColor(if (sel) "#EDE9FE" else "#F3F4F6"))
            tv.setTextColor(Color.parseColor(if (sel) "#6D28D9" else "#4B5563"))
            tv.text = if (sel) "✓ $c Kişi" else "$c Kişi"
        }
    }

    private fun createOnlineRoomWithSelectedTopics(validSelected: List<TopicEntity>) {
        val distinctMainTopics = validSelected.map { it.topicName }.distinct()
        val distinctSubjects = validSelected.map { it.displaySubjectName() }.distinct()

        val summaryTitle = when {
            validSelected.size == 1 -> "${validSelected.first().topicName} • ${validSelected.first().subTopicName}"
            distinctMainTopics.size == 1 -> "${distinctMainTopics.first()} (${validSelected.size} Alt Başlık)"
            distinctSubjects.size == 1 -> "${distinctSubjects.first()} (${distinctMainTopics.size} Konu)"
            else -> "Karışık (${distinctMainTopics.size} Konu)"
        }

        binding.btnConfirmStartOrCreate.isEnabled = false
        binding.btnConfirmStartOrCreate.text = "⏳ Oda Kuruluyor..."

        viewLifecycleOwner.lifecycleScope.launch {
            val result = socialManager.createRoom(
                hostId = socialManager.currentUid,
                topic = summaryTitle,
                capacity = selectedCapacity,
                questionCount = selectedQuestionCount,
                examType = currentExamFilter,
                selectedTopicIds = validSelected.map { it.id }
            )

            result.onSuccess { roomId ->
                onOnlineRoomCreated?.invoke(roomId)
                val navController = findNavController()
                if (navController.currentDestination?.id != R.id.multiplayerLobbyFragment) {
                    val bundle = bundleOf(
                        "createdRoomId" to roomId,
                        "selectedTopicIds" to validSelected.map { it.id }.toIntArray()
                    )
                    navController.navigate(R.id.multiplayerLobbyFragment, bundle)
                }
                dismiss()
            }.onFailure { err ->
                binding.btnConfirmStartOrCreate.isEnabled = true
                binding.btnConfirmStartOrCreate.text = "Odayı Kur ve Bekleme Odasına Geç →"
                Snackbar.make(binding.root, "Hata: ${err.localizedMessage}", Snackbar.LENGTH_LONG).show()
            }
        }
    }

    inner class CurriculumGroupedAdapter(
        private val onToggleSubTopic: (TopicEntity) -> Unit,
        private val onToggleWholeMainTopic: (CurriculumListItem.TopicGroupHeader) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private val items = mutableListOf<CurriculumListItem>()

        fun submitList(newList: List<CurriculumListItem>) {
            items.clear()
            items.addAll(newList)
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is CurriculumListItem.TopicGroupHeader -> 0
                is CurriculumListItem.SubTopicRow -> 1
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == 0) {
                HeaderVH(ItemTopicHeaderBinding.inflate(inflater, parent, false))
            } else {
                SubTopicVH(ItemSubtopicSelectableBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val item = items[position]) {
                is CurriculumListItem.TopicGroupHeader -> (holder as HeaderVH).bind(item)
                is CurriculumListItem.SubTopicRow -> (holder as SubTopicVH).bind(item.entity)
            }
        }

        override fun getItemCount(): Int = items.size

        // ANA KONU BAŞLIĞI VE "TÜM KONUYU SEÇ" BUTONU
        inner class HeaderVH(private val b: ItemTopicHeaderBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(header: CurriculumListItem.TopicGroupHeader) {
                val totalQ = header.subTopics.sumOf { it.questionCount }
                val activeSubs = header.subTopics.filter { it.questionCount > 0 }
                val allSubsSelected = activeSubs.isNotEmpty() && activeSubs.all { selectedTopicIds.contains(it.id) }

                b.tvHeaderTopicTitle.text = header.topicName
                b.tvHeaderTopicStats.text = if (totalQ > 0) "$totalQ soru" else "Yakında"

                when {
                    activeSubs.isEmpty() -> {
                        b.cardHeaderCheck.setCardBackgroundColor(Color.parseColor("#E5E7EB"))
                        b.cardHeaderCheck.strokeColor = Color.parseColor("#D1D5DB")
                        b.tvHeaderCheckmark.text = "🔒"
                        b.tvHeaderCheckmark.visibility = View.VISIBLE
                    }
                    allSubsSelected -> {
                        b.cardHeaderCheck.setCardBackgroundColor(Color.parseColor("#6D28D9"))
                        b.cardHeaderCheck.strokeColor = Color.parseColor("#6D28D9")
                        b.tvHeaderCheckmark.text = "✓"
                        b.tvHeaderCheckmark.visibility = View.VISIBLE
                    }
                    else -> {
                        b.cardHeaderCheck.setCardBackgroundColor(Color.WHITE)
                        b.cardHeaderCheck.strokeColor = Color.parseColor("#9CA3AF")
                        b.tvHeaderCheckmark.visibility = View.GONE
                    }
                }

                b.rootTopicHeader.setOnClickListener {
                    onToggleWholeMainTopic(header)
                }
            }
        }

        // ALT BAŞLIK SATIRI (Sub-Topic Checkbox Kartı)
        inner class SubTopicVH(private val itemBinding: ItemSubtopicSelectableBinding) :
            RecyclerView.ViewHolder(itemBinding.root) {

            fun bind(subTopic: TopicEntity) {
                val isEmpty = (subTopic.questionCount <= 0)
                val isChecked = !isEmpty && selectedTopicIds.contains(subTopic.id)

                itemBinding.tvSubtopicTitle.text = subTopic.subTopicName.ifBlank { subTopic.topicName }

                when {
                    isEmpty -> {
                        itemBinding.tvSubtopicCount.text = "0"
                        itemBinding.tvSubtopicCount.setTextColor(Color.parseColor("#9CA3AF"))
                        itemBinding.tvSubtopicTitle.setTextColor(Color.parseColor("#9CA3AF"))
                        itemBinding.cardSubtopicRoot.setCardBackgroundColor(Color.parseColor("#F9FAFB"))
                        itemBinding.cardSubtopicRoot.strokeColor = Color.parseColor("#F3F4F6")
                        itemBinding.cardCheckboxBox.setCardBackgroundColor(Color.parseColor("#F3F4F6"))
                        itemBinding.cardCheckboxBox.strokeColor = Color.parseColor("#E5E7EB")
                        itemBinding.tvCheckmark.text = "🔒"
                        itemBinding.tvCheckmark.visibility = View.VISIBLE
                    }
                    isChecked -> {
                        itemBinding.tvSubtopicCount.text = "${subTopic.questionCount}"
                        itemBinding.tvSubtopicCount.setTextColor(Color.parseColor("#6D28D9"))
                        itemBinding.tvSubtopicTitle.setTextColor(Color.parseColor("#111827"))
                        itemBinding.cardSubtopicRoot.setCardBackgroundColor(Color.parseColor("#FAF5FF"))
                        itemBinding.cardSubtopicRoot.strokeColor = Color.parseColor("#C4B5FD")
                        itemBinding.cardCheckboxBox.setCardBackgroundColor(Color.parseColor("#6D28D9"))
                        itemBinding.cardCheckboxBox.strokeColor = Color.parseColor("#6D28D9")
                        itemBinding.tvCheckmark.text = "✓"
                        itemBinding.tvCheckmark.visibility = View.VISIBLE
                    }
                    else -> {
                        itemBinding.tvSubtopicCount.text = "${subTopic.questionCount}"
                        itemBinding.tvSubtopicCount.setTextColor(Color.parseColor("#6B7280"))
                        itemBinding.tvSubtopicTitle.setTextColor(Color.parseColor("#374151"))
                        itemBinding.cardSubtopicRoot.setCardBackgroundColor(Color.WHITE)
                        itemBinding.cardSubtopicRoot.strokeColor = Color.parseColor("#E5E7EB")
                        itemBinding.cardCheckboxBox.setCardBackgroundColor(Color.WHITE)
                        itemBinding.cardCheckboxBox.strokeColor = Color.parseColor("#D1D5DB")
                        itemBinding.tvCheckmark.visibility = View.GONE
                    }
                }

                itemBinding.cardSubtopicRoot.setOnClickListener {
                    onToggleSubTopic(subTopic)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
