package com.vendofacil.app.core

import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimeAndStatsTest {
    private fun ms(iso: String) = OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    private fun day(iso: String) = LocalDate.parse(iso).toEpochDay()

    @Test fun dia_comercial_usa_el_desfase_de_la_venta() {
        // 23:30 en CDMX (UTC-6) = 05:30 UTC del día siguiente; debe contar para el día local.
        assertEquals(day("2026-10-20"), BusinessDay.epochDay(ms("2026-10-20T23:30:00-06:00"), -360, 0))
        assertEquals(day("2026-10-21"), BusinessDay.epochDay(ms("2026-10-21T00:00:00-06:00"), -360, 0))
    }

    @Test fun dia_comercial_respeta_la_hora_de_corte() {
        // Corte 04:00: la venta de la 01:00 pertenece al día anterior; la de las 04:00 al nuevo.
        assertEquals(day("2026-10-20"), BusinessDay.epochDay(ms("2026-10-21T01:00:00-06:00"), -360, 240))
        assertEquals(day("2026-10-21"), BusinessDay.epochDay(ms("2026-10-21T04:00:00-06:00"), -360, 240))
        // Mismo instante en Tijuana (UTC-7) es otra hora local.
        assertEquals(day("2026-10-20"), BusinessDay.epochDay(ms("2026-10-21T04:30:00-06:00"), -420, 240))
    }

    @Test fun rangos_rapidos() {
        val t = day("2026-10-21") // miércoles
        assertEquals(DayRange(t, t), DateRanges.of(QuickRange.TODAY, t))
        assertEquals(DayRange(t - 1, t - 1), DateRanges.of(QuickRange.YESTERDAY, t))
        assertEquals(7, DateRanges.of(QuickRange.LAST_7_DAYS, t).days)
        assertEquals(DayRange(day("2026-10-19"), t), DateRanges.of(QuickRange.THIS_WEEK, t), "la semana empieza en lunes")
        assertEquals(DayRange(day("2026-10-01"), t), DateRanges.of(QuickRange.THIS_MONTH, t))
        assertEquals(DayRange(day("2026-09-01"), day("2026-09-30")), DateRanges.of(QuickRange.LAST_MONTH, t))
        assertEquals(DayRange(day("2025-12-01"), day("2025-12-31")), DateRanges.of(QuickRange.LAST_MONTH, day("2026-01-15")), "cruza de año")
        assertEquals(DayRange(day("2024-02-01"), day("2024-02-29")), DateRanges.of(QuickRange.LAST_MONTH, day("2024-03-10")), "febrero bisiesto")
        assertEquals(DayRange(5, 9), DateRanges.custom(9, 5))
    }

    @Test fun estadisticas_excluyen_anuladas_y_marcan_ganancia_estimada() {
        val d = day("2026-10-20")
        val facts = listOf(
            SaleFact("elote", 2, 2500, 1200, d, false),
            SaleFact("churro", 1, 3000, null, d, false),
            SaleFact("elote", 1, 2500, 1200, d, true),         // anulada
            SaleFact("elote", 1, 2500, 1200, d - 1, false),    // otro día
            SaleFact("churro", 3, 1500, 500, d + 2, false),    // fuera de rango
        )
        val s = Stats.summarize(facts, DayRange(d - 1, d + 1))
        assertEquals(10500L, s.totalCents)               // 5000 + 3000 + 2500
        assertEquals(2600L + 3000L + 1300L, s.profitCents)
        assertEquals(3, s.salesCount)
        assertEquals(4L, s.units)
        assertTrue(s.profitIsEstimated)
        assertEquals(3, s.daily.size, "incluye los días sin ventas")
        assertEquals(listOf(2500L, 8000L, 0L), s.daily.map { it.salesCents })
        assertEquals(listOf("elote", "churro"), s.ranking.map { it.productId })
        assertEquals(3L, s.ranking[0].units)
    }

    @Test fun estadisticas_vacias() {
        val s = Stats.summarize(emptyList(), DayRange(1, 1))
        assertTrue(s.isEmpty); assertFalse(s.profitIsEstimated); assertEquals(0L, s.totalCents)
    }

    @Test fun ranking_desempata_por_importe() {
        val r = Stats.summarize(listOf(SaleFact("a", 1, 100, 0, 1, false), SaleFact("b", 1, 900, 0, 1, false)), DayRange(1, 1)).ranking
        assertEquals(listOf("b", "a"), r.map { it.productId })
    }
}
