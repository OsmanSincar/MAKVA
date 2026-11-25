package com.example.makva

import android.app.Application
import com.example.makva.data.local.MakvaDatabase
import com.example.makva.data.repository.MakvaRepository
import com.example.makva.util.MakvaCrashShield
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MakvaApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        try {
            FirebaseApp.initializeApp(this)
            FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = true
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // YENİ: Uygulama her açıldığında makva_seed_data.json içindeki 500+ soruyu kontrol et,
        // yeni eklenen sorular varsa mevcut kullanıcı ilerlemesini silmeden veritabanına aktar!
        applicationScope.launch(MakvaCrashShield.coroutineHandler("JsonDeltaSync")) {
            val dao = MakvaDatabase.getDatabase(this@MakvaApplication).makvaDao()
            val repository = MakvaRepository(dao)
            repository.syncJsonQuestionsIfNeeded(this@MakvaApplication)
        }

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            MakvaCrashShield.recordNonFatal("UncaughtThread_${thread.name}", throwable)
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}