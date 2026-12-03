package com.vendofacil.app.ui.sell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.core.AccessLevel
import com.vendofacil.app.core.BusinessDay
import com.vendofacil.app.core.DayHours
import com.vendofacil.app.core.Hours
import com.vendofacil.app.data.local.BusinessEntity
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.local.SettingsEntity
import com.vendofacil.app.data.repo.AccessRepository
import com.vendofacil.app.data.repo.BusinessRepository
import com.vendofacil.app.data.repo.CatalogRepository
import com.vendofacil.app.data.repo.SalesRepository
import com.vendofacil.app.data.repo.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

data class SellUi(
    val products: List<ProductEntity> = emptyList(),
    val unitsToday: Map<String, Long> = emptyMap(),
    val stocks: Map<String, Long> = emptyMap(),
    val totalTodayCents: Long = 0,
    val settings: SettingsEntity = SettingsEntity(),
    val business: BusinessEntity = BusinessEntity(),
    /** null = sin horario definido (no se muestra el estado). */
    val openNow: Boolean? = null,
    val readOnly: Boolean = false,
    val loaded: Boolean = false,
)

sealed interface SellEvent {
    data class Sold(val saleId: String, val productName: String) : SellEvent
    data object NeedsSubscription : SellEvent
    /** El producto está agotado: confirmar antes de vender (la existencia quedará negativa). */
    data class ConfirmOutOfStock(val product: ProductEntity) : SellEvent
}

private val minuteTicker = flow { while (true) { emit(System.currentTimeMillis()); delay(60_000) } }

/** Día comercial actual; se recalcula cada minuto para cruzar la hora de corte sin reiniciar. */
fun todayFlow(settings: SettingsRepository) = combine(settings.observe(), minuteTicker) { s, now ->
    s.cutoffMinutes to BusinessDay.epochDay(now, TimeZone.getDefault().getOffset(now) / 60_000, s.cutoffMinutes)
}.distinctUntilChanged()

/** ¿Abierto ahora según el horario y la zona horaria del negocio? (RF-NEG-18) */
fun openNow(week: List<DayHours>, timezone: String): Boolean? {
    if (week.isEmpty()) return null
    val now = runCatching { ZonedDateTime.now(ZoneId.of(timezone)) }.getOrElse { ZonedDateTime.now() }
    return Hours.isOpen(week, now.dayOfWeek.value, now.hour * 60 + now.minute)
}

@OptIn(ExperimentalCoroutinesApi::class)
class SellViewModel(
    private val catalog: CatalogRepository,
    private val sales: SalesRepository,
    settings: SettingsRepository,
    access: AccessRepository,
    private val business: BusinessRepository,
) : ViewModel() {
    private val _events = MutableSharedFlow<SellEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<SellEvent> = _events

    private val todaySales = todayFlow(settings).flatMapLatest { (cutoff, day) -> sales.observeRange(day, day, cutoff) }
    private val header = combine(business.observe(), minuteTicker) { b, _ -> b to openNow(business.decodeHours(b.hoursJson), b.timezone) }

    val ui: StateFlow<SellUi> = combine(
        combine(catalog.observeActive(), catalog.observeStocks(), ::Pair),
        todaySales, settings.observe(), access.observeLevel(), header,
    ) { (products, stocks), rows, s, level, (b, open) ->
        val valid = rows.filter { !it.voided }
        SellUi(
            products = products,
            unitsToday = valid.groupBy { it.productId }.mapValues { (_, v) -> v.sumOf { it.quantity.toLong() } },
            stocks = stocks,
            totalTodayCents = valid.sumOf { it.quantity * it.unitPriceCents },
            settings = s, business = b, openNow = open,
            readOnly = level == AccessLevel.READ_ONLY,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SellUi())

    private val lastTap = HashMap<String, Long>()

    /** Un toque = una venta (RF-VEN-02); se ignoran los rebotes del táctil (RF-VEN-08). */
    fun sell(p: ProductEntity) {
        val now = System.currentTimeMillis()
        if (now - (lastTap[p.id] ?: 0L) < DEBOUNCE_MS) return
        lastTap[p.id] = now
        if (ui.value.readOnly) { _events.tryEmit(SellEvent.NeedsSubscription); return }   // RF-SUS-13
        if (p.trackStock && (ui.value.stocks[p.id] ?: 0L) <= 0L) { _events.tryEmit(SellEvent.ConfirmOutOfStock(p)); return }
        record(p)
    }

    /** El usuario confirmó vender un producto agotado. */
    fun sellAnyway(p: ProductEntity) = record(p)

    private fun record(p: ProductEntity) {
        viewModelScope.launch {
            val id = sales.sell(p)
            _events.emit(SellEvent.Sold(id, p.name))
        }
    }

    /** "Deshacer" (RF-VEN-07): anula la venta recién registrada; la existencia se recupera sola. */
    fun undo(saleId: String) { viewModelScope.launch { sales.void(saleId) } }

    companion object { const val DEBOUNCE_MS = 400L }
}
