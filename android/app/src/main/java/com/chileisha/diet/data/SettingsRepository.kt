package com.chileisha.diet.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore by preferencesDataStore(name = "chileisha_settings")

class SettingsRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val secretPrefs by lazy {
        context.getSharedPreferences("chileisha_encrypted_secrets", Context.MODE_PRIVATE)
    }

    private object Keys {
        val MODEL_NAME = stringPreferencesKey("model_name")
        val THINKING_LEVEL = stringPreferencesKey("thinking_level")
        val DESIRED_THINKING_LEVEL = stringPreferencesKey("desired_thinking_level")
        val GAS_URL = stringPreferencesKey("gas_url")
        val ONGOING_NOTIFICATION = booleanPreferencesKey("ongoing_notification")
        val CUSTOM_RULES = stringPreferencesKey("custom_rules")
        val QUICK_PRESETS = stringPreferencesKey("quick_presets")
        val SECRET_KEY_PREF = "enc_gemini_api_key"
        val SECRET_GAS_PREF = "enc_gas_secret"
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val presets = prefs[Keys.QUICK_PRESETS]?.let { raw ->
            runCatching { json.decodeFromString<List<QuickPreset>>(raw) }.getOrNull()
        } ?: defaultQuickPresets()

        val storedThinking = prefs[Keys.THINKING_LEVEL]
            ?.let { ThinkingTierPolicy.normalizeTier(it) }
            ?.ifBlank { AppSettings.THINKING_AUTO }
            ?: AppSettings.THINKING_AUTO
        val storedDesired = prefs[Keys.DESIRED_THINKING_LEVEL]
            ?.let { ThinkingTierPolicy.normalizeTier(it) }
            ?.ifBlank { storedThinking }
            ?: storedThinking

        AppSettings(
            geminiApiKey = KeystoreCrypto.decrypt(secretPrefs.getString(Keys.SECRET_KEY_PREF, "") ?: ""),
            modelName = prefs[Keys.MODEL_NAME]?.ifBlank { AppSettings.DEFAULT_MODEL_NAME }
                ?: AppSettings.DEFAULT_MODEL_NAME,
            thinkingLevel = storedThinking,
            desiredThinkingLevel = storedDesired,
            gasUrl = prefs[Keys.GAS_URL]?.ifBlank { AppSettings.DEFAULT_GAS_URL }
                ?: AppSettings.DEFAULT_GAS_URL,
            gasSecret = KeystoreCrypto.decrypt(secretPrefs.getString(Keys.SECRET_GAS_PREF, "") ?: ""),
            ongoingNotificationEnabled = prefs[Keys.ONGOING_NOTIFICATION] ?: false,
            customRules = prefs[Keys.CUSTOM_RULES]?.ifBlank { AppSettings.DEFAULT_CUSTOM_RULES }
                ?: AppSettings.DEFAULT_CUSTOM_RULES,
            quickPresets = presets
        )
    }

    suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

    suspend fun saveSettings(
        geminiApiKey: String,
        modelName: String,
        thinkingLevel: String,
        gasUrl: String,
        gasSecret: String,
        ongoingNotificationEnabled: Boolean,
        customRules: String,
        quickPresets: List<QuickPreset>,
        desiredThinkingLevel: String = thinkingLevel
    ) {
        secretPrefs.edit()
            .putString(Keys.SECRET_KEY_PREF, KeystoreCrypto.encrypt(geminiApiKey.trim()))
            .putString(Keys.SECRET_GAS_PREF, KeystoreCrypto.encrypt(gasSecret.trim()))
            .apply()

        val normalizedDesired = ThinkingTierPolicy.normalizeTier(desiredThinkingLevel)
            .ifBlank { AppSettings.THINKING_AUTO }
        val normalizedEffective = ThinkingTierPolicy.normalizeTier(thinkingLevel)
            .ifBlank { AppSettings.THINKING_AUTO }

        context.settingsDataStore.edit { prefs ->
            prefs[Keys.MODEL_NAME] = modelName.trim().ifBlank { AppSettings.DEFAULT_MODEL_NAME }
            prefs[Keys.THINKING_LEVEL] = normalizedEffective
            prefs[Keys.DESIRED_THINKING_LEVEL] = normalizedDesired
            prefs[Keys.GAS_URL] = gasUrl.trim().ifBlank { AppSettings.DEFAULT_GAS_URL }
            prefs[Keys.ONGOING_NOTIFICATION] = ongoingNotificationEnabled
            prefs[Keys.CUSTOM_RULES] = customRules.trim().ifBlank { AppSettings.DEFAULT_CUSTOM_RULES }
            prefs[Keys.QUICK_PRESETS] = json.encodeToString(quickPresets)
        }
    }
}
