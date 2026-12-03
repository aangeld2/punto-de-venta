package com.vendofacil.app.ui.promotions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.remote.PromotionDto
import com.vendofacil.app.data.repo.OwnerRepository
import com.vendofacil.app.ui.code
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PromotionsUi(
    val items: List<PromotionDto> = emptyList(),
    val loading: Boolean = true,
    val sending: Boolean = false,
    val error: String? = null,
    /** Cuántos clientes recibieron la última promoción enviada. */
    val sentTo: Int? = null,
)

/** Promociones enviadas como notificación push a los clientes del negocio. */
class PromotionsViewModel(private val owner: OwnerRepository) : ViewModel() {
    private val _ui = MutableStateFlow(PromotionsUi())
    val ui: StateFlow<PromotionsUi> = _ui

    init { load() }

    fun load() {
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(items = owner.promotions(), loading = false, error = null) }
            catch (e: Exception) { _ui.value.copy(loading = false, error = e.code()) }
        }
    }

    fun send(title: String, body: String) {
        if (title.isBlank() || body.isBlank()) return
        _ui.value = _ui.value.copy(sending = true, error = null)
        viewModelScope.launch {
            _ui.value = try {
                val n = owner.sendPromotion(title, body)
                _ui.value.copy(sending = false, sentTo = n)
            } catch (e: Exception) { _ui.value.copy(sending = false, error = e.code()) }
            load()
        }
    }

    fun consume() { _ui.value = _ui.value.copy(sentTo = null, error = null) }
}
