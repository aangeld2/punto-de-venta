package com.vendofacil.app.ui.clients

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.R
import com.vendofacil.app.data.remote.ClientDetailDto
import com.vendofacil.app.data.remote.ClientRowDto
import com.vendofacil.app.data.remote.PlanDto
import com.vendofacil.app.data.repo.OwnerRepository
import com.vendofacil.app.data.repo.RefreshBus
import com.vendofacil.app.ui.code
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

data class ClientsUi(val query: String = "", val items: List<ClientRowDto> = emptyList(), val loading: Boolean = true, val error: String? = null, val joinCode: String? = null)

/** Clientes del negocio con su membresía vigente y sus puntos. */
@OptIn(FlowPreview::class)
class ClientsViewModel(private val owner: OwnerRepository) : ViewModel() {
    private val _ui = MutableStateFlow(ClientsUi())
    val ui: StateFlow<ClientsUi> = _ui
    private val query = MutableStateFlow("")

    init {
        viewModelScope.launch { query.debounce(300).collect { load() } }
        viewModelScope.launch { runCatching { owner.bookingSettings().joinCode }.onSuccess { c -> _ui.value = _ui.value.copy(joinCode = c) } }
        viewModelScope.launch { RefreshBus.events.collect { load(silent = true) } }
    }

    fun setQuery(q: String) { _ui.value = _ui.value.copy(query = q); query.value = q }

    fun load(silent: Boolean = false) {
        if (!silent) _ui.value = _ui.value.copy(loading = true, error = null)
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(items = owner.clients(_ui.value.query.takeIf { it.isNotBlank() }), loading = false, error = null) }
            catch (e: Exception) { _ui.value.copy(loading = false, error = if (silent) _ui.value.error else e.code()) }
        }
    }
}

data class ClientDetailUi(
    val detail: ClientDetailDto? = null,
    val plans: List<PlanDto> = emptyList(),
    val loading: Boolean = true,
    val working: Boolean = false,
    val error: String? = null,
    val message: Int? = null,
)

/** Ficha del cliente: membresía (asignar, renovar, cancelar), visitas, puntos y notas. */
class ClientDetailViewModel(private val owner: OwnerRepository) : ViewModel() {
    private val _ui = MutableStateFlow(ClientDetailUi())
    val ui: StateFlow<ClientDetailUi> = _ui
    private var id: String? = null

    fun load(clientId: String) {
        if (id == clientId && _ui.value.detail != null) return
        id = clientId
        refresh()
        viewModelScope.launch { runCatching { owner.plans().filter { it.active } }.onSuccess { p -> _ui.value = _ui.value.copy(plans = p) } }
    }

    fun refresh() {
        val c = id ?: return
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(detail = owner.client(c), loading = false, error = null) }
            catch (e: Exception) { _ui.value.copy(loading = false, error = e.code()) }
        }
    }

    private fun act(message: Int, block: suspend (String) -> Unit) {
        val c = id ?: return
        _ui.value = _ui.value.copy(working = true, error = null)
        viewModelScope.launch {
            try { block(c); _ui.value = _ui.value.copy(working = false, message = message); refresh() }
            catch (e: Exception) { _ui.value = _ui.value.copy(working = false, error = e.code()) }
        }
    }

    fun assign(planId: String) = act(R.string.client_membership_assigned) { owner.assignMembership(it, planId) }
    fun cancelMembership(membershipId: String) = act(R.string.client_membership_cancelled) { owner.cancelMembership(membershipId) }
    fun recordVisit() = act(R.string.client_visit_recorded) { owner.recordVisit(it, null) }
    fun redeem(points: Int, note: String) = act(R.string.client_points_redeemed) { owner.adjustPoints(it, -points, note.takeIf { n -> n.isNotBlank() }) }
    fun addPoints(points: Int, note: String) = act(R.string.client_points_added) { owner.adjustPoints(it, points, note.takeIf { n -> n.isNotBlank() }) }
    fun saveNotes(notes: String) = act(R.string.client_notes_saved) { owner.saveNotes(it, notes) }
    fun consumeMessage() { _ui.value = _ui.value.copy(message = null, error = null) }
}
