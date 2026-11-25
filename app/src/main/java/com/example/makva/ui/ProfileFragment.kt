package com.example.makva.ui

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.local.BadgeEntity
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.remote.FirebaseSyncManager
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.databinding.FragmentProfileBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: ProfileViewModel
    private lateinit var syncManager: FirebaseSyncManager
    private lateinit var socialManager: SocialArenaManager
    private var currentRpValue: Int = 1000

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        syncManager = FirebaseSyncManager(dao)
        socialManager = SocialArenaManager()
        val repository = MakvaRepository(dao, syncManager)
        val factory = ProfileViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[ProfileViewModel::class.java]

        viewLifecycleOwner.lifecycleScope.launch {
            if (syncManager.isLoggedIn) socialManager.setupRealtimePresence(1000)
        }

        // FAZ 1: Arkadaşlar & Sosyal satırı (rowFriends) -> FriendsBottomSheetFragment açar
        binding.rowFriends.setOnClickListener {
            if (syncManager.isLoggedIn) {
                FriendsBottomSheetFragment().show(parentFragmentManager, "FriendsBottomSheet")
            } else {
                findNavController().navigate(R.id.authFragment)
            }
        }

        // Sınav Hedefi satırı
        binding.rowExamGoal.setOnClickListener {
            showExamTargetDialog()
        }

        // Hesap Ayarları satırı
        binding.rowAccountSettings.setOnClickListener {
            handleAccountSettingsClick()
        }

        // Bildirimler satırı
        binding.rowNotifications.setOnClickListener {
            Toast.makeText(requireContext(), "Günlük tekrar bildirimleri aktif 🔔", Toast.LENGTH_SHORT).show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    syncManager.authStateFlow,
                    repository.userProgressFlow,
                    viewModel.uiState
                ) { user, progress, state -> Triple(user, progress, state) }
                    .collect { (user, progress, state) ->
                        val isGuest = (user == null)
                        currentRpValue = progress?.leaguePoints ?: 1000
                        binding.tvFriendsRowSubtitle.text = "Davet Kodun: ${socialManager.myInviteCode}"

                        if (isGuest) {
                            binding.tvUsername.text = "Misafir"
                            binding.tvLevelBadge.text = "🔒 Misafir Modu"

                            binding.tvAchievementsHeader.visibility = View.GONE
                            binding.tvBadgeCounterChip.visibility = View.GONE
                            binding.cardBadge1.visibility = View.GONE
                            binding.cardBadge2.visibility = View.GONE
                            binding.cardBadge3.visibility = View.GONE
                            binding.cardBadge4.visibility = View.GONE

                            binding.tvLeagueLabel.text = "PROFİL & ROZETLER KİLİTLİ"
                            binding.tvLeagueTitle.text = "Giriş Yap / Kayıt Ol  →"
                            binding.tvLeagueSubtitle.text = "Lig puanını ve başarımlarını açmak için dokun."
                            binding.cardLeague.setOnClickListener {
                                findNavController().navigate(R.id.authFragment)
                            }
                        } else {
                            binding.tvUsername.text = user?.displayName?.takeIf { it.isNotBlank() } ?: "Öğrenci"
                            binding.tvLevelBadge.text = state.levelBadgeText

                            binding.tvAchievementsHeader.visibility = View.VISIBLE
                            binding.tvBadgeCounterChip.visibility = View.VISIBLE
                            binding.cardBadge1.visibility = View.VISIBLE
                            binding.cardBadge2.visibility = View.VISIBLE
                            binding.cardBadge3.visibility = View.VISIBLE
                            binding.cardBadge4.visibility = View.VISIBLE

                            binding.tvLeagueLabel.text = "MEVCUT LİGİN"
                            binding.tvLeagueTitle.text = state.leagueTitleText
                            binding.tvLeagueSubtitle.text = "Lig kademelerini ve puan durumunu görmek için dokun."

                            // FAZ 1: Lig kartına tıklanınca SADECE LeagueDetailsBottomSheet açılır!
                            binding.cardLeague.setOnClickListener {
                                LeagueDetailsBottomSheetFragment
                                    .newInstance(currentRpValue)
                                    .show(parentFragmentManager, "LeagueDetailsBottomSheet")
                            }

                            binding.tvExamTargetValue.text = "Sınav Hedefi: ${state.examTarget}"
                            binding.tvBadgeCounterChip.text = "${state.unlockedCount} / ${state.totalBadges}"
                            bindBadges(state.badges)
                        }
                    }
            }
        }
    }

    private fun handleAccountSettingsClick() {
        val currentUser = syncManager.currentUser
        if (currentUser == null) {
            findNavController().navigate(R.id.authFragment)
        } else {
            val options = arrayOf(
                "🔒 Hesap ve Gizlilik Yönetimi",
                "☁️ Şimdi Buluta Yedekle",
                "🔄 Buluttan Geri Yükle",
                "🚪 Hesaptan Çıkış Yap"
            )
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Bulut Hesabı: ${currentUser.email}")
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> AccountPrivacyDialog().show(parentFragmentManager, "AccountPrivacyDialog")
                        1 -> viewLifecycleOwner.lifecycleScope.launch {
                            syncManager.backupToCloud()
                                .onSuccess {
                                    Toast.makeText(requireContext(), "Verilerin Firestore'a yedeklendi! ☁️", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(requireContext(), "Yedekleme hatası: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                        }
                        2 -> viewLifecycleOwner.lifecycleScope.launch {
                            syncManager.restoreFromCloud()
                                .onSuccess {
                                    Toast.makeText(requireContext(), "Bulut verileri cihaza indirildi! 🔄", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(requireContext(), "Geri yükleme hatası: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                        }
                        3 -> {
                            viewLifecycleOwner.lifecycleScope.launch {
                                try {
                                    val localRepository = MakvaRepository(
                                        MakvaDatabase.getDatabase(requireContext()).makvaDao(), syncManager
                                    )
                                    localRepository.clearAllLocalDataOnSignOut()
                                    syncManager.signOut()
                                    Toast.makeText(requireContext(), "Hesaptan çıkış yapıldı.", Toast.LENGTH_SHORT).show()
                                } catch (error: Exception) {
                                    Toast.makeText(requireContext(), "Yerel veriler sıfırlanamadı: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }
                .setNegativeButton("Kapat", null)
                .show()
        }
    }

    private fun bindBadges(badges: List<BadgeEntity>) {
        if (badges.size < 4) return

        val b1 = badges[0]
        binding.tvBadge1Title.text = b1.title
        binding.tvBadge1Status.text = if (b1.isUnlocked) "Kazanıldı" else "${b1.currentValue} / ${b1.targetValue}"

        val b2 = badges[1]
        binding.tvBadge2Title.text = b2.title
        binding.tvBadge2Status.text = if (b2.isUnlocked) "Kazanıldı" else "${b2.currentValue} / ${b2.targetValue}"

        val b3 = badges[2]
        binding.tvBadge3Title.text = b3.title
        if (b3.isUnlocked) {
            binding.tvBadge3Icon.text = "📚"
            binding.tvBadge3Status.text = "Kazanıldı 🎉"
            binding.tvBadge3Status.setTextColor(Color.parseColor("#10B981"))
        } else {
            binding.tvBadge3Icon.text = "⏳"
            binding.tvBadge3Status.text = "${b3.currentValue} / ${b3.targetValue}"
            binding.tvBadge3Status.setTextColor(Color.parseColor("#6B7280"))
        }

        val b4 = badges[3]
        binding.tvBadge4Title.text = b4.title
        if (b4.isUnlocked) {
            binding.tvBadge4Icon.text = "🔥"
            binding.tvBadge4Status.text = "Kazanıldı"
            binding.tvBadge4Status.setTextColor(Color.parseColor("#EA580C"))
        } else {
            binding.tvBadge4Icon.text = "🔒"
            binding.tvBadge4Status.text = "Kilitli (${b4.currentValue}/${b4.targetValue})"
            binding.tvBadge4Status.setTextColor(Color.parseColor("#9CA3AF"))
        }
    }

    private fun showExamTargetDialog() {
        val exams = arrayOf("KPSS 2026", "AGS 2026", "ALES 2026", "DGS 2026")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Sınav Hedefini Seç 🎯")
            .setItems(exams) { _, which ->
                viewModel.updateExamTarget(exams[which])
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
