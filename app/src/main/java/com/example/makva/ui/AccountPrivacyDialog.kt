package com.example.makva.ui

import android.app.Dialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.makva.R
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.remote.SocialArenaManager
import com.example.makva.data.repository.MakvaRepository
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AccountPrivacyDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val options = arrayOf(
            "🔒 Gizlilik Politikası (Data Safety)",
            "⚠️ Hesabımı ve Verilerimi Kalıcı Olarak Sil",
            "🚪 Oturumu Kapat"
        )

        return MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hesap ve Gizlilik Yönetimi")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openPrivacyPolicy()
                    1 -> confirmAccountDeletion()
                    2 -> performSignOut()
                }
            }
            .setNegativeButton("Kapat", null)
            .create()
    }

    private fun openPrivacyPolicy() {
        val privacyUrl = getString(com.example.makva.R.string.privacy_policy_url)
        if (privacyUrl.contains("REPLACE_WITH")) {
            Toast.makeText(requireContext(), "Gizlilik politikası bağlantısı henüz yayınlanmadı.", Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl))
        startActivity(intent)
    }

    private fun confirmAccountDeletion() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Hesabını Silmek İstediğine Emin Misin?")
            .setMessage("Bu işlem geri alınamaz. Sıralama puanların, arkadaş listen ve çözdüğün tüm istatistikler kalıcı olarak silinecektir.")
            .setPositiveButton("Evet, Kalıcı Olarak Sil") { _, _ ->
                executePermanentDeletion()
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun executePermanentDeletion() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val uid = user.uid

        lifecycleScope.launch {
            try {
                val rtdb = FirebaseDatabase.getInstance().reference
                val updates = mutableMapOf<String, Any?>()
                val friendsSnapshot = rtdb.child("friends").child(uid).get().await()
                val friendUids = friendsSnapshot.children.mapNotNull { it.key }

                updates["user_directory/$uid"] = null
                updates["friends/$uid"] = null
                updates["invitations/$uid"] = null
                updates["invite_codes/${SocialArenaManager().myInviteCode}"] = null
                friendUids.forEach { friendUid -> updates["friends/$friendUid/$uid"] = null }

                // Bire bir sohbet anahtarı sıralı iki UID'den oluşur; kendi arkadaş listemiz yeterli.
                friendUids.forEach { friendUid ->
                    val chatId = listOf(uid, friendUid).sorted().joinToString("_")
                    updates["chats/$chatId"] = null
                }

                // Gönderilmiş davetlerin alıcıları, kullanıcıya ait özel indeks üzerinden bulunur.
                val sentInvites = rtdb.child("invitations_sent").child(uid).get().await()
                sentInvites.children.forEach { sentInvite ->
                    val recipientUid = sentInvite.child("recipientUid").getValue(String::class.java)
                    val inviteId = sentInvite.child("inviteId").getValue(String::class.java)
                    if (!recipientUid.isNullOrBlank() && !inviteId.isNullOrBlank()) {
                        updates["invitations/$recipientUid/$inviteId"] = null
                    }
                }
                updates["invitations_sent/$uid"] = null

                val outgoingRequests = rtdb.child("friend_requests_sent").child(uid).get().await()
                outgoingRequests.children.mapNotNull { it.key }.forEach { targetUid ->
                    updates["friend_requests/$targetUid/$uid"] = null
                }
                updates["friend_requests/$uid"] = null
                updates["friend_requests_sent/$uid"] = null

                // Kullanıcının sahibi olduğu odaları sil, misafir olduğu odalardan çıkar.
                val rooms = rtdb.child("rooms").get().await()
                rooms.children.forEach { room ->
                    val roomId = room.key ?: return@forEach
                    if (room.child("hostUid").getValue(String::class.java) == uid) {
                        updates["rooms/$roomId"] = null
                    } else if (room.child("players").hasChild(uid)) {
                        updates["rooms/$roomId/players/$uid"] = null
                    }
                }
                rtdb.updateChildren(updates).await()
                FirebaseFirestore.getInstance().collection("users").document(uid).delete().await()

                // Yerel ilerlemeyi ancak bulut temizliği başarılı olduktan sonra sıfırla.
                val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
                val repository = MakvaRepository(dao)
                repository.clearAllLocalDataOnSignOut()

                // Firebase, yakın zamanda doğrulanmış oturum isteyebilir.
                user.delete().await()

                Toast.makeText(requireContext(), "Hesabınız ve tüm verileriniz başarıyla silindi.", Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.authFragment)
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Silme tamamlanamadı. Yeniden giriş yapıp tekrar dene. (${e.localizedMessage})", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun performSignOut() {
        lifecycleScope.launch {
            val dao = MakvaDatabase.getDatabase(requireContext()).makvaDao()
            val repository = MakvaRepository(dao)
            repository.clearAllLocalDataOnSignOut()
            FirebaseAuth.getInstance().signOut()
            findNavController().navigate(R.id.authFragment)
        }
    }
}
