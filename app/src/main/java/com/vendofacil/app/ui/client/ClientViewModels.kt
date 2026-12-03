package com.vendofacil.app.ui.client

import androidx.compose.ui.semantics.selected
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.remote.AppointmentDto
import com.vendofacil.app.data.remote.BusinessCard
import com.vendofacil.app.data.remote.ClientHomeDto
import com.vendofacil.app.data.remote.ServiceDto
import com.vendofacil.app.data.remote.SlotDto
import com.vendofacil.app.data.remote.StaffDto
import com.vendofacil.app.data.repo.ClientRepository
import com.vendofacil.app.data.repo.RefreshBus
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.code
import java.time.LocalDate
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ClientUi(
    val businesses: List<BusinessCard> = emptyList(),
    val selected: BusinessCard? = null,
    val home: ClientHomeDto? = null,
    val logo: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val message: String? = null,
    /** Ya se consultó la lista de negocios al menos una vez. */
    val checked: Boolean = false,
)

/** Estado compartido de la app del cliente: sus negocios, el negocio elegido y su inicio. */
class ClientViewModel(private val client: ClientRepository) : ViewModel() {
    private val _ui = MutableStateFlow(ClientUi())
    val ui: StateFlow<ClientUi> = _ui

    init {
        viewModelScope.launch {
            val stored = client.observeSelectedCard().first()
            if (stored != null) _ui.value = _ui.value.copy(selected = stored)
            load()
        }
        viewModelScope.launch { RefreshBus.events.collect { refreshHome(silent = true) } }
    }

    fun load() {
        _ui.value = _ui.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val list = client.myBusinesses()
                val keep = _ui.value.selected?.let { s -> list.firstOrNull { it.id == s.id } } ?: list.firstOrNull()
                _ui.value = _ui.value.copy(businesses = list, selected = keep, checked = true)
                client.select(keep)
                if (keep != null) refreshHome() else _ui.value = _ui.value.copy(home = null, loading = false)
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(loading = false, error = e.code(), checked = true)
            }
        }
    }

    fun select(card: BusinessCard) {
        _ui.value = _ui.value.copy(selected = card, home = null, logo = null)
        viewModelScope.launch { client.select(card); refreshHome() }
    }

    /** Recién unido desde el directorio. */
    fun joined(card: BusinessCard) {
        _ui.value = _ui.value.copy(selected = card, home = null, logo = null)
        viewModelScope.launch { client.select(card); load() }
    }

    suspend fun refreshHome(silent: Boolean = false) {
        val id = _ui.value.selected?.id ?: return
        if (!silent) _ui.value = _ui.value.copy(loading = true, error = null)
        try {
            val home = client.home(id)
            val card = home.business.copy(points = home.points, membership = home.membership, isMember = true)
            _ui.value = _ui.value.copy(home = home, selected = card, loading = false, error = null)
            client.select(card)
            _ui.value = _ui.value.copy(logo = client.logoFile(card))
        } catch (e: Exception) {
            _ui.value = _ui.value.copy(loading = false, error = if (silent) _ui.value.error else e.code())
        }
    }

    fun reloadHome() { viewModelScope.launch { refreshHome() } }

    fun cancel(appointmentId: String) {
        viewModelScope.launch {
            try { client.cancel(appointmentId); refreshHome(silent = true) }
            catch (e: Exception) { _ui.value = _ui.value.copy(message = e.code()) }
        }
    }

    fun leave(businessId: String) {
        viewModelScope.launch {
            try {
                client.archive(businessId)
                if (_ui.value.selected?.id == businessId) { client.select(null); _ui.value = _ui.value.copy(selected = null, home = null) }
                load()
            } catch (e: Exception) { _ui.value = _ui.value.copy(message = e.code()) }
        }
    }

    fun consumeMessage() { _ui.value = _ui.value.copy(message = null) }
}

data class DirectoryUi(
    val query: String = "",
    val results: List<BusinessCard> = emptyList(),
    val loading: Boolean = false,
    val code: String = "",
    val found: BusinessCard? = null,
    val joining: Boolean = false,
    val error: String? = null,
    val joined: BusinessCard? = null,
)

/** Catálogo de negocios: buscar en el directorio o entrar con el código que da el negocio. */
@OptIn(FlowPreview::class)
class DirectoryViewModel(private val client: ClientRepository) : ViewModel() {
    private val _ui = MutableStateFlow(DirectoryUi())
    val ui: StateFlow<DirectoryUi> = _ui
    private val query = MutableStateFlow("")

    init { viewModelScope.launch { query.debounce(300).collect { search(it) } } }

    fun setQuery(q: String) { _ui.value = _ui.value.copy(query = q); query.value = q }
    fun setCode(c: String) { _ui.value = _ui.value.copy(code = c.uppercase().filter { it.isLetterOrDigit() }.take(6), error = null, found = null) }

    private suspend fun search(q: String) {
        _ui.value = _ui.value.copy(loading = true)
        _ui.value = try { _ui.value.copy(results = client.search(q), loading = false, error = null) }
        catch (e: Exception) { _ui.value.copy(loading = false, error = e.code()) }
    }

    fun findCode() {
        val c = _ui.value.code
        if (c.length < 6) return
        _ui.value = _ui.value.copy(joining = true, error = null)
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(found = client.findByCode(c), joining = false) }
            catch (e: Exception) { _ui.value.copy(joining = false, error = e.code()) }
        }
    }

    fun join(card: BusinessCard, withCode: Boolean) {
        _ui.value = _ui.value.copy(joining = true, error = null)
        viewModelScope.launch {
            _ui.value = try {
                val joined = client.join(card.id, if (withCode) _ui.value.code else null)
                _ui.value.copy(joining = false, joined = joined)
            } catch (e: Exception) { _ui.value.copy(joining = false, error = e.code()) }
        }
    }

    fun consumeJoined() { _ui.value = _ui.value.copy(joined = null, found = null, code = "") }
}

data class BookUi(
    val home: ClientHomeDto? = null,
    val serviceId: String? = null,
    val staffId: String? = null,
    val date: LocalDate = LocalDate.now(),
    val slots: List<SlotDto> = emptyList(),
    val slot: SlotDto? = null,
    val note: String = "",
    val loading: Boolean = true,
    val loadingSlots: Boolean = false,
    val booking: Boolean = false,
    val error: String? = null,
    val booked: AppointmentDto? = null,
) {
    val timezone: String get() = home?.business?.timezone ?: "America/Mexico_City"
    val service: ServiceDto? get() = home?.services?.firstOrNull { it.id == serviceId }
    /** Profesionales que dan el servicio elegido. */
    val staffForService: List<StaffDto> get() = home?.staff.orEmpty().filter { s -> serviceId == null || s.serviceIds.isNullOrEmpty() || serviceId in s.serviceIds }
}

/** Reservar: servicio → profesional (opcional) → día → horario libre. Los horarios salen del servidor en vivo. */
class BookViewModel(private val client: ClientRepository) : ViewModel() {
    private val _ui = MutableStateFlow(BookUi())
    val ui: StateFlow<BookUi> = _ui
    private var businessId: String? = null

    fun start(businessId: String, serviceId: String?) {
        if (this.businessId == businessId) return
        this.businessId = businessId
        viewModelScope.launch {
            _ui.value = try {
                val home = client.home(businessId)
                val first = serviceId ?: home.services.singleOrNull()?.id
                BookUi(home = home, date = Fmt.today(home.business.timezone), serviceId = first, loading = false)
            } catch (e: Exception) { BookUi(loading = false, error = e.code()) }
            if (_ui.value.serviceId != null) loadSlots()
        }
    }

    fun setService(id: String) {
        val keepStaff = _ui.value.staffId?.takeIf { s -> _ui.value.home?.staff?.firstOrNull { it.id == s }?.let { it.serviceIds.isNullOrEmpty() || id in it.serviceIds!! } == true }
        _ui.value = _ui.value.copy(serviceId = id, staffId = keepStaff, slot = null); loadSlots()
    }
    fun setStaff(id: String?) { _ui.value = _ui.value.copy(staffId = id, slot = null); loadSlots() }
    fun setDate(d: LocalDate) { _ui.value = _ui.value.copy(date = d, slot = null); loadSlots() }
    fun setSlot(s: SlotDto) { _ui.value = _ui.value.copy(slot = s) }
    fun setNote(n: String) { _ui.value = _ui.value.copy(note = n.take(200)) }

    fun loadSlots() {
        val b = businessId ?: return
        val service = _ui.value.serviceId ?: return
        _ui.value = _ui.value.copy(loadingSlots = true, error = null)
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(slots = client.slots(b, service, _ui.value.date, _ui.value.staffId), loadingSlots = false) }
            catch (e: Exception) { _ui.value.copy(loadingSlots = false, slots = emptyList(), error = e.code()) }
        }
    }

    fun book() {
        val b = businessId ?: return
        val s = _ui.value
        val service = s.serviceId ?: return; val slot = s.slot ?: return
        _ui.value = s.copy(booking = true, error = null)
        viewModelScope.launch {
            _ui.value = try {
                _ui.value.copy(booking = false, booked = client.book(b, service, slot.startsAt, s.staffId, s.note))
            } catch (e: Exception) { _ui.value.copy(booking = false, error = e.code(), slot = null) }
            if (_ui.value.error == "slot_taken") loadSlots()
        }
    }
}
