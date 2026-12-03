package com.example.auralingo.ui.util

import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Helper managing dynamic per-user application locale synchronization via AppCompatDelegate on Main thread.
 */
object LocaleManager {

    private val mainScope = CoroutineScope(Dispatchers.Main)

    /**
     * Applies the specified language code (normalizing names, BCP-47 tags, and ISO codes) to the application locales
     * on the Main thread if it differs from the currently active application locales.
     */
    fun applyLocale(languageCode: String?) {
        if (languageCode.isNullOrBlank()) return
        val normalized = normalizeToIso(languageCode)
        Log.d("LocaleSync", "Applying locale: $normalized (from raw: $languageCode)")

        mainScope.launch {
            try {
                val currentLocales = AppCompatDelegate.getApplicationLocales()
                val currentFirst = if (!currentLocales.isEmpty) currentLocales[0]?.language?.lowercase() else null

                if (currentFirst != normalized) {
                    val newLocales = LocaleListCompat.forLanguageTags(normalized)
                    AppCompatDelegate.setApplicationLocales(newLocales)
                }
            } catch (e: Exception) {
                Log.e("LocaleSync", "Failed to apply locale $normalized", e)
            }
        }
    }

    private fun normalizeToIso(input: String): String {
        val cleaned = input.trim().lowercase()
        val iso = cleaned.substringBefore("-")
        return when (iso) {
            "es", "spanish", "español" -> "es"
            "it", "italian", "italiano" -> "it"
            "fr", "french", "français" -> "fr"
            "de", "german", "deutsch" -> "de"
            "en", "english" -> "en"
            else -> {
                when {
                    cleaned.contains("span") || cleaned.contains("españ") -> "es"
                    cleaned.contains("ital") -> "it"
                    cleaned.contains("fren") || cleaned.contains("fran") -> "fr"
                    cleaned.contains("germ") || cleaned.contains("deut") -> "de"
                    else -> "en"
                }
            }
        }
    }
}
