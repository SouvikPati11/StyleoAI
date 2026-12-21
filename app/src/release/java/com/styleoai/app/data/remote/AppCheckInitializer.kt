package com.styleoai.app.data.remote

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Release build App Check installer.
 * Uses Google Play Integrity hardware attestation against the connected Firebase project.
 */
object AppCheckInitializer {
    fun install(context: Context) {
        if (!FirebaseBootstrap.isConfigured(context)) return
        runCatching {
            Firebase.appCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }
    }
}
