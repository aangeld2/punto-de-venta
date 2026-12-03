package com.vendofacil.app.core

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PolicyTest {
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L
    private fun snap(entitled: Boolean = true, until: Long? = now + 10 * day, verified: Long? = now - day, grace: Int = 7, state: String = "active") =
        AccessSnapshot(state, entitled, until, verified, grace)

    @Test fun acceso_completo_con_suscripcion_vigente_y_verificacion_reciente() {
        assertEquals(AccessLevel.FULL, AccessPolicy.level(snap(), now))
    }

    @Test fun solo_lectura_en_los_casos_limite() {
        assertEquals(AccessLevel.READ_ONLY, AccessPolicy.level(null, now), "sin datos")
        assertEquals(AccessLevel.READ_ONLY, AccessPolicy.level(snap(entitled = false), now), "servidor dijo que no")
        assertEquals(AccessLevel.READ_ONLY, AccessPolicy.level(snap(until = now - 1), now), "vencida")
        assertEquals(AccessLevel.READ_ONLY, AccessPolicy.level(snap(verified = now - 8 * day), now), "más de 7 días sin verificar")
        assertEquals(AccessLevel.READ_ONLY, AccessPolicy.level(snap(until = null), now))
        assertTrue(AccessPolicy.needsPaymentFix("in_grace")); assertFalse(AccessPolicy.needsPaymentFix("active"))
    }

    @Test fun cuadricula_nunca_recorta_y_crece_con_el_nivel() {
        assertEquals(1, Grid.columns(80f, 5), "al menos una columna")
        val cols = (1..5).map { Grid.columns(400f, it) }
        assertEquals(cols.sortedDescending(), cols, "más grande = menos columnas")
        assertEquals(2, Grid.columns(400f, 3), "(400 + 8) / (148 + 8) = 2.6 → 2 columnas")
        assertEquals(3, Grid.columns(400f, 1), "(400 + 8) / (96 + 8) = 3.9 → 3")
    }

    @Test fun sincronizacion_clasifica_y_espera() {
        assertEquals(ItemOutcome.DONE, SyncRules.outcome("applied"))
        assertEquals(ItemOutcome.DONE, SyncRules.outcome("unchanged"))
        assertEquals(ItemOutcome.RETRY, SyncRules.outcome("retry"))
        assertEquals(ItemOutcome.FAILED, SyncRules.outcome("rejected"))
        assertEquals(ItemOutcome.FAILED, SyncRules.outcome(null))
        assertEquals(30_000L, SyncRules.backoffMillis(0))
        assertEquals(60_000L, SyncRules.backoffMillis(1))
        assertEquals(6 * 3_600_000L, SyncRules.backoffMillis(50))
    }

    @Test fun horario_valida_igual_que_el_servidor() {
        val ok = DayHours(1, false, listOf(Interval("17:00", "21:00"), Interval("09:00", "14:00")))
        assertNull(Hours.dayError(ok))
        assertNull(Hours.dayError(DayHours(5, false, listOf(Interval("18:00", "24:00")))))
        assertNull(Hours.dayError(DayHours(7, true, emptyList())))
        assertEquals(HoursError.CLOSED_WITH_INTERVALS, Hours.dayError(DayHours(7, true, listOf(Interval("09:00", "10:00")))))
        assertEquals(HoursError.OVERLAP, Hours.dayError(DayHours(1, false, listOf(Interval("09:00", "12:00"), Interval("11:00", "14:00")))))
        assertEquals(HoursError.OPEN_AFTER_CLOSE, Hours.dayError(DayHours(1, false, listOf(Interval("14:00", "09:00")))))
        assertEquals(HoursError.FORMAT, Hours.dayError(DayHours(1, false, listOf(Interval("9:00", "14:00")))))
        assertFalse(Hours.isValid(listOf(DayHours(1, true, emptyList()), DayHours(1, true, emptyList()))), "día repetido")
    }

    @Test fun horario_abierto_o_cerrado_y_copiar() {
        val week = listOf(DayHours(1, false, listOf(Interval("09:00", "14:00"))), DayHours(7, true, emptyList()))
        assertTrue(Hours.isOpen(week, 1, 9 * 60)); assertFalse(Hours.isOpen(week, 1, 14 * 60), "a la hora de cierre ya cerró")
        assertFalse(Hours.isOpen(week, 7, 600)); assertFalse(Hours.isOpen(week, 3, 600), "día sin horario = cerrado")
        val copied = Hours.copy(week, 1, setOf(2, 3, 7))
        assertEquals(listOf(1, 2, 3, 7), copied.map { it.day })
        assertFalse(copied.first { it.day == 7 }.closed, "el domingo toma el horario del lunes")
    }

    @Test fun contraste_de_la_paleta() {
        assertEquals("#B3261E", Contrast.normalizeHex("b3261e"))
        assertNull(Contrast.parseHex("#12345"))
        assertEquals(21.0, Contrast.ratio(0xFFFFFF, 0x000000), 0.01)
        val (text, ok) = Contrast.bestTextOn(0xF5B700)
        assertEquals(0x000000, text); assertTrue(ok)
        assertTrue(Contrast.ratio(0x767676, 0xFFFFFF) >= 4.5, "#767676 es el gris más claro que pasa con texto blanco")
        assertTrue(Contrast.ratio(0x777777, 0xFFFFFF) < 4.5)
    }

    @Test fun existencias() {
        assertEquals(StockLevel.NOT_TRACKED, Stock.level(false, 5, 2))
        assertEquals(StockLevel.NOT_TRACKED, Stock.level(true, null, 2))
        assertEquals(StockLevel.OK, Stock.level(true, 10, 3))
        assertEquals(StockLevel.LOW, Stock.level(true, 3, 3), "en el umbral ya es bajo")
        assertEquals(StockLevel.OUT, Stock.level(true, 0, 3))
        assertEquals(StockLevel.OUT, Stock.level(true, -2, null), "negativo: se vendió sin existencias")
        assertEquals(StockLevel.OK, Stock.level(true, 1, null), "sin umbral nunca es bajo")
        assertEquals(5, Stock.adjustmentFor(15, 20))
        assertEquals(-17, Stock.adjustmentFor(17, 0))
        assertEquals(22, Stock.adjustmentFor(-2, 20), "corrige un negativo")
        assertNull(Stock.adjustmentFor(20, 20))
        assertEquals(1500, Stock.parseQuantity(" 1,500 "))
        assertNull(Stock.parseQuantity("-1")); assertNull(Stock.parseQuantity("100000")); assertNull(Stock.parseQuantity("x"))
    }
}
