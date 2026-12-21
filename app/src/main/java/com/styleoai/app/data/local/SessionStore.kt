package com.styleoai.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.styleoai.app.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.styleoDataStore: DataStore<Preferences> by preferencesDataStore(name = "styleo_session")

class SessionStore(private val context: Context) {
    private val keyActiveUid = stringPreferencesKey("active_uid")
    private val keyThemeMode = stringPreferencesKey("app_theme_mode")
    private val keyTrialDismissedForPrefix = "trial_dismissed_"

    val activeUid: Flow<String?> = context.styleoDataStore.data.map { prefs ->
        prefs[keyActiveUid]?.takeIf { it.isNotBlank() }
    }

    /** First-install default is explicitly LIGHT Theme per design requirement. */
    val themeMode: Flow<AppThemeMode> = context.styleoDataStore.data.map { prefs ->
        val raw = prefs[keyThemeMode]
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.LIGHT
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.styleoDataStore.edit { prefs ->
            prefs[keyThemeMode] = mode.name
        }
    }

    suspend fun setActiveUid(uid: String?) {
        context.styleoDataStore.edit { prefs ->
            if (uid.isNullOrBlank()) prefs.remove(keyActiveUid)
            else prefs[keyActiveUid] = uid
        }
    }

    fun isTrialDismissedFor(uid: String): Flow<Boolean> = context.styleoDataStore.data.map { prefs ->
        prefs[booleanPreferencesKey("$keyTrialDismissedForPrefix$uid")] ?: false
    }

    suspend fun setTrialDismissedFor(uid: String, dismissed: Boolean) {
        context.styleoDataStore.edit { prefs ->
            prefs[booleanPreferencesKey("$keyTrialDismissedForPrefix$uid")] = dismissed
        }
    }
}
