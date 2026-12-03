package com.vendofacil.app.core

/**
 * Tamaño de los botones de producto (RF-CFG-01..03): cinco niveles. La cuadrícula se recalcula con el
 * ancho disponible para que los botones nunca se recorten (columnas enteras, mínimo 1).
 */
object Grid {
    const val MIN_LEVEL = 1
    const val MAX_LEVEL = 5
    const val DEFAULT_LEVEL = 3
    private val MIN_CELL_DP = intArrayOf(96, 120, 148, 184, 240)

    fun minCellDp(level: Int): Int = MIN_CELL_DP[level.coerceIn(MIN_LEVEL, MAX_LEVEL) - 1]

    fun columns(availableWidthDp: Float, level: Int, spacingDp: Float = 8f): Int {
        val min = minCellDp(level)
        return maxOf(1, ((availableWidthDp + spacingDp) / (min + spacingDp)).toInt())
    }
}
