package com.styleoai.app.data.remote

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug build App Check installer.
 * Uses DebugAppCheckProviderFactory so local emulators and dev builds can obtain App Check tokens
 * once the debug token from Logcat is registered in Firebase Console (styleoai-dev -> App Check).
 */
object AppCheckInitializer {
    fun install(context: Context) {
        if (!FirebaseBootstrap.isConfigured(context)) return
        runCatching {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }
    }
}
