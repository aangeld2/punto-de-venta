package com.vendofacil.app.ui.products

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.R
import com.vendofacil.app.core.Field
import com.vendofacil.app.core.Money
import com.vendofacil.app.core.ProductRules
import com.vendofacil.app.core.Reason
import com.vendofacil.app.core.Stock
import com.vendofacil.app.data.images.CropRect
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.repo.CatalogRepository
import com.vendofacil.app.data.repo.ExportRepository
import com.vendofacil.app.data.repo.ProductDraft
import com.vendofacil.app.data.repo.SaveResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class KindFilter { ALL, PRODUCTS, SERVICES }

data class ProductsUi(val products: List<ProductEntity>? = null, val stocks: Map<String, Long> = emptyMap(), val filter: KindFilter = KindFilter.ALL, val total: Int = 0)

class ProductsViewModel(private val catalog: CatalogRepository, private val export: ExportRepository) : ViewModel() {
    private val filter = MutableStateFlow(KindFilter.ALL)
    private val _share = MutableSharedFlow<Intent>(extraBufferCapacity = 1)
    /** Intents para compartir la lista de precios (RF-NEG-13). */
    val share: SharedFlow<Intent> = _share

    val ui: StateFlow<ProductsUi> = combine(catalog.observeActive(), catalog.observeStocks(), filter) { list, stocks, f ->
        // RF-NEG-12: filtrar por productos o servicios.
        val shown = when (f) { KindFilter.ALL -> list; KindFilter.PRODUCTS -> list.filter { it.kind != "service" }; KindFilter.SERVICES -> list.filter { it.kind == "service" } }
        ProductsUi(shown, stocks, f, list.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductsUi())

    fun setFilter(f: KindFilter) { filter.value = f }
    fun restock(productId: String, quantity: Int) { viewModelScope.launch { catalog.restock(productId, quantity) } }
    fun sharePriceList(asImage: Boolean) {
        viewModelScope.launch { _share.emit(if (asImage) export.priceListImage() else export.priceListText()) }
    }
}

data class EditUi(
    val id: String? = null,
    val name: String = "",
    val price: String = "",
    val cost: String = "",
    val kind: String = "product",
    val description: String = "",
    val currentPhoto: String? = null,
    val newPhoto: Uri? = null,
    val crop: CropRect? = null,
    val removePhoto: Boolean = false,
    val trackStock: Boolean = false,
    val currentStock: Long? = null,
    val stock: String = "",
    val lowThreshold: String = "",
    /** Servicios agendables: duración en minutos (vacío = no se puede reservar). */
    val duration: String = "",
    val durationError: Int? = null,
    val nameError: Int? = null,
    val priceError: Int? = null,
    val costError: Int? = null,
    val descriptionError: Int? = null,
    val stockError: Int? = null,
    val message: Int? = null,
    val saving: Boolean = false,
    val done: Boolean = false,
)

class ProductEditViewModel(private val catalog: CatalogRepository) : ViewModel() {
    private val _ui = MutableStateFlow(EditUi())
    val ui: StateFlow<EditUi> = _ui
    private var loadedId: String? = "\u0000"

    fun load(id: String?) {
        if (loadedId == id) return
        loadedId = id
        if (id == null) { _ui.value = EditUi(); return }
        viewModelScope.launch {
            val p = catalog.get(id) ?: return@launch
            val stock = if (p.trackStock) catalog.stockOf(id) else null
            _ui.value = EditUi(id = p.id, name = p.name, price = Money.toInput(p.priceCents), cost = Money.toInput(p.costCents),
                kind = p.kind, description = p.description.orEmpty(), currentPhoto = p.photoLocalPath,
                trackStock = p.trackStock, currentStock = stock, stock = stock?.toString().orEmpty(),
                lowThreshold = p.lowStockThreshold?.toString().orEmpty(), duration = p.durationMinutes?.toString().orEmpty())
        }
    }

    fun update(f: (EditUi) -> EditUi) { _ui.value = f(_ui.value).copy(message = null) }
    fun setPhoto(uri: Uri, crop: CropRect?) = update { it.copy(newPhoto = uri, crop = crop, removePhoto = false) }
    fun removePhoto() = update { it.copy(newPhoto = null, crop = null, removePhoto = true) }

    /** Validación con mensajes claros (RF-PRO-07/08/09) y guardado inmediato en Room (RF-PRO-20). */
    fun save() {
        val s = _ui.value
        val name = ProductRules.name(s.name)
        val price = ProductRules.price(s.price)
        val cost = ProductRules.cost(s.cost)
        val desc = ProductRules.description(s.description)
        val stock = if (s.trackStock && s.stock.isNotBlank()) Stock.parseQuantity(s.stock) else null
        val threshold = if (s.trackStock && s.lowThreshold.isNotBlank()) Stock.parseQuantity(s.lowThreshold) else null
        val duration = if (s.kind == "service" && s.duration.isNotBlank()) s.duration.trim().toIntOrNull()?.takeIf { it in 5..480 } else null
        val durationBad = s.kind == "service" && s.duration.isNotBlank() && duration == null
        val stockBad = s.trackStock && ((s.stock.isNotBlank() && stock == null) || (s.lowThreshold.isNotBlank() && threshold == null) ||
            (s.stock.isBlank() && s.currentStock == null))
        _ui.value = s.copy(
            nameError = (name as? Field.Error)?.let { if (it.reason == Reason.EMPTY) R.string.err_name_empty else R.string.err_name_long },
            priceError = (price as? Field.Error)?.let {
                when (it.reason) {
                    Reason.EMPTY -> R.string.err_price_empty; Reason.ZERO -> R.string.err_price_zero
                    Reason.TOO_HIGH -> R.string.err_price_high; else -> R.string.err_price_invalid
                }
            },
            costError = (cost as? Field.Error)?.let { if (it.reason == Reason.TOO_HIGH) R.string.err_cost_high else R.string.err_cost_invalid },
            descriptionError = (desc as? Field.Error)?.let { R.string.err_description_long },
            stockError = if (stockBad) R.string.err_stock_invalid else null,
            durationError = if (durationBad) R.string.err_duration_invalid else null,
        )
        if (name !is Field.Ok || price !is Field.Ok || cost !is Field.Ok || desc !is Field.Ok || stockBad || durationBad) return
        _ui.value = _ui.value.copy(saving = true)
        viewModelScope.launch {
            val draft = ProductDraft(s.id, name.value, price.value, cost.value, s.kind, desc.value,
                trackStock = s.trackStock, lowStockThreshold = threshold, desiredStock = stock?.toLong(), durationMinutes = duration)
            val r = runCatching { catalog.save(draft, s.newPhoto, s.removePhoto, s.crop) }
            _ui.value = when (r.getOrNull()) {
                is SaveResult.Saved -> _ui.value.copy(saving = false, done = true)
                SaveResult.LimitReached -> _ui.value.copy(saving = false, message = R.string.err_limit_reached)
                null -> _ui.value.copy(saving = false, message = R.string.err_photo_failed)
            }
        }
    }

    fun delete() {
        val id = _ui.value.id ?: return
        viewModelScope.launch { catalog.delete(id); _ui.value = _ui.value.copy(done = true) }
    }
}
