package com.vendofacil.app.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Idioma de la app elegido por el usuario (Sistema, Español o English). Usa las "preferencias de idioma
 * por app" de Android: en Android 13+ también aparece en Ajustes del sistema; en versiones anteriores
 * AppCompat lo guarda y lo aplica al abrir (servicio AppLocalesMetadataHolderService en el manifiesto).
 */
object AppLanguage {
    const val SYSTEM = ""
    val supported = listOf(SYSTEM, "es", "en")

    /** "" = idioma del sistema; si no, "es" o "en". */
    fun current(): String = AppCompatDelegate.getApplicationLocales().get(0)?.language ?: SYSTEM

    fun set(tag: String) {
        AppCompatDelegate.setApplicationLocales(
            if (tag == SYSTEM) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
        )
    }

    /** Idioma efectivo que se manda al servidor para los textos de las notificaciones: "es" o "en". */
    fun resolved(): String {
        val chosen = AppCompatDelegate.getApplicationLocales().get(0) ?: LocaleListCompat.getDefault().get(0) ?: Locale.getDefault()
        return if (chosen.language == "en") "en" else "es"
    }
}
