package com.example.util

import android.content.Context
import com.example.ui.theme.ThemePreference

class PrefsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "kiranabill_prefs",
        Context.MODE_PRIVATE
    )

    fun loadThemePreference(): ThemePreference {
        val raw = prefs.getString(KEY_THEME, ThemePreference.SYSTEM.name)
        return ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    fun saveThemePreference(pref: ThemePreference) {
        prefs.edit().putString(KEY_THEME, pref.name).apply()
    }

    private companion object {
        const val KEY_THEME = "theme_pref"
    }
}
