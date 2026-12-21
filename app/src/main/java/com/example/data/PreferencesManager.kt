package com.example.data

import android.content.Context
import com.example.data.model.AiMode
import com.example.data.model.LayoutPreference
import com.example.data.model.ModelSpeed
import com.example.data.model.ThemePreference

class PreferencesManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themePreference: ThemePreference
        get() = ThemePreference.fromId(prefs.getString(KEY_THEME, null))
        set(value) {
            prefs.edit().putString(KEY_THEME, value.id).apply()
        }

    var defaultMode: AiMode
        get() = AiMode.fromId(prefs.getString(KEY_MODE, null))
        set(value) {
            prefs.edit().putString(KEY_MODE, value.id).apply()
        }

    var defaultSpeed: ModelSpeed
        get() = ModelSpeed.fromId(prefs.getString(KEY_SPEED, null))
        set(value) {
            prefs.edit().putString(KEY_SPEED, value.id).apply()
        }

    var layoutPreference: LayoutPreference
        get() = LayoutPreference.fromId(prefs.getString(KEY_LAYOUT, null))
        set(value) {
            prefs.edit().putString(KEY_LAYOUT, value.id).apply()
        }

    var selectedLanguageIds: List<String>
        get() = prefs.getString(KEY_SELECTED_LANGS, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        set(value) {
            prefs.edit().putString(KEY_SELECTED_LANGS, value.distinct().joinToString(",")).apply()
        }

    var autoPreviewApps: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PREVIEW, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_PREVIEW, value).apply()
        }

    var customVoiceProfilesJson: String
        get() = prefs.getString(KEY_VOICE_PROFILES, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_VOICE_PROFILES, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "vela_preferences"
        private const val KEY_THEME = "theme_preference"
        private const val KEY_MODE = "default_mode"
        private const val KEY_SPEED = "default_speed"
        private const val KEY_LAYOUT = "layout_preference"
        private const val KEY_SELECTED_LANGS = "selected_language_ids"
        private const val KEY_AUTO_PREVIEW = "auto_preview_apps"
        private const val KEY_VOICE_PROFILES = "custom_voice_profiles_json"
    }
}
