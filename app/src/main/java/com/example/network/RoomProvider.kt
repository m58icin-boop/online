package com.example.network

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp

object RoomProvider {
    fun createRepository(context: Context): RoomRepository {
        val appContext = context.applicationContext
        val firebaseReady = try {
            val apps = FirebaseApp.getApps(appContext)
            if (apps.isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(appContext) != null
            }
        } catch (e: Throwable) {
            Log.i("KesifProvider", "Firebase not configured yet; using local practice mode.")
            false
        }
        return if (firebaseReady) {
            FirebaseRoomService()
        } else {
            LocalPracticeRoomService()
        }
    }
}
