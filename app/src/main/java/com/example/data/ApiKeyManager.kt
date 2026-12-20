package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val API_KEY_PREFS_NAME = "venture_user_secrets"
private const val KEY_GEMINI_API_KEY = "gemini_api_key"
private const val APPCHECK_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val APPCHECK_INTENT_PROVISIONED_KEY = "com.venture.rplay.APPCHECK_INTENT_PROVISIONED"

class ApiKeyManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(API_KEY_PREFS_NAME, Context.MODE_PRIVATE)

    private val _apiKey = MutableStateFlow(prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty().trim())
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    fun getApiKey(): String = _apiKey.value

    fun hasApiKey(): Boolean = _apiKey.value.isNotBlank()

    fun saveApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        prefs.edit().putString(KEY_GEMINI_API_KEY, cleaned).commit()
        _apiKey.value = cleaned
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).commit()
        _apiKey.value = ""
    }

    fun isEmulatorAppCheckActive(): Boolean {
        if (!BuildConfig.DEBUG) return false
        val app = try {
            if (FirebaseApp.getApps(appContext).isEmpty()) null else FirebaseApp.getInstance()
        } catch (_: Exception) {
            null
        } ?: return false
        val appCheckPrefs = appContext.getSharedPreferences(
            "$APPCHECK_STORE_PREFIX${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        return appCheckPrefs.getBoolean(APPCHECK_INTENT_PROVISIONED_KEY, false)
    }
}
