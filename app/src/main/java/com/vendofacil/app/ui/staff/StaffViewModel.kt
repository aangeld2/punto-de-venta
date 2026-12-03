package com.vendofacil.app.ui.staff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.remote.StaffDto
import com.vendofacil.app.data.repo.CatalogRepository
import com.vendofacil.app.data.repo.OwnerRepository
import com.vendofacil.app.ui.code
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class StaffUi(val items: List<StaffDto> = emptyList(), val services: List<ProductEntity> = emptyList(), val loading: Boolean = true, val error: String? = null)

/** Personal que atiende las citas y los servicios que da cada quien. */
class StaffViewModel(private val owner: OwnerRepository, catalog: CatalogRepository) : ViewModel() {
    private val _ui = MutableStateFlow(StaffUi())
    val ui: StateFlow<StaffUi> = _ui

    init {
        viewModelScope.launch {
            catalog.observeActive().collect { list -> _ui.value = _ui.value.copy(services = list.filter { it.kind == "service" && it.durationMinutes != null }) }
        }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(items = owner.staff(), loading = false, error = null) }
            catch (e: Exception) { _ui.value.copy(loading = false, error = e.code()) }
        }
    }

    fun save(id: String?, name: String, title: String, serviceIds: List<String>, active: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try { owner.saveStaff(id, name, title, serviceIds.ifEmpty { null }, active); load() }
            catch (e: Exception) { _ui.value = _ui.value.copy(error = e.code()) }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            try { owner.deleteStaff(id); load() } catch (e: Exception) { _ui.value = _ui.value.copy(error = e.code()) }
        }
    }
}
