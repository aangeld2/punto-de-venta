package com.vendofacil.app.ui.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import com.vendofacil.app.BuildConfig
import com.vendofacil.app.R
import com.vendofacil.app.data.repo.RoleRepository
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.login.LoginScreen
import com.vendofacil.app.ui.login.RestoreScreen
import com.vendofacil.app.ui.role.RoleScreen
import com.vendofacil.app.ui.theme.Motion
import com.vendofacil.app.ui.theme.Space

/**
 * Raíz: sin sesión → inicio de sesión; sin rol → elegir rol; cliente → app del cliente;
 * dueño → restauración (si hace falta), actualización obligatoria o la app del negocio.
 */
@Composable
fun AppRoot(vm: AppViewModel, restored: Boolean?, deeplink: Deeplink?) {
    val signedIn by vm.signedIn.collectAsStateWithLifecycle()
    val role by vm.roleValue.collectAsStateWithLifecycle()
    val roleChecked by vm.roleChecked.collectAsStateWithLifecycle()
    val updateRequired by vm.updateRequired.collectAsStateWithLifecycle()
    when {
        !signedIn -> LoginScreen()
        role == null && !roleChecked -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        role == null -> RoleScreen()
        updateRequired -> UpdateRequiredScreen()
        role == RoleRepository.CLIENT -> ClientNav(vm, deeplink)
        restored == null -> Unit
        !restored -> RestoreScreen()
        else -> OwnerNav(vm, deeplink)
    }
}

/** Destino que pide una notificación (pantalla y, para clientes, el negocio). */
data class Deeplink(val target: String, val businessId: String? = null, val nonce: Long = System.nanoTime())

@Composable
private fun UpdateRequiredScreen() {
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize().safeDrawingPadding().readableWidth().padding(Space.xxl),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
        Text(stringResource(R.string.update_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Space.l))
        Text(stringResource(R.string.update_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = Space.l))
        Button(onClick = { uri.openUri(BuildConfig.DOWNLOAD_URL) }) { Text(stringResource(R.string.update_action)) }
    }
}

/** Transiciones M3 entre pantallas: eje X compartido (deslizar + desvanecer) con curvas de énfasis. */
// Navegación en eje X: entra con salida fuerte en 240 ms; lo que se va lo hace más rápido (180 ms) y sin aceleración
// lenta al inicio. Desplazamiento corto (1/10 del ancho): orienta sin hacer esperar.
val navEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(tween(Motion.ENTER, easing = Motion.EaseOut)) { it / 10 } + fadeIn(tween(Motion.ENTER, easing = Motion.EaseOut))
}
val navExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(tween(Motion.EXIT, easing = Motion.EaseOut)) { -it / 20 } + fadeOut(tween(Motion.EXIT, easing = Motion.EaseOut))
}
val navPopEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(tween(Motion.ENTER, easing = Motion.EaseOut)) { -it / 20 } + fadeIn(tween(Motion.ENTER, easing = Motion.EaseOut))
}
val navPopExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(tween(Motion.EXIT, easing = Motion.EaseOut)) { it / 10 } + fadeOut(tween(Motion.EXIT, easing = Motion.EaseOut))
}

/** Destino principal: ícono relleno si está elegido y de contorno si no (M3). */
data class Tab(val label: Int, val selected: ImageVector, val unselected: ImageVector)
