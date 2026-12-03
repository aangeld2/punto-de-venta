package com.vendofacil.app.ui.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.remote.AppointmentDto
import com.vendofacil.app.data.remote.ClientRowDto
import com.vendofacil.app.data.remote.SlotDto
import com.vendofacil.app.data.remote.StaffDto
import com.vendofacil.app.data.repo.BusinessRepository
import com.vendofacil.app.data.repo.CatalogRepository
import com.vendofacil.app.data.repo.OwnerRepository
import com.vendofacil.app.data.repo.RefreshBus
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.code
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Aviso interno: se agendó una cita para esta fecha y hora (ISO). */
internal const val BOOKED = "booked:"

data class AgendaUi(
    val day: LocalDate = LocalDate.now(),
    /** Citas de la semana del día elegido (lunes a domingo). */
    val week: List<AppointmentDto> = emptyList(),
    val timezone: String = "America/Mexico_City",
    val loading: Boolean = true,
    val error: String? = null,
    val message: String? = null,
) {
    val weekStart: LocalDate get() = day.with(DayOfWeek.MONDAY)
    fun on(date: LocalDate): List<AppointmentDto> = week.filter { Fmt.at(it.startsAt, timezone).toLocalDate() == date }
}

/** Agenda del dueño: citas por día, en vivo (se recarga cada 15 s, al volver a la pantalla, al agendar y al llegar un aviso). */
class AgendaViewModel(private val owner: OwnerRepository, business: BusinessRepository) : ViewModel() {
    private val _ui = MutableStateFlow(AgendaUi())
    val ui: StateFlow<AgendaUi> = _ui

    init {
        viewModelScope.launch {
            val tz = business.observe().first().timezone
            _ui.value = _ui.value.copy(timezone = tz, day = Fmt.today(tz))
            refresh()
        }
        viewModelScope.launch {
            RefreshBus.events.collect { kind ->
                // Cita recién agendada: la agenda salta a su día y la muestra de inmediato.
                if (kind.startsWith(BOOKED)) runCatching { Fmt.at(kind.removePrefix(BOOKED), _ui.value.timezone).toLocalDate() }
                    .getOrNull()?.let { _ui.value = _ui.value.copy(day = it) }
                refresh(silent = true)
            }
        }
    }

    fun select(day: LocalDate) {
        val sameWeek = day.with(DayOfWeek.MONDAY) == _ui.value.weekStart
        _ui.value = _ui.value.copy(day = day)
        if (!sameWeek) viewModelScope.launch { refresh() }
    }

    fun today() = select(Fmt.today(_ui.value.timezone))
    fun shiftWeek(weeks: Long) = select(_ui.value.day.plusWeeks(weeks))

    suspend fun refresh(silent: Boolean = false) {
        if (!silent) _ui.value = _ui.value.copy(loading = true, error = null)
        val start = _ui.value.weekStart
        _ui.value = try {
            _ui.value.copy(week = owner.agenda(start, start.plusDays(6)), loading = false, error = null)
        } catch (e: Exception) {
            if (silent) _ui.value.copy(loading = false) else _ui.value.copy(loading = false, error = e.code())
        }
    }

    fun reload() { viewModelScope.launch { refresh() } }

    fun setStatus(id: String, status: String) {
        viewModelScope.launch {
            try {
                val updated = owner.setStatus(id, status)
                _ui.value = _ui.value.copy(week = _ui.value.week.map { if (it.id == id) updated else it })
            } catch (e: Exception) { _ui.value = _ui.value.copy(message = e.code()) }
        }
    }

    fun consumeMessage() { _ui.value = _ui.value.copy(message = null) }
}

data class NewAppointmentUi(
    val clients: List<ClientRowDto> = emptyList(),
    val services: List<ProductEntity> = emptyList(),
    val staff: List<StaffDto> = emptyList(),
    val clientId: String? = null,
    val serviceId: String? = null,
    val staffId: String? = null,
    val date: LocalDate = LocalDate.now(),
    val slots: List<SlotDto> = emptyList(),
    val slot: SlotDto? = null,
    val note: String = "",
    val timezone: String = "America/Mexico_City",
    val loading: Boolean = true,
    val loadingSlots: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
    val done: Boolean = false,
)

/** El dueño agenda una cita para un cliente (por teléfono o en mostrador). */
class NewAppointmentViewModel(
    private val owner: OwnerRepository,
    catalog: CatalogRepository,
    business: BusinessRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(NewAppointmentUi())
    val ui: StateFlow<NewAppointmentUi> = _ui

    init {
        viewModelScope.launch {
            val tz = business.observe().first().timezone
            val services = catalog.observeActive().first().filter { it.kind == "service" && it.durationMinutes != null }
            _ui.value = try {
                _ui.value.copy(timezone = tz, date = Fmt.today(tz), services = services, clients = owner.clients(null),
                    staff = owner.staff().filter { it.active }, loading = false)
            } catch (e: Exception) { _ui.value.copy(timezone = tz, services = services, loading = false, error = e.code()) }
        }
    }

    fun preselectClient(id: String?) { if (id != null && _ui.value.clientId == null) _ui.value = _ui.value.copy(clientId = id) }
    fun setClient(id: String) { _ui.value = _ui.value.copy(clientId = id) }
    fun setService(id: String) { _ui.value = _ui.value.copy(serviceId = id, slot = null); loadSlots() }
    fun setStaff(id: String?) { _ui.value = _ui.value.copy(staffId = id, slot = null); loadSlots() }
    fun setDate(d: LocalDate) { _ui.value = _ui.value.copy(date = d, slot = null); loadSlots() }
    fun setSlot(s: SlotDto) { _ui.value = _ui.value.copy(slot = s) }
    fun setNote(n: String) { _ui.value = _ui.value.copy(note = n.take(200)) }

    private fun loadSlots() {
        val s = _ui.value
        val service = s.serviceId ?: return
        _ui.value = s.copy(loadingSlots = true, slots = emptyList(), error = null)
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(slots = owner.slots(service, s.date, s.staffId), loadingSlots = false) }
            catch (e: Exception) { _ui.value.copy(loadingSlots = false, error = e.code()) }
        }
    }

    fun save() {
        val s = _ui.value
        val client = s.clientId ?: return; val service = s.serviceId ?: return; val slot = s.slot ?: return
        _ui.value = s.copy(saving = true, error = null)
        viewModelScope.launch {
            _ui.value = try {
                owner.book(client, service, slot.startsAt, s.staffId ?: slot.staffIds.firstOrNull(), s.note)
                RefreshBus.emit(BOOKED + slot.startsAt)
                _ui.value.copy(saving = false, done = true)
            } catch (e: Exception) { _ui.value.copy(saving = false, error = e.code()) }
            if (_ui.value.error == "slot_taken") loadSlots()
        }
    }
}
