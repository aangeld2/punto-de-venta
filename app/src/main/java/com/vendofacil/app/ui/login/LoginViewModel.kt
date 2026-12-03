package com.vendofacil.app.ui.login

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.R
import com.vendofacil.app.auth.GoogleResult
import com.vendofacil.app.auth.GoogleSignIn
import com.vendofacil.app.data.remote.ApiException
import com.vendofacil.app.data.remote.NetworkException
import com.vendofacil.app.data.repo.AccessRepository
import com.vendofacil.app.data.repo.AuthRepository
import com.vendofacil.app.data.repo.RoleRepository
import com.vendofacil.app.data.sync.NetworkMonitor
import com.vendofacil.app.data.sync.RestoreProgress
import com.vendofacil.app.data.sync.SyncEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.vendofacil.app.ui.UiText
import com.vendofacil.app.ui.text

data class LoginUi(val working: Boolean = false, val message: UiText? = null)

class LoginViewModel(
    private val google: GoogleSignIn,
    private val auth: AuthRepository,
    private val network: NetworkMonitor,
    private val role: RoleRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(LoginUi())
    val ui: StateFlow<LoginUi> = _ui

    /** RF-AUT-02/09/10: requiere internet la primera vez; cada falla tiene un mensaje claro y se puede reintentar. */
    fun signIn(activityContext: Context) {
        if (_ui.value.working) return
        if (!network.isOnline()) {
            _ui.value = LoginUi(message = text(R.string.login_needs_internet))
            return
        }
        _ui.value = LoginUi(working = true)
        viewModelScope.launch {
            _ui.value = when (val r = google.signIn(activityContext)) {
                is GoogleResult.Success -> try {
                    auth.signIn(r.idToken, r.rawNonce)
                    runCatching { role.refresh() }   // la raíz decide: elegir rol, app del dueño o del cliente
                    LoginUi()
                } catch (e: NetworkException) {
                    LoginUi(message = text(R.string.login_connection_lost))
                } catch (e: ApiException) {
                    LoginUi(message = text(R.string.login_server_error, e.code ?: e.status.toString()))
                }
                GoogleResult.Canceled -> LoginUi(message = text(R.string.login_canceled))
                GoogleResult.NoAccount -> LoginUi(message = text(R.string.login_no_account))
                is GoogleResult.Error -> LoginUi(message = text(R.string.login_google_error, r.message))
            }
        }
    }
}

data class RestoreUi(val progress: RestoreProgress? = null, val error: UiText? = null, val done: Boolean = false)

/** Restauración en un teléfono nuevo (DS-15); también reanuda una restauración interrumpida (RF-SYN-17). */
class RestoreViewModel(
    private val auth: AuthRepository,
    private val engine: SyncEngine,
    private val access: AccessRepository,
) : ViewModel() {
    private val _ui = MutableStateFlow(RestoreUi())
    val ui: StateFlow<RestoreUi> = _ui

    init {
        viewModelScope.launch { engine.restoreProgress.collect { p -> _ui.value = _ui.value.copy(progress = p) } }
        start()
    }

    fun start() {
        _ui.value = _ui.value.copy(error = null)
        viewModelScope.launch {
            try {
                val summary = auth.accountSummary()
                if (summary.hasData) engine.restore(summary) else engine.markRestored()
                runCatching { access.refresh() }
                _ui.value = _ui.value.copy(done = true)
            } catch (e: NetworkException) {
                _ui.value = _ui.value.copy(error = text(R.string.restore_offline))
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(error = text(R.string.restore_failed, e.message ?: ""))
            }
        }
    }
}
