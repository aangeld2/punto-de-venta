package com.vendofacil.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Fechas y horas legibles en el idioma de la app y la zona del negocio. */
object Fmt {
    fun zone(id: String?): ZoneId = runCatching { ZoneId.of(id ?: "") }.getOrElse { ZoneId.systemDefault() }

    fun instant(iso: String): Instant = OffsetDateTime.parse(iso).toInstant()

    fun at(iso: String, zone: String?): ZonedDateTime = instant(iso).atZone(zone(zone))

    /** "10:30" o "10:30 a. m." según el idioma del teléfono. */
    fun time(iso: String, zone: String?): String =
        at(iso, zone).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))

    /** "sáb, 29 nov" */
    fun dayShort(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))

    /** "sábado, 29 de noviembre de 2026" */
    fun dayLong(date: LocalDate): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.getDefault()))
            .replaceFirstChar { it.uppercase() }

    /** "29 nov 2026" */
    fun dateMedium(date: LocalDate): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

    fun dateMedium(iso: String, zone: String?): String = dateMedium(at(iso, zone).toLocalDate())

    /** "sáb 29 nov · 10:30" */
    fun dayAndTime(iso: String, zone: String?): String {
        val z = at(iso, zone)
        return dayShort(z.toLocalDate()) + " · " + time(iso, zone)
    }

    fun parseDate(s: String): LocalDate = LocalDate.parse(s.take(10))

    fun today(zone: String?): LocalDate = LocalDate.now(zone(zone))

    /** Minutos a "1 h 30 min" / "45 min". */
    fun duration(minutes: Int): String {
        val h = minutes / 60; val m = minutes % 60
        return when { h == 0 -> "$m min"; m == 0 -> "$h h"; else -> "$h h $m min" }
    }
}
