package com.meraki.financas.ui.util

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import java.util.Locale

/**
 * Gerencia o idioma ativo via AndroidX AppCompat (compatível com Android 8+ e F-Droid).
 */
object AppLanguageManager {

    private const val PREFS_NAME = "meraki_language_prefs"
    private const val KEY_LANGUAGE_TAG = "selected_language_tag"

    fun currentLanguage(context: Context): AppLanguage {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            return AppLanguage.fromTag(appLocales.toLanguageTags().substringBefore(','))
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val cachedTag = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE_TAG, null)
            if (!cachedTag.isNullOrBlank()) {
                return AppLanguage.fromTag(cachedTag)
            }
        }
        return AppLanguage.SYSTEM
    }

    fun resolveActiveLocale(context: Context): Locale {
        val language = currentLanguage(context)
        if (language != AppLanguage.SYSTEM) {
            return language.toLocale()
        }
        val configLocales = context.resources.configuration.locales
        return if (!configLocales.isEmpty) {
            configLocales[0]
        } else {
            Locale.getDefault()
        }
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (language.tag == null) {
                    remove(KEY_LANGUAGE_TAG)
                } else {
                    putString(KEY_LANGUAGE_TAG, language.tag)
                }
            }
            .apply()

        val locales = if (language.tag == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
        MerakiWidgetUpdater.requestUpdateAll(context.applicationContext)
    }

    /**
     * Retorna um Context configurado com o idioma ativo do app para notificações e widgets Glance.
     */
    fun localizedContext(context: Context): Context {
        val language = currentLanguage(context)
        if (language == AppLanguage.SYSTEM) {
            return context
        }
        val locale = language.toLocale()
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        return context.createConfigurationContext(configuration)
    }
}
