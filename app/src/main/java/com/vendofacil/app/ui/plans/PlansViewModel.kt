package com.vendofacil.app.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.remote.PlanDto
import com.vendofacil.app.data.repo.OwnerRepository
import com.vendofacil.app.ui.code
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PlansUi(val items: List<PlanDto> = emptyList(), val loading: Boolean = true, val error: String? = null)

/** Planes de membresía que el negocio ofrece (precio, vigencia, visitas y beneficios). */
class PlansViewModel(private val owner: OwnerRepository) : ViewModel() {
    private val _ui = MutableStateFlow(PlansUi())
    val ui: StateFlow<PlansUi> = _ui

    init { load() }

    fun load() {
        viewModelScope.launch {
            _ui.value = try { _ui.value.copy(items = owner.plans(), loading = false, error = null) }
            catch (e: Exception) { _ui.value.copy(loading = false, error = e.code()) }
        }
    }

    fun save(plan: PlanDto, isNew: Boolean) {
        viewModelScope.launch {
            try { owner.savePlan(plan, isNew); load() } catch (e: Exception) { _ui.value = _ui.value.copy(error = e.code()) }
        }
    }
}
