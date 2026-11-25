package com.example.makva

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.local.displaySubjectName
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.databinding.ActivityMainBinding
import com.example.makva.util.MakvaCrashShield
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val socialManager = SocialArenaManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController

        binding.bottomNavigationView.setupWithNavController(navController)

        // 1. Dinamik Presence (.info/connected) sistemini başlat
        lifecycleScope.launch {
            if (!socialManager.isAuthenticated) return@launch
            val dao = MakvaDatabase.getDatabase(this@MainActivity).makvaDao()
            val progress = dao.getUserProgressOnce()
            val strongTopic = dao.getStrongestTopicFlow().firstOrNull()
            socialManager.setupRealtimePresence(
                leaguePoints = progress?.leaguePoints ?: 0,
                favoriteSubject = strongTopic?.displaySubjectName() ?: "Tarih"
            )
        }

        // 2. Uygulama açıkken gelen oyun davetlerini (invitations/{myUid}) dinle ve üstten banner indir!
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                socialManager.observeIncomingInvitations().collect { invites ->
                    val latest = invites.lastOrNull()
                    if (latest != null) {
                        binding.tvGlobalInviteDesc.text =
                            "${latest.fromName} seni ${latest.examType} • ${latest.topicName} düellosuna davet etti!"
                        binding.cardGlobalInviteBanner.visibility = View.VISIBLE
                        binding.cardGlobalInviteBanner.translationY = -200f
                        binding.cardGlobalInviteBanner.animate().translationY(0f).setDuration(300).start()

                        binding.btnGlobalInviteAccept.setOnClickListener {
                            lifecycleScope.launch {
                                socialManager.removeInvitation(latest.inviteId)
                                binding.cardGlobalInviteBanner.visibility = View.GONE
                                navController.navigate(
                                    R.id.multiplayerLobbyFragment,
                                    bundleOf("joinRoomId" to latest.roomId)
                                )
                            }
                        }

                        binding.btnGlobalInviteDecline.setOnClickListener {
                            lifecycleScope.launch {
                                socialManager.removeInvitation(latest.inviteId)
                                binding.cardGlobalInviteBanner.visibility = View.GONE
                            }
                        }
                    } else {
                        binding.cardGlobalInviteBanner.visibility = View.GONE
                    }
                }
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            MakvaCrashShield.setUserContext(
                userId = socialManager.currentUid,
                screenName = destination.label?.toString() ?: "UnknownScreen"
            )

            when (destination.id) {
                R.id.flashcardArenaFragment,
                R.id.testArenaFragment,
                R.id.multiplayerLobbyFragment,
                R.id.testResultFragment,
                R.id.authFragment -> {
                    binding.bottomNavigationView.visibility = View.GONE
                }
                else -> {
                    binding.bottomNavigationView.visibility = View.VISIBLE
                }
            }
        }
    }
}
