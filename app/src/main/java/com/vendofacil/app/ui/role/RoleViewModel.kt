package com.vendofacil.app.ui.role

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.repo.RoleRepository
import com.vendofacil.app.ui.code
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class RoleUi(val working: Boolean = false, val error: String? = null)

/** Primera vez: ¿tienes un negocio o eres cliente? Se puede cambiar después en Ajustes. */
class RoleViewModel(private val role: RoleRepository) : ViewModel() {
    private val _ui = MutableStateFlow(RoleUi())
    val ui: StateFlow<RoleUi> = _ui

    fun choose(value: String) {
        if (_ui.value.working) return
        _ui.value = RoleUi(working = true)
        viewModelScope.launch {
            _ui.value = try { role.set(value); RoleUi() } catch (e: Exception) { RoleUi(error = e.code()) }
        }
    }
}
