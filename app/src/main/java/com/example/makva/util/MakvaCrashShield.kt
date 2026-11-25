package com.example.makva.util

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlin.coroutines.CoroutineContext

object MakvaCrashShield {

    private val crashlytics: FirebaseCrashlytics?
        get() = try {
            FirebaseCrashlytics.getInstance()
        } catch (e: Exception) {
            null
        }

    // 1. Tüm Coroutine'ler için Merkezi Hata Yakalayıcı (Uygulamanın çökmesini engeller)
    fun coroutineHandler(
        tag: String = "MakvaSafeCoroutine",
        onError: ((Throwable) -> Unit)? = null
    ): CoroutineExceptionHandler {
        return CoroutineExceptionHandler { _: CoroutineContext, throwable: Throwable ->
            Log.e(tag, "Yakalanan Coroutine Hatası: ${throwable.localizedMessage}", throwable)
            recordNonFatal(tag, throwable)
            onError?.invoke(throwable)
        }
    }

    // 2. Güvenli Suspend İşlem Bloğu (Try-Catch + Crashlytics Raporlama)
    suspend inline fun <T> runSafely(
        tag: String,
        defaultValue: T,
        crossinline block: suspend () -> T
    ): T {
        return try {
            block()
        } catch (e: Throwable) {
            recordNonFatal(tag, e)
            defaultValue
        }
    }

    // 3. Uygulamayı Çökertmeyen (Non-Fatal) Hataları Firebase Crashlytics'e Gönder
    fun recordNonFatal(tag: String, throwable: Throwable) {
        try {
            crashlytics?.apply {
                log("[$tag] Hata: ${throwable.message}")
                setCustomKey("last_error_tag", tag)
                recordException(throwable)
            }
        } catch ( ignored: Exception) {
            // Crashlytics henüz başlamadıysa sessizce geç
        }
    }

    // 4. Hangi ekranda veya hangi kullanıcıda hata olduğunu takip etmek için Breadcrumb kaydı
    fun setUserContext(userId: String, screenName: String) {
        try {
            crashlytics?.apply {
                setUserId(userId)
                setCustomKey("active_screen", screenName)
            }
        } catch (ignored: Exception) {}
    }
}