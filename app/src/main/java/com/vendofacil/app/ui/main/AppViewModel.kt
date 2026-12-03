package com.vendofacil.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vendofacil.app.BuildConfig
import com.vendofacil.app.core.AccessLevel
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.repo.AccessRepository
import com.vendofacil.app.data.repo.AuthRepository
import com.vendofacil.app.data.repo.BusinessRepository
import com.vendofacil.app.data.repo.ClientRepository
import com.vendofacil.app.data.repo.PushRepository
import com.vendofacil.app.data.repo.RoleRepository
import com.vendofacil.app.data.repo.SettingsRepository
import com.vendofacil.app.data.session.FirstRun
import com.vendofacil.app.data.sync.NetworkMonitor
import com.vendofacil.app.data.sync.SyncScheduler
import com.vendofacil.app.ui.components.SyncState
import com.vendofacil.app.ui.theme.Brand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SyncStatus(val state: SyncState, val pending: Int)

/** Estado global: sesión, rol, acceso por suscripción, actualización obligatoria, marca y sincronización. */
class AppViewModel(
    private val auth: AuthRepository,
    private val access: AccessRepository,
    private val scheduler: SyncScheduler,
    network: NetworkMonitor,
    db: AppDatabase,
    business: BusinessRepository,
    private val push: PushRepository,
    settings: SettingsRepository,
    private val role: RoleRepository,
    client: ClientRepository,
    private val firstRun: FirstRun,
) : ViewModel() {
    val signedIn: StateFlow<Boolean> = auth.session.map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, auth.isSignedIn())

    /** Rol guardado ("owner" | "client" | null). */
    val roleValue: StateFlow<String?> = role.observe().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _roleChecked = MutableStateFlow(false)
    /** Ya se consultó el rol en el servidor (o no hay conexión): si sigue sin rol, se pregunta. */
    val roleChecked: StateFlow<Boolean> = _roleChecked

    /** Colores de la marca: los del negocio propio (dueño) o los del negocio elegido (cliente). */
    val brand: StateFlow<Brand> = combine(roleValue, business.observe(), client.observeSelectedCard()) { r, b, card ->
        if (r == RoleRepository.CLIENT) card?.let { Brand(it.colorPrimary, it.colorSecondary, it.colorAccent, it.colorBackground) } ?: Brand()
        else Brand(b.colorPrimary, b.colorSecondary, b.colorAccent, b.colorBackground)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Brand())

    /** Tutorial inicial pendiente. */
    val tutorialSeen: StateFlow<Boolean?> = combine(firstRun.tutorialSeen, settings.observe()) { local, s ->
        local || s.tutorialSeen   // s.tutorialSeen: quienes ya lo vieron con versiones anteriores
    }.map<_, Boolean?> { it }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** El tutorial se marca como visto al abrirse: solo aparece la primera vez que se usa la app. */
    fun markTutorialSeen() = firstRun.markTutorialSeen()

    val accessLevel: StateFlow<AccessLevel> = access.observeLevel()
        .stateIn(viewModelScope, SharingStarted.Eagerly, AccessLevel.FULL)

    /** La versión instalada es menor que la mínima que acepta el servidor. */
    val updateRequired: StateFlow<Boolean> = access.observe().map { (it?.minAppVersionCode ?: 0) > BuildConfig.VERSION_CODE }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val sync: StateFlow<SyncStatus> = combine(
        db.outbox().observeCount(), db.outbox().observeFailedCount(), network.online, scheduler.isRunning,
    ) { pending, failed, online, _ ->
        val state = when {
            failed > 0 -> SyncState.ERROR
            !online -> SyncState.OFFLINE
            pending > 0 -> SyncState.PENDING
            else -> SyncState.SYNCED
        }
        SyncStatus(state, pending)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncStatus(SyncState.SYNCED, 0))

    init {
        viewModelScope.launch {
            auth.session.collect { s ->
                if (s == null) { _roleChecked.value = false; return@collect }
                if (roleValue.value == null) runCatching { role.refresh() }
                _roleChecked.value = true
            }
        }
    }

    private var lastRefresh = 0L

    /** Al abrir la app y al volver a primer plano tras 30 minutos. */
    fun onForeground() {
        if (!auth.isSignedIn()) return
        val now = System.currentTimeMillis()
        val owner = roleValue.value != RoleRepository.CLIENT
        if (now - lastRefresh < 30 * 60_000L) { if (owner) scheduler.requestSoon(0); return }
        lastRefresh = now
        viewModelScope.launch {
            runCatching { role.refresh() }
            runCatching { push.register() }
            if (owner) {
                runCatching { access.refresh() }
                scheduler.ensurePeriodic()
                scheduler.requestSoon(0)
            }
        }
    }

    /** Cambiar de modo (dueño ↔ cliente) desde Ajustes. */
    fun switchRole(to: String) { viewModelScope.launch { runCatching { role.set(to) } } }
}
