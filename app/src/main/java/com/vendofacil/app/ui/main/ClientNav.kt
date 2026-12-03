package com.vendofacil.app.ui.main

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vendofacil.app.R
import com.vendofacil.app.ui.client.BookScreen
import com.vendofacil.app.ui.client.ClientHomeScreen
import com.vendofacil.app.ui.client.ClientProfileScreen
import com.vendofacil.app.ui.client.ClientViewModel
import com.vendofacil.app.ui.client.DirectoryScreen
import com.vendofacil.app.ui.client.MyAppointmentsScreen
import com.vendofacil.app.ui.client.MyBusinessesScreen
import com.vendofacil.app.ui.client.ServicesScreen
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.help.HelpScreen
import com.vendofacil.app.ui.help.LicensesScreen
import com.vendofacil.app.ui.notifications.NotificationsScreen
import com.vendofacil.app.ui.settings.SettingsScreen
import com.vendofacil.app.ui.theme.Motion
import org.koin.androidx.compose.koinViewModel

private val clientTabs = listOf(
    Tab(R.string.tab_home, Icons.Filled.Home, Icons.Outlined.Home),
    Tab(R.string.tab_book, Icons.Filled.EditCalendar, Icons.Outlined.EditCalendar),
    Tab(R.string.tab_appointments, Icons.Filled.Event, Icons.Outlined.Event),
    Tab(R.string.tab_profile, Icons.Filled.Person, Icons.Outlined.Person),
)

/** App del cliente: con la marca del negocio elegido; sin negocio, el catálogo para encontrar uno. */
@Composable
fun ClientNav(app: AppViewModel, deeplink: Deeplink?, vm: ClientViewModel = koinViewModel()) {
    val nav = rememberNavController()
    val ui by vm.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(deeplink) {
        val d = deeplink ?: return@LaunchedEffect
        d.businessId?.let { id -> ui.businesses.firstOrNull { it.id == id }?.let { if (it.id != ui.selected?.id) vm.select(it) } }
        when (d.target) {
            "appointments" -> tab = 2
            "membership", "home" -> tab = 0
        }
        vm.reloadHome()
    }

    NavHost(nav, startDestination = "home", enterTransition = navEnter, exitTransition = navExit,
        popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
        composable("home") {
            if (!ui.checked && ui.selected == null) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) { LoadingState(Modifier.align(Alignment.Center)) }; return@composable }
            if (ui.checked && ui.selected == null) {
                DirectoryScreen(onJoined = { vm.joined(it) }, onBack = null)
                return@composable
            }
            NavigationSuiteScaffold(
                navigationSuiteItems = {
                    clientTabs.forEachIndexed { i, t ->
                        item(selected = tab == i, onClick = { tab = i },
                            icon = { Icon(if (tab == i) t.selected else t.unselected, contentDescription = null) },
                            label = { Text(stringResource(t.label), maxLines = 1) })
                    }
                },
            ) {
                Crossfade(targetState = tab, animationSpec = tween(120, easing = Motion.EaseOut), label = "tab") { current ->
                    when (current) {
                        0 -> ClientHomeScreen(vm, onBook = { serviceId -> nav.navigate("book?service=${serviceId.orEmpty()}") },
                                onSwitch = { nav.navigate("businesses") }, onAppointments = { tab = 2 })
                        1 -> ServicesScreen(vm, onBook = { serviceId -> nav.navigate("book?service=$serviceId") })
                        2 -> MyAppointmentsScreen(vm, onBook = { nav.navigate("book?service=") })
                        else -> ClientProfileScreen(app, vm, onNavigate = { nav.navigate(it) })
                    }
                }
            }
        }
        composable("book?service={service}",
            arguments = listOf(navArgument("service") { type = NavType.StringType; defaultValue = "" })) { e ->
            val businessId = ui.selected?.id
            if (businessId == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
            BookScreen(businessId, e.arguments?.getString("service")?.takeIf { it.isNotBlank() },
                onBack = { nav.popBackStack() }, onBooked = { vm.reloadHome(); nav.popBackStack(); tab = 2 })
        }
        composable("businesses") { MyBusinessesScreen(vm, onBack = { nav.popBackStack() }, onAdd = { nav.navigate("directory") }) }
        composable("directory") { DirectoryScreen(onJoined = { vm.joined(it); nav.popBackStack("home", inclusive = false) }, onBack = { nav.popBackStack() }) }
        composable("notifications") { NotificationsScreen(onBack = { nav.popBackStack() }, client = true) }
        composable("settings") { SettingsScreen(app, onBack = { nav.popBackStack() }, onNavigate = { nav.navigate(it) }) }
        composable("help") { HelpScreen(onBack = { nav.popBackStack() }, onTutorial = null) }
        composable("licenses") { LicensesScreen(onBack = { nav.popBackStack() }) }
    }
}
