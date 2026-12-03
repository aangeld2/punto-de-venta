package com.vendofacil.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.core.BusinessDay
import com.vendofacil.app.core.DateRanges
import com.vendofacil.app.core.DayRange
import com.vendofacil.app.core.QuickRange
import com.vendofacil.app.core.SaleFact
import com.vendofacil.app.core.Stats
import com.vendofacil.app.core.StatsSummary
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.repo.CatalogRepository
import com.vendofacil.app.data.repo.SalesRepository
import com.vendofacil.app.data.repo.SettingsRepository
import com.vendofacil.app.ui.sell.todayFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Filtro elegido: uno rápido o un rango personalizado. */
data class Selection(val quick: QuickRange? = QuickRange.TODAY, val custom: DayRange? = null)

data class StatsUi(val selection: Selection = Selection(), val range: DayRange? = null, val summary: StatsSummary? = null, val products: Map<String, ProductEntity> = emptyMap())

/** Estadísticas calculadas con los datos del teléfono y actualizadas al vender o anular. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(private val sales: SalesRepository, settings: SettingsRepository, catalog: CatalogRepository) : ViewModel() {
    private val selection = MutableStateFlow(Selection())

    val ui: StateFlow<StatsUi> = combine(todayFlow(settings), selection) { (cutoff, today), sel ->
        Triple(cutoff, sel, sel.custom ?: DateRanges.of(sel.quick ?: QuickRange.TODAY, today))
    }.flatMapLatest { (cutoff, sel, range) ->
        combine(sales.observeRange(range.from, range.to, cutoff), catalog.observeAllById()) { rows, products ->
            val facts = rows.map {
                SaleFact(it.productId, it.quantity, it.unitPriceCents, it.unitCostCents,
                    BusinessDay.epochDay(it.soldAt, it.tzOffsetMinutes, cutoff), it.voided)
            }
            StatsUi(sel, range, Stats.summarize(facts, range), products)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUi())

    fun quick(q: QuickRange) { selection.value = Selection(quick = q) }
    fun custom(fromEpochDay: Long, toEpochDay: Long) { selection.value = Selection(quick = null, custom = DateRanges.custom(fromEpochDay, toEpochDay)) }
}
