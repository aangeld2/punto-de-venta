package com.vendofacil.app.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Filtros rápidos de estadísticas (RF-EST-02). */
enum class QuickRange { TODAY, YESTERDAY, LAST_7_DAYS, THIS_WEEK, THIS_MONTH, LAST_MONTH }

/** Rango de días comerciales, inclusivo, en "epoch days". */
data class DayRange(val from: Long, val to: Long) {
    init { require(from <= to) { "from > to" } }
    val days: Long get() = to - from + 1
}

object DateRanges {
    fun of(range: QuickRange, todayEpochDay: Long): DayRange {
        val today = LocalDate.ofEpochDay(todayEpochDay)
        return when (range) {
            QuickRange.TODAY -> DayRange(todayEpochDay, todayEpochDay)
            QuickRange.YESTERDAY -> DayRange(todayEpochDay - 1, todayEpochDay - 1)
            QuickRange.LAST_7_DAYS -> DayRange(todayEpochDay - 6, todayEpochDay)
            QuickRange.THIS_WEEK -> DayRange(
                today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay(), todayEpochDay)
            QuickRange.THIS_MONTH -> DayRange(today.withDayOfMonth(1).toEpochDay(), todayEpochDay)
            QuickRange.LAST_MONTH -> {
                val first = today.withDayOfMonth(1).minusMonths(1)
                DayRange(first.toEpochDay(), first.with(TemporalAdjusters.lastDayOfMonth()).toEpochDay())
            }
        }
    }

    /** Rango personalizado (RF-EST-03): acepta las fechas en cualquier orden. */
    fun custom(a: Long, b: Long) = DayRange(minOf(a, b), maxOf(a, b))
}
