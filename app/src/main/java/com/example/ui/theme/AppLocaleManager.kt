package com.example.ui.theme

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Uygulama içi dil seçimi yöneticisi (Sistem / Türkçe / English).
 * Android 13+ (API 33+) cihazlarda sistem LocaleManager kullanır;
 * API 26-32 cihazlarda Context Configuration güncellemesi sağlar.
 */
object AppLocaleManager {

    const val LANG_SYSTEM = "system"
    const val LANG_TR = "tr"
    const val LANG_EN = "en"

    fun applyLanguage(context: Context, languageCode: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val locales = when (languageCode) {
                LANG_TR -> LocaleList.forLanguageTags("tr")
                LANG_EN -> LocaleList.forLanguageTags("en")
                else -> LocaleList.getEmptyLocaleList()
            }
            localeManager?.applicationLocales = locales
        } else {
            val locale = when (languageCode) {
                LANG_TR -> Locale("tr", "TR")
                LANG_EN -> Locale("en", "US")
                else -> Locale.getDefault()
            }
            Locale.setDefault(locale)
            val config = Configuration(context.resources.configuration)
            config.setLocale(locale)
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
        }
    }

    fun wrapContext(base: Context, languageCode: String): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || languageCode == LANG_SYSTEM) {
            return base
        }
        val locale = when (languageCode) {
            LANG_TR -> Locale("tr", "TR")
            LANG_EN -> Locale("en", "US")
            else -> return base
        }
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
