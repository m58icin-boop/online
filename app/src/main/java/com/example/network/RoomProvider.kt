package com.example.network

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

object RoomProvider {
    fun createRepository(context: Context): RoomRepository {
        val appContext = context.applicationContext
        var failureReason: String? = null

        val firebaseApp = try {
            val apps = FirebaseApp.getApps(appContext)
            if (apps.isNotEmpty()) {
                apps.first()
            } else {
                val defaultApp = FirebaseApp.initializeApp(appContext)
                if (defaultApp != null) {
                    defaultApp
                } else {
                    val options = FirebaseOptions.fromResource(appContext)
                    if (options != null) {
                        FirebaseApp.initializeApp(appContext, options)
                    } else {
                        failureReason =
                            "Bu APK içinde google-services.json yapılandırması bulunamadı (GitHub derlemesinde app/google-services.json veya GOOGLE_SERVICES_JSON_BASE64 eksik olabilir)."
                        null
                    }
                }
            }
        } catch (e: Throwable) {
            Log.e("KesifProvider", "Firebase init failed", e)
            failureReason = "Firebase başlatılamadı: ${e.message ?: e::class.java.simpleName}"
            null
        }

        if (firebaseApp == null) {
            return LocalPracticeRoomService(initError = failureReason)
        }

        return try {
            FirebaseRoomService()
        } catch (e: Throwable) {
            Log.e("KesifProvider", "FirebaseRoomService init failed", e)
            LocalPracticeRoomService(
                initError = "Firebase servisine bağlanılamadı: ${e.message ?: e::class.java.simpleName}"
            )
        }
    }
}
