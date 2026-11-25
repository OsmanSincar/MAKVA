package com.example.makva.ui

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.remote.FirebaseSyncManager
import com.example.makva.databinding.FragmentAuthBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

class AuthFragment : Fragment() {

    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!

    private lateinit var syncManager: FirebaseSyncManager
    private var isRegisterMode = false

    // Google Sign-In Sonuç Alıcısı
    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val idToken = account.idToken
                if (idToken != null) {
                    authenticateWithGoogleToken(idToken)
                } else {
                    Toast.makeText(requireContext(), "Google Token alınamadı.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: ApiException) {
                Toast.makeText(requireContext(), "Google Giriş Hatası: ${e.statusCode}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
        syncManager = FirebaseSyncManager(dao)

        // Giriş <-> Kayıt Modu Geçişi
        binding.tvToggleAuthMode.setOnClickListener {
            isRegisterMode = !isRegisterMode
            if (isRegisterMode) {
                binding.tilName.visibility = View.VISIBLE
                binding.btnSubmitAuth.text = "Hesap Oluştur ve Yedekle"
                binding.tvToggleAuthMode.text = "Zaten hesabın var mı? Giriş Yap"
            } else {
                binding.tilName.visibility = View.GONE
                binding.btnSubmitAuth.text = "Giriş Yap"
                binding.tvToggleAuthMode.text = "Hesabın yok mu? Hemen Kayıt Ol"
            }
        }

        // E-posta / Şifre Butonu
        binding.btnSubmitAuth.setOnClickListener {
            val email = binding.etEmail.text?.toString().orEmpty()
            val password = binding.etPassword.text?.toString().orEmpty()
            val name = binding.etName.text?.toString().orEmpty()

            if (email.isBlank() || password.length < 6 || (isRegisterMode && name.isBlank())) {
                Toast.makeText(requireContext(), "E-posta, en az 6 karakterli şifre ve kayıt için adını gir.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.btnSubmitAuth.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                val result = if (isRegisterMode) {
                    syncManager.registerWithEmail(name, email, password)
                } else {
                    syncManager.loginWithEmail(email, password)
                }
                binding.btnSubmitAuth.isEnabled = true

                result.onSuccess { user ->
                    Toast.makeText(requireContext(), "Hoş geldin ${user.displayName ?: user.email}! Verilerin bulutla eşitlendi ☁️", Toast.LENGTH_LONG).show()
                    findNavController().navigateUp()
                }.onFailure { err ->
                    Toast.makeText(requireContext(), "Hata: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }

        // Google ile Giriş Butonu
        binding.btnGoogleSignIn.setOnClickListener {
            startGoogleSignIn()
        }

        // Çevrimdışı Devam Et
        binding.tvContinueOffline.setOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun startGoogleSignIn() {
        // google-services.json tarafından üretilen default_web_client_id kaynağını dinamik bulur
        val clientIdResId = resources.getIdentifier("default_web_client_id", "string", requireContext().packageName)
        if (clientIdResId == 0) {
            Toast.makeText(
                requireContext(),
                "Firebase Console'da Google Sign-In aktif edilip google-services.json güncellenmeli.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(clientIdResId))
            .requestEmail()
            .build()

        val googleSignInClient = GoogleSignIn.getClient(requireContext(), gso)
        googleSignInLauncher.launch(googleSignInClient.signInIntent)
    }

    private fun authenticateWithGoogleToken(idToken: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            syncManager.signInWithGoogleToken(idToken)
                .onSuccess { user ->
                    Toast.makeText(requireContext(), "Google ile bağlandı: ${user.displayName} ☁️", Toast.LENGTH_SHORT).show()
                    findNavController().navigateUp()
                }
                .onFailure { err ->
                    Toast.makeText(requireContext(), "Google Giriş Hatası: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
