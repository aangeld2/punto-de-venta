package com.vendofacil.app.core

/**
 * Día comercial (RF-EST-15, RF-CFG-08): la fecha local de la venta (con el desfase de zona de ESA venta)
 * menos la hora de corte. Una venta a la 01:00 con corte a las 04:00 cuenta para el día anterior.
 * La consulta SQL de Room usa la misma fórmula: ((sold_at / 60000) + tz_offset_minutes - corte) / 1440.
 */
object BusinessDay {
    fun epochDay(soldAtMillis: Long, tzOffsetMinutes: Int, cutoffMinutes: Int): Long =
        Math.floorDiv(Math.floorDiv(soldAtMillis, 60_000L) + tzOffsetMinutes - cutoffMinutes, 1440L)
}
