package com.vendofacil.app.ui.subscription

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.local.AccessEntity
import com.vendofacil.app.data.remote.PriceDto
import com.vendofacil.app.data.repo.AccessRepository
import com.vendofacil.app.data.repo.BillingRepository
import com.vendofacil.app.ui.code
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SubscriptionUi(
    val price: PriceDto? = null,
    val loadingPrice: Boolean = true,
    val working: Boolean = false,
    val error: String? = null,
    val refreshed: Boolean = false,
)

/** Suscripción con Stripe: Checkout para suscribirse y el portal para cambiar tarjeta o cancelar. */
class SubscriptionViewModel(private val billing: BillingRepository, access: AccessRepository) : ViewModel() {
    private val _ui = MutableStateFlow(SubscriptionUi())
    val ui: StateFlow<SubscriptionUi> = _ui
    val status: StateFlow<AccessEntity?> = access.observe().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _open = MutableSharedFlow<String>(extraBufferCapacity = 1)
    /** Direcciones de Stripe que la pantalla abre en el navegador. */
    val open: SharedFlow<String> = _open

    init {
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(price = billing.price(), loadingPrice = false) }
            catch (e: Exception) { _ui.value.copy(loadingPrice = false, error = e.code()) }
        }
    }

    private fun go(block: suspend () -> String) {
        if (_ui.value.working) return
        _ui.value = _ui.value.copy(working = true, error = null)
        viewModelScope.launch {
            try { _open.emit(block()); _ui.value = _ui.value.copy(working = false) }
            catch (e: Exception) { _ui.value = _ui.value.copy(working = false, error = e.code()) }
        }
    }

    fun subscribe() = go { billing.checkoutUrl() }
    fun manage() = go { billing.portalUrl() }

    /** Al volver del navegador: Stripe ya avisó al servidor (o lo consultamos) y se actualiza el acceso. */
    fun refresh() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(working = true)
            runCatching { billing.refresh() }
            _ui.value = _ui.value.copy(working = false, refreshed = true)
        }
    }
}
