package com.trin.stonks.utils

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.trin.stonks.data.FirebaseConfig

object FirebaseInitializer {
    private const val APP_NAME = "userApp"

    fun initializeFirebase(context: Context, config: FirebaseConfig): FirebaseFirestore {
        val existingApp = try {
            FirebaseApp.getInstance(APP_NAME)
        } catch (e: Exception) {
            null
        }

        if (existingApp != null) {
            val opts = existingApp.options
            val sameConfig = opts.projectId == config.projectId &&
                opts.applicationId == config.appId &&
                opts.apiKey == config.apiKey
            if (sameConfig) {
                return FirebaseFirestore.getInstance(existingApp)
            }
            existingApp.delete()
        }

        val options = FirebaseOptions.Builder()
            .setProjectId(config.projectId)
            .setApplicationId(config.appId)
            .setApiKey(config.apiKey)
            .setDatabaseUrl(config.databaseUrl ?: "https://${config.projectId}.firebaseio.com")
            .setStorageBucket(config.storageBucket ?: "${config.projectId}.appspot.com")
            .build()

        val app = FirebaseApp.initializeApp(context, options, APP_NAME)
        val firestore = FirebaseFirestore.getInstance(app)
        try {
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(104857600L)
                        .build()
                )
                .build()
            firestore.firestoreSettings = settings
        } catch (e: IllegalStateException) {
            // Firestore already started; keep existing settings.
        }
        return firestore
    }

    fun getFirestore(): FirebaseFirestore {
        return try {
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(APP_NAME))
        } catch (e: Exception) {
            FirebaseFirestore.getInstance()
        }
    }
}