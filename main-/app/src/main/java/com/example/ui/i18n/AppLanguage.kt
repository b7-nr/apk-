package com.example.ui.i18n

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val nativeLabel: String, val isRtl: Boolean) {
    AR("ar", "العربية", true),
    EN("en", "English", false);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: AR
    }
}

object LanguagePrefs {
    private const val PREFS_NAME = "device_log_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun load(context: Context): AppLanguage {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_LANGUAGE, null)
        return AppLanguage.fromCode(saved)
    }

    fun save(context: Context, language: AppLanguage) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.AR }
val LocalAppStrings = staticCompositionLocalOf { ArabicStrings }
