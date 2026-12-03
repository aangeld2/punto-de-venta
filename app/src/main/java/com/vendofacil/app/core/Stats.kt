package com.vendofacil.app.core

data class SaleFact(
    val productId: String,
    val quantity: Int,
    val unitPriceCents: Long,
    val unitCostCents: Long?,
    val epochDay: Long,
    val voided: Boolean,
)

data class DayTotal(val epochDay: Long, val salesCents: Long, val profitCents: Long)
data class ProductRank(val productId: String, val units: Long, val amountCents: Long)

data class StatsSummary(
    val totalCents: Long,
    val profitCents: Long,
    val salesCount: Int,
    val units: Long,
    /** Hay ventas de productos sin costo: la ganancia es estimada (RF-EST-06). */
    val profitIsEstimated: Boolean,
    val daily: List<DayTotal>,
    val ranking: List<ProductRank>,
) {
    val isEmpty: Boolean get() = salesCount == 0
}

/** Cálculo de estadísticas (RF-EST-01/04/05/07/08). Excluye anuladas y ventas fuera del rango. */
object Stats {
    fun summarize(facts: List<SaleFact>, range: DayRange, rankingLimit: Int = 10): StatsSummary {
        val valid = facts.filter { !it.voided && it.epochDay in range.from..range.to }
        var total = 0L; var profit = 0L; var units = 0L; var estimated = false
        val perDay = HashMap<Long, LongArray>()
        val perProduct = HashMap<String, LongArray>()
        for (f in valid) {
            val amount = f.quantity * f.unitPriceCents
            val gain = f.quantity * (f.unitPriceCents - (f.unitCostCents ?: 0L))
            if (f.unitCostCents == null) estimated = true
            total += amount; profit += gain; units += f.quantity
            perDay.getOrPut(f.epochDay) { LongArray(2) }.also { it[0] += amount; it[1] += gain }
            perProduct.getOrPut(f.productId) { LongArray(2) }.also { it[0] += f.quantity; it[1] += amount }
        }
        // Desglose diario con todos los días del rango (los días sin ventas en cero) para la gráfica.
        val daily = (range.from..range.to).map { d ->
            val v = perDay[d]
            DayTotal(d, v?.get(0) ?: 0L, v?.get(1) ?: 0L)
        }
        val ranking = perProduct.entries
            .map { ProductRank(it.key, it.value[0], it.value[1]) }
            .sortedWith(compareByDescending<ProductRank> { it.units }.thenByDescending { it.amountCents })
            .take(rankingLimit)
        return StatsSummary(total, profit, valid.size, units, estimated, daily, ranking)
    }
}
