package com.vendofacil.app.ui.business

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.R
import com.vendofacil.app.core.Contrast
import com.vendofacil.app.core.DayHours
import com.vendofacil.app.core.Hours
import com.vendofacil.app.core.Interval
import com.vendofacil.app.data.images.CropRect
import com.vendofacil.app.data.remote.BookingSettingsDto
import com.vendofacil.app.data.repo.BusinessRepository
import com.vendofacil.app.data.repo.OwnerRepository
import com.vendofacil.app.ui.code
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Paleta predefinida: principal, secundario (botón Vendido), acento y fondo ("" = fondo de la app). */
data class Palette(val name: Int, val primary: String, val secondary: String, val accent: String, val background: String = "")

/** Paletas listas para usar; todas pasan las pruebas de contraste del generador de color. */
val PALETTES = listOf(
    // Colores clásicos y legibles; el verde marca siempre lo que va bien. El primero es el de la app.
    Palette(R.string.palette_rose, "#DB2777", "#6E6168", "#1F7A4D"),
    Palette(R.string.palette_blue, "#2563EB", "#5B6170", "#1F7A4D"),
    Palette(R.string.palette_teal, "#0F766E", "#5B6662", "#2563EB"),
    Palette(R.string.palette_indigo, "#4F46E5", "#5D5E6B", "#1F7A4D"),
    Palette(R.string.palette_purple, "#7C3AED", "#625B6E", "#1F7A4D"),
    Palette(R.string.palette_red, "#DC2626", "#6B5F5E", "#1F7A4D"),
    Palette(R.string.palette_orange, "#EA580C", "#6B6158", "#1F7A4D"),
    Palette(R.string.palette_graphite, "#374151", "#6B7280", "#1F7A4D"),
)

data class BrandUi(
    val tradeName: String = "",
    val primary: String = "",
    val secondary: String = "",
    val accent: String = "",
    val background: String = "",
    val logo: String? = null,
    val savingLogo: Boolean = false,
    val saved: Boolean = false,
    val loaded: Boolean = false,
)

/** Marca del negocio: nombre, logotipo y colores (se sincroniza con la nube). */
class BusinessViewModel(private val business: BusinessRepository) : ViewModel() {
    private val _ui = MutableStateFlow(BrandUi())
    val ui: StateFlow<BrandUi> = _ui

    init {
        viewModelScope.launch {
            val b = business.observe().first()
            _ui.value = BrandUi(b.tradeName.orEmpty(), b.colorPrimary.orEmpty(), b.colorSecondary.orEmpty(), b.colorAccent.orEmpty(),
                b.colorBackground.orEmpty(), b.logoLocalPath, loaded = true)
            business.observe().collect { nb -> _ui.value = _ui.value.copy(logo = nb.logoLocalPath) }
        }
    }

    fun update(f: (BrandUi) -> BrandUi) { _ui.value = f(_ui.value).copy(saved = false) }
    fun applyPalette(p: Palette) = update { it.copy(primary = p.primary, secondary = p.secondary, accent = p.accent, background = p.background) }

    /** Un color vacío significa "el de la app"; uno inválido no se guarda. */
    fun valid(hex: String) = hex.isBlank() || Contrast.normalizeHex(hex) != null
    fun lowContrast(hex: String) = Contrast.parseHex(hex)?.let { !Contrast.bestTextOn(it).second } ?: false

    fun save() {
        val s = _ui.value
        if (s.tradeName.trim().length > 60 || !valid(s.primary) || !valid(s.secondary) || !valid(s.accent) || !valid(s.background)) return
        fun norm(h: String) = h.takeIf { it.isNotBlank() }?.let { Contrast.normalizeHex(it) }
        viewModelScope.launch {
            business.saveBrand(s.tradeName, norm(s.primary), norm(s.secondary), norm(s.accent), norm(s.background))
            _ui.value = _ui.value.copy(saved = true)
        }
    }

    fun setLogo(uri: Uri, crop: CropRect) {
        _ui.value = _ui.value.copy(savingLogo = true)
        viewModelScope.launch { runCatching { business.setLogo(uri, crop) }; _ui.value = _ui.value.copy(savingLogo = false) }
    }

    fun removeLogo() { viewModelScope.launch { business.removeLogo() } }

    fun reset() {
        viewModelScope.launch { business.resetBrand(); _ui.value = BrandUi(loaded = true) }
    }
}

/** Zonas horarias de México. */
val MEXICO_ZONES = listOf(
    "America/Mexico_City", "America/Monterrey", "America/Merida", "America/Cancun", "America/Chihuahua",
    "America/Ciudad_Juarez", "America/Hermosillo", "America/Mazatlan", "America/Bahia_Banderas",
    "America/Tijuana", "America/Matamoros", "America/Ojinaga",
)

data class HoursUi(
    /** Siempre 7 días (lunes = 1); un día sin horario se guarda como "cerrado". */
    val week: List<DayHours> = (1..7).map { DayHours(it, true, emptyList()) },
    val timezone: String = "America/Mexico_City",
    val saved: Boolean = false,
    val loaded: Boolean = false,
)

/** Horario de atención: también define los horarios que los clientes pueden reservar. */
class HoursViewModel(private val business: BusinessRepository) : ViewModel() {
    private val _ui = MutableStateFlow(HoursUi())
    val ui: StateFlow<HoursUi> = _ui

    init {
        viewModelScope.launch {
            val b = business.observe().first()
            val stored = business.decodeHours(b.hoursJson).associateBy { it.day }
            _ui.value = HoursUi((1..7).map { stored[it] ?: DayHours(it, true, emptyList()) }, b.timezone, loaded = true)
        }
    }

    private fun setDay(day: Int, f: (DayHours) -> DayHours) {
        _ui.value = _ui.value.copy(week = _ui.value.week.map { if (it.day == day) f(it) else it }, saved = false)
    }

    fun setOpen(day: Int, open: Boolean) = setDay(day) {
        if (open) it.copy(closed = false, intervals = it.intervals.ifEmpty { listOf(Interval("09:00", "18:00")) }) else it.copy(closed = true, intervals = emptyList())
    }
    fun addInterval(day: Int) = setDay(day) {
        if (it.intervals.size >= 3) it else it.copy(intervals = it.intervals + Interval(it.intervals.lastOrNull()?.close?.takeIf { c -> c < "23:00" } ?: "16:00", "20:00"))
    }
    fun removeInterval(day: Int, i: Int) = setDay(day) { d ->
        val list = d.intervals.filterIndexed { idx, _ -> idx != i }
        if (list.isEmpty()) d.copy(closed = true, intervals = emptyList()) else d.copy(intervals = list)
    }
    fun setTime(day: Int, i: Int, open: Boolean, value: String) = setDay(day) { d ->
        d.copy(intervals = d.intervals.mapIndexed { idx, iv -> if (idx != i) iv else if (open) iv.copy(open = value) else iv.copy(close = value) })
    }
    fun copyTo(from: Int, to: Set<Int>) { _ui.value = _ui.value.copy(week = Hours.copy(_ui.value.week, from, to), saved = false) }
    fun setTimezone(tz: String) { _ui.value = _ui.value.copy(timezone = tz, saved = false) }

    fun save() {
        if (!Hours.isValid(_ui.value.week)) return
        viewModelScope.launch { business.saveHours(_ui.value.week, _ui.value.timezone); _ui.value = _ui.value.copy(saved = true) }
    }
}

data class BookingUi(
    val settings: BookingSettingsDto = BookingSettingsDto(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
)

/** Directorio y reservas: código para unirse, aparecer en el catálogo, puntos por visita y reglas de reserva. */
class BookingSettingsViewModel(private val owner: OwnerRepository) : ViewModel() {
    private val _ui = MutableStateFlow(BookingUi())
    val ui: StateFlow<BookingUi> = _ui

    init { load() }

    fun load() {
        _ui.value = _ui.value.copy(loading = true, error = null)
        viewModelScope.launch {
            _ui.value = try { BookingUi(owner.bookingSettings(), loading = false) }
            catch (e: Exception) { _ui.value.copy(loading = false, error = e.code()) }
        }
    }

    fun update(f: (BookingSettingsDto) -> BookingSettingsDto) { _ui.value = _ui.value.copy(settings = f(_ui.value.settings), saved = false) }

    fun save() {
        _ui.value = _ui.value.copy(saving = true, error = null)
        viewModelScope.launch {
            _ui.value = try { owner.saveBookingSettings(_ui.value.settings); _ui.value.copy(saving = false, saved = true) }
            catch (e: Exception) { _ui.value.copy(saving = false, error = e.code()) }
        }
    }
}
