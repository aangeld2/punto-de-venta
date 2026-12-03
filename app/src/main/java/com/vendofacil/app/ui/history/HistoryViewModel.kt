package com.vendofacil.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.local.SaleRow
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
import kotlinx.coroutines.launch

data class HistoryUi(val day: Long = 0, val today: Long = 0, val rows: List<SaleRow> = emptyList(), val totalCents: Long = 0, val loaded: Boolean = false)

/** Historial de ventas por día comercial, con anulación. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(private val sales: SalesRepository, settings: SettingsRepository) : ViewModel() {
    private val offset = MutableStateFlow(0L)   // días hacia atrás desde hoy
    val ui: StateFlow<HistoryUi> = combine(todayFlow(settings), offset) { (cutoff, today), off -> Triple(cutoff, today, today - off) }
        .flatMapLatest { (cutoff, today, day) ->
            sales.observeRange(day, day, cutoff).map { rows ->
                HistoryUi(day, today, rows, rows.filter { !it.voided }.sumOf { it.quantity * it.unitPriceCents }, true)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi())

    fun previous() { offset.value += 1 }
    fun next() { if (offset.value > 0) offset.value -= 1 }
    fun void(id: String) { viewModelScope.launch { sales.void(id) } }
}
