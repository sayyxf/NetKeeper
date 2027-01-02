package com.netoptimizer.app

import android.content.Context
import android.content.res.Configuration
import com.netoptimizer.app.service.NetworkGuardianService
import java.util.Locale

/** Applies the optional in-app language override ("en" or "ta") on top of the system locale. */
object LocaleHelper {
    const val SYSTEM = "system"
    const val ENGLISH = "en"
    const val TAMIL = "ta"

    fun language(context: Context): String =
        context
            .getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
            .getString(NetworkGuardianService.KEY_LANGUAGE, SYSTEM) ?: SYSTEM

    fun wrap(context: Context): Context {
        val tag = language(context)
        if (tag == SYSTEM || tag.isBlank()) return context
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
