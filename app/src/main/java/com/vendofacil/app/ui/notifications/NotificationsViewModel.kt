package com.vendofacil.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.data.local.SettingsEntity
import com.vendofacil.app.data.remote.NotificationDto
import com.vendofacil.app.data.repo.RefreshBus
import com.vendofacil.app.ui.code
import com.vendofacil.app.data.repo.PushRepository
import com.vendofacil.app.data.repo.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUi(val items: List<NotificationDto> = emptyList(), val loading: Boolean = true, val error: String? = null)

/** Avisos recibidos y preferencias de notificaciones: se sincronizan y el servidor las respeta al enviar. */
class NotificationsViewModel(private val settings: SettingsRepository, private val push: PushRepository) : ViewModel() {
    val prefs: StateFlow<SettingsEntity> = settings.observe().stateIn(viewModelScope, SharingStarted.Eagerly, SettingsEntity())
    private val _permission = MutableStateFlow(push.hasPermission())
    val permission: StateFlow<Boolean> = _permission

    fun refreshPermission() { _permission.value = push.hasPermission() }

    private val _history = MutableStateFlow(HistoryUi())
    val history: StateFlow<HistoryUi> = _history

    init {
        loadHistory()
        viewModelScope.launch { RefreshBus.events.collect { loadHistory() } }
    }

    /** Avisos recibidos: se recargan al abrir la pantalla y al llegar uno nuevo. */
    fun loadHistory() {
        viewModelScope.launch {
            _history.update { it.copy(loading = it.items.isEmpty(), error = null) }
            _history.value = try { HistoryUi(items = push.history(), loading = false) }
            catch (e: Exception) { _history.value.copy(loading = false, error = e.code()) }
        }
    }

    fun update(f: (SettingsEntity) -> SettingsEntity) {
        viewModelScope.launch { settings.update(f) }
    }

    /** Con el permiso recién concedido, este teléfono se registra para recibir avisos. */
    fun onPermissionResult(granted: Boolean) {
        _permission.value = granted
        if (granted) viewModelScope.launch { runCatching { push.register() } }
    }
}
