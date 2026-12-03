package com.vendofacil.app.core

/** Turno "HH:MM"–"HH:MM" (cierre hasta "24:00"). */
data class Interval(val open: String, val close: String)

/** day: 1 = lunes … 7 = domingo. */
data class DayHours(val day: Int, val closed: Boolean, val intervals: List<Interval>)

/** Motivo por el que un día del horario no es válido (la interfaz lo traduce). */
enum class HoursError { INVALID_DAY, CLOSED_WITH_INTERVALS, NEEDS_INTERVAL, TOO_MANY, FORMAT, OPEN_AFTER_CLOSE, OVERLAP }

/** Horario de atención (RF-NEG-14..18). Mismas reglas que el servidor (is_valid_business_hours). */
object Hours {
    private val OPEN = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    private val CLOSE = Regex("^(([01][0-9]|2[0-3]):[0-5][0-9]|24:00)$")

    fun minutes(hhmm: String): Int = hhmm.substring(0, 2).toInt() * 60 + hhmm.substring(3, 5).toInt()

    /** Devuelve null si el día es válido, o el motivo del error para mostrarlo junto al día. */
    fun dayError(d: DayHours): HoursError? {
        if (d.day !in 1..7) return HoursError.INVALID_DAY
        if (d.closed) return if (d.intervals.isEmpty()) null else HoursError.CLOSED_WITH_INTERVALS
        if (d.intervals.isEmpty()) return HoursError.NEEDS_INTERVAL
        if (d.intervals.size > 3) return HoursError.TOO_MANY
        var prevClose = -1
        for (iv in d.intervals.sortedBy { it.open }) {
            if (!OPEN.matches(iv.open) || !CLOSE.matches(iv.close)) return HoursError.FORMAT
            val o = minutes(iv.open); val c = minutes(iv.close)
            if (o >= c) return HoursError.OPEN_AFTER_CLOSE
            if (o < prevClose) return HoursError.OVERLAP
            prevClose = c
        }
        return null
    }

    fun isValid(week: List<DayHours>): Boolean =
        week.size <= 7 && week.map { it.day }.toSet().size == week.size && week.all { dayError(it) == null }

    /** ¿Abierto ahora? dayOfWeek 1..7 (lunes = 1), minuteOfDay 0..1439 (RF-NEG-18). */
    fun isOpen(week: List<DayHours>, dayOfWeek: Int, minuteOfDay: Int): Boolean {
        val d = week.firstOrNull { it.day == dayOfWeek } ?: return false
        if (d.closed) return false
        return d.intervals.any { minuteOfDay >= minutes(it.open) && minuteOfDay < minutes(it.close) }
    }

    /** Copiar el horario de un día a otros (RF-NEG-16). */
    fun copy(week: List<DayHours>, fromDay: Int, toDays: Set<Int>): List<DayHours> {
        val src = week.firstOrNull { it.day == fromDay } ?: return week
        val kept = week.filter { it.day !in toDays || it.day == fromDay }
        return (kept + toDays.filter { it != fromDay }.map { src.copy(day = it) }).sortedBy { it.day }
    }
}
