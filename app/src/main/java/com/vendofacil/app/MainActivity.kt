package com.vendofacil.app

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.SettingsEntity
import com.vendofacil.app.data.sync.SyncEngine
import com.vendofacil.app.push.Notifications
import com.vendofacil.app.ui.main.AppRoot
import com.vendofacil.app.ui.main.Deeplink
import com.vendofacil.app.ui.main.AppViewModel
import com.vendofacil.app.ui.theme.VendoTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * Una sola actividad con Navigation Compose; la misma app sirve al dueño y a sus clientes. Es AppCompatActivity para que el idioma elegido en la app
 * (AppCompatDelegate) se aplique también en Android 7 a 12.
 */
class MainActivity : AppCompatActivity() {
    private val vm: AppViewModel by viewModel()
    private val db: AppDatabase by inject()
    private var deeplink by mutableStateOf<Deeplink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deeplink = readDeeplink(intent)
        val settingsFlow = db.settings().observe().map { it ?: SettingsEntity() }
        val restoredFlow: Flow<Boolean?> = db.kv().observe(SyncEngine.K_RESTORED).map { it == "1" }

        lifecycleScope.launch {
            settingsFlow.collect { s ->
                if (s.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        setContent {
            val restored by restoredFlow.collectAsStateWithLifecycle(null)
            val brand by vm.brand.collectAsStateWithLifecycle()
            VendoTheme(brand) {
                Surface(Modifier.fillMaxSize()) { AppRoot(vm, restored, deeplink) }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Notifications.createChannels(this)   // nombres de los canales en el idioma nuevo
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deeplink = readDeeplink(intent)
    }

    /** Destino de una notificación tocada (o de un enlace vendofacil://), con el negocio al que se refiere. */
    private fun readDeeplink(intent: Intent?): Deeplink? {
        intent ?: return null
        val target = intent.getStringExtra("deeplink") ?: intent.data?.host ?: return null
        val business = intent.getStringExtra("business_id") ?: intent.data?.getQueryParameter("business")
        return Deeplink(target, business)
    }

    override fun onResume() {
        super.onResume()
        vm.onForeground()
    }
}
