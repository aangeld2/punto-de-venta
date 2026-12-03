package com.vendofacil.app.core

enum class StockLevel { NOT_TRACKED, OK, LOW, OUT }

/**
 * Existencias: registro de movimientos de solo agregar. Existencia actual = suma de movimientos − unidades
 * vendidas no anuladas, así varios teléfonos que venden sin conexión nunca se pisan al sincronizar.
 * "Fijar existencias en N" se guarda como un ajuste por la diferencia con lo que hay ahora.
 */
object Stock {
    const val MAX = 99_999

    fun level(trackStock: Boolean, stock: Long?, lowThreshold: Int?): StockLevel = when {
        !trackStock || stock == null -> StockLevel.NOT_TRACKED
        stock <= 0 -> StockLevel.OUT
        lowThreshold != null && stock <= lowThreshold -> StockLevel.LOW
        else -> StockLevel.OK
    }

    /** Movimiento necesario para que la existencia pase de [current] a [desired]; null si no cambia. */
    fun adjustmentFor(current: Long, desired: Long): Int? {
        val d = desired - current
        return if (d == 0L || d !in -MAX.toLong()..MAX.toLong()) null else d.toInt()
    }

    /** Cantidad escrita por el usuario (0..99,999); null si no es válida. */
    fun parseQuantity(raw: String): Int? = raw.trim().replace(",", "").toIntOrNull()?.takeIf { it in 0..MAX }
}
