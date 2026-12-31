package dev.fabesa.moneyhandler

import android.content.Context
import java.util.Locale

internal const val LANGUAGE_PREFERENCES = "app_language"
internal const val LANGUAGE_KEY = "language"

enum class AppLanguage(val locale: Locale) {
    ES(Locale.forLanguageTag("es-CR")),
    EN(Locale.forLanguageTag("en-US"));

    companion object {
        fun fromStored(value: String?): AppLanguage = entries.firstOrNull { it.name == value } ?: ES
    }
}

internal fun readAppLanguage(context: Context): AppLanguage = AppLanguage.fromStored(
    context.getSharedPreferences(LANGUAGE_PREFERENCES, Context.MODE_PRIVATE).getString(LANGUAGE_KEY, null)
)
