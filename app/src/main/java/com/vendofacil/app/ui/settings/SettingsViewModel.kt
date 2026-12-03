package com.vendofacil.app.ui.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.R
import com.vendofacil.app.data.local.AccessEntity
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.ProfileEntity
import com.vendofacil.app.data.local.SettingsEntity
import com.vendofacil.app.data.remote.NetworkException
import com.vendofacil.app.data.repo.AccessRepository
import com.vendofacil.app.data.repo.AuthRepository
import com.vendofacil.app.data.repo.ExportRepository
import com.vendofacil.app.data.repo.SettingsRepository
import com.vendofacil.app.data.sync.NetworkMonitor
import com.vendofacil.app.data.sync.SyncEngine
import com.vendofacil.app.locale.AppLanguage
import com.vendofacil.app.ui.UiText
import com.vendofacil.app.ui.text
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUi(
    val syncing: Boolean = false,
    val message: UiText? = null,
    /** Cambios que no se pudieron respaldar antes de cerrar sesión (RF-AUT-12). */
    val unsyncedOnSignOut: Int? = null,
    val deleting: Boolean = false,
    val exporting: Boolean = false,
)

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val auth: AuthRepository,
    access: AccessRepository,
    private val engine: SyncEngine,
    private val network: NetworkMonitor,
    db: AppDatabase,
    private val export: ExportRepository,
) : ViewModel() {
    val prefs: StateFlow<SettingsEntity> = settings.observe().stateIn(viewModelScope, SharingStarted.Eagerly, SettingsEntity())
    val profile: StateFlow<ProfileEntity?> = db.profile().observe().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val access: StateFlow<AccessEntity?> = access.observe().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val lastSync: StateFlow<Long?> = db.kv().observe(SyncEngine.K_LAST_SUCCESS).map { it?.toLongOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _ui = MutableStateFlow(SettingsUi())
    val ui: StateFlow<SettingsUi> = _ui
    private val _share = MutableSharedFlow<Intent>(extraBufferCapacity = 1)
    val share: SharedFlow<Intent> = _share

    fun update(f: (SettingsEntity) -> SettingsEntity) { viewModelScope.launch { settings.update(f) } }

    /** Idioma de la app; el servidor recibe el nuevo idioma en la siguiente sincronización (notificaciones). */
    fun setLanguage(tag: String) {
        AppLanguage.set(tag)
        engine.let { viewModelScope.launch { runCatching { it.syncNow() } } }
    }

    /** "Sincronizar ahora" (RF-SYN-04). */
    fun syncNow() {
        if (_ui.value.syncing) return
        _ui.value = _ui.value.copy(syncing = true, message = null)
        viewModelScope.launch {
            val msg = try { engine.syncNow(); text(R.string.sync_done) }
            catch (e: NetworkException) { text(R.string.sync_offline_later) }
            catch (e: Exception) { text(R.string.sync_failed, e.message ?: "") }
            _ui.value = _ui.value.copy(syncing = false, message = msg)
        }
    }

    /** Exportar productos y ventas a CSV (RF-CTA-07). */
    fun exportCsv() {
        if (_ui.value.exporting) return
        _ui.value = _ui.value.copy(exporting = true)
        viewModelScope.launch {
            runCatching { export.exportCsv() }.onSuccess { _share.emit(it) }
                .onFailure { _ui.value = _ui.value.copy(message = text(R.string.export_failed)) }
            _ui.value = _ui.value.copy(exporting = false)
        }
    }

    /** RF-AUT-12: antes de salir intenta subir lo pendiente; si no puede, avisa cuántos cambios se perderían. */
    fun requestSignOut() {
        _ui.value = _ui.value.copy(syncing = true, message = null)
        viewModelScope.launch {
            if (auth.pendingChanges() > 0) runCatching { engine.syncNow() }
            val left = auth.pendingChanges()
            _ui.value = _ui.value.copy(syncing = false)
            if (left > 0) _ui.value = _ui.value.copy(unsyncedOnSignOut = left) else auth.signOut()
        }
    }

    fun confirmSignOutLosingChanges() { viewModelScope.launch { auth.signOut() } }
    fun dismissUnsynced() { _ui.value = _ui.value.copy(unsyncedOnSignOut = null) }

    /** RF-CTA-02/05: requiere conexión y confirmación reforzada. */
    fun deleteAccount() {
        if (!network.isOnline()) { _ui.value = _ui.value.copy(message = text(R.string.delete_needs_internet)); return }
        _ui.value = _ui.value.copy(deleting = true, message = null)
        viewModelScope.launch {
            try { auth.deleteAccount() }
            catch (e: Exception) { _ui.value = _ui.value.copy(deleting = false, message = text(R.string.delete_failed)) }
        }
    }
}
