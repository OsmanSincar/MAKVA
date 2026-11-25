package com.example.makva.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.databinding.FragmentArenaBinding
import kotlinx.coroutines.launch

class ArenaFragment : Fragment() {

    private var _binding: FragmentArenaBinding? = null
    private val binding get() = _binding!!
    private val socialManager = SocialArenaManager()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentArenaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        val repository = MakvaRepository(dao)

        viewLifecycleOwner.lifecycleScope.launch {
            repository.ensureSeeded()
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.userProgressFlow.collect { progress ->
                    progress?.let {
                        binding.tvArenaLeagueName.text = it.leagueName
                        binding.tvArenaRp.text = "${it.leaguePoints} RP"
                    }
                }
            }
        }

        // Sağ üst "🤝 Arkadaşlar" butonu -> FriendsBottomSheetFragment açar
        binding.btnArenaFriends.setOnClickListener {
            if (requireSocialAccount()) FriendsBottomSheetFragment().show(parentFragmentManager, "FriendsSheetFromArena")
        }

        // 1. TEK OYUNCU: Offline / Bireysel Test Arenası
        // 1. TEK OYUNCU (OFFLINE): Önce Sınav, Ders ve Çoklu Alt Konu Seçim penceresini açar!
        binding.cardSinglePlayer.setOnClickListener {
            TopicFilterBottomSheetFragment(isMultiplayerHost = false)
                .show(parentFragmentManager, "OfflineTopicFilterSheet")
        }

        // 2. ODA KUR (HOST): Oda kurma penceresini açar, başarılı olunca doğrudan odaya yönlendirir
        binding.cardCreateRoomHub.setOnClickListener {
            if (!requireSocialAccount()) return@setOnClickListener
            TopicFilterBottomSheetFragment(isMultiplayerHost = true)
                .show(parentFragmentManager, "OnlineHostTopicFilterSheet")
        }

        // 3. ODALARA KATIL (LOBBY): Mevcut açık odaların listelendiği Lobi ekranına yönlendirir
        binding.cardJoinLobbyHub.setOnClickListener {
            if (!requireSocialAccount()) return@setOnClickListener
            findNavController().navigate(R.id.multiplayerLobbyFragment)
        }
    }

    private fun requireSocialAccount(): Boolean {
        if (socialManager.isAuthenticated) return true
        Toast.makeText(requireContext(), "Online ve arkadaş özellikleri için önce giriş yap.", Toast.LENGTH_LONG).show()
        findNavController().navigate(R.id.authFragment)
        return false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
