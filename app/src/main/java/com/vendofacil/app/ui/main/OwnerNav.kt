package com.vendofacil.app.ui.main

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.vendofacil.app.core.AccessLevel
import com.vendofacil.app.ui.agenda.AgendaScreen
import com.vendofacil.app.ui.agenda.NewAppointmentScreen
import com.vendofacil.app.ui.business.BookingSettingsScreen
import com.vendofacil.app.ui.business.BusinessScreen
import com.vendofacil.app.ui.business.HoursScreen
import com.vendofacil.app.ui.clients.ClientDetailScreen
import com.vendofacil.app.ui.clients.ClientsScreen
import com.vendofacil.app.ui.help.HelpScreen
import com.vendofacil.app.ui.help.LicensesScreen
import com.vendofacil.app.ui.help.TutorialScreen
import com.vendofacil.app.ui.history.HistoryScreen
import com.vendofacil.app.ui.more.MoreScreen
import com.vendofacil.app.ui.notifications.NotificationsScreen
import com.vendofacil.app.ui.plans.PlansScreen
import com.vendofacil.app.ui.products.ProductEditScreen
import com.vendofacil.app.ui.products.ProductsScreen
import com.vendofacil.app.ui.promotions.PromotionsScreen
import com.vendofacil.app.ui.sell.SellScreen
import com.vendofacil.app.ui.settings.SettingsScreen
import com.vendofacil.app.ui.staff.StaffScreen
import com.vendofacil.app.ui.stats.StatsScreen
import com.vendofacil.app.ui.subscription.SubscriptionScreen
import com.vendofacil.app.ui.theme.Motion

private val ownerTabs = listOf(
    Tab(R.string.tab_sell, Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
    Tab(R.string.tab_agenda, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    Tab(R.string.tab_clients, Icons.Filled.Groups, Icons.Outlined.Groups),
    Tab(R.string.tab_catalog, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    Tab(R.string.tab_more, Icons.Filled.Menu, Icons.Outlined.Menu),
)

/** App del dueño: navegación adaptable (barra en teléfono, riel en tableta) y pantallas de detalle. */
@Composable
fun OwnerNav(vm: AppViewModel, deeplink: Deeplink?) {
    val nav = rememberNavController()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val level by vm.accessLevel.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val tutorialSeen by vm.tutorialSeen.collectAsStateWithLifecycle()

    // El tutorial se muestra una vez; después, sin suscripción vigente, la pantalla de suscripción.
    var prompted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tutorialSeen, level) {
        when {
            tutorialSeen == false -> { vm.markTutorialSeen(); if (nav.currentDestination?.route != "tutorial") nav.navigate("tutorial") }
            tutorialSeen == true && level == AccessLevel.READ_ONLY && !prompted -> { prompted = true; nav.navigate("subscription") }
        }
    }
    LaunchedEffect(deeplink) {
        when (deeplink?.target) {
            "home" -> tab = 0
            "agenda" -> tab = 1
            "clients" -> tab = 2
            "stats" -> nav.navigate("stats")
            "subscription" -> nav.navigate("subscription")
        }
    }

    NavHost(nav, startDestination = "home", enterTransition = navEnter, exitTransition = navExit,
        popEnterTransition = navPopEnter, popExitTransition = navPopExit) {
        composable("home") {
            NavigationSuiteScaffold(
                navigationSuiteItems = {
                    ownerTabs.forEachIndexed { i, t ->
                        item(selected = tab == i, onClick = { tab = i },
                            icon = { Icon(if (tab == i) t.selected else t.unselected, contentDescription = null) },
                            label = { Text(stringResource(t.label), maxLines = 1) })
                    }
                },
            ) {
                val openSubscription = { nav.navigate("subscription") }
                Crossfade(targetState = tab, animationSpec = tween(120, easing = Motion.EaseOut), label = "tab") { current ->
                    when (current) {
                        0 -> SellScreen(sync, onOpenSubscription = openSubscription, onAddProduct = { nav.navigate("product/new") })
                        1 -> AgendaScreen(onNew = { nav.navigate("appointment/new") }, onOpenClient = { nav.navigate("client/$it") })
                        2 -> ClientsScreen(onOpen = { nav.navigate("client/$it") })
                        3 -> ProductsScreen(level, onEdit = { nav.navigate("product/$it") }, onOpenSubscription = openSubscription)
                        else -> MoreScreen(sync, level, onNavigate = { nav.navigate(it) })
                    }
                }
            }
        }
        composable("product/{id}") { e ->
            ProductEditScreen(e.arguments?.getString("id").takeUnless { it == "new" }, level, onDone = { nav.popBackStack() })
        }
        composable("appointment/new?client={client}",
            arguments = listOf(navArgument("client") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
            NewAppointmentScreen(e.arguments?.getString("client"), onDone = { nav.popBackStack() })
        }
        composable("client/{id}") { e ->
            ClientDetailScreen(e.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() },
                onBook = { id -> nav.navigate("appointment/new?client=$id") }, onPlans = { nav.navigate("plans") })
        }
        composable("history") { HistoryScreen(level, onBack = { nav.popBackStack() }) }
        composable("stats") { StatsScreen(onBack = { nav.popBackStack() }) }
        composable("staff") { StaffScreen(onBack = { nav.popBackStack() }) }
        composable("plans") { PlansScreen(onBack = { nav.popBackStack() }) }
        composable("promotions") { PromotionsScreen(onBack = { nav.popBackStack() }) }
        composable("subscription") { SubscriptionScreen(onClose = { nav.popBackStack() }) }
        composable("business") { BusinessScreen(onBack = { nav.popBackStack() }, onHours = { nav.navigate("hours") }) }
        composable("hours") { HoursScreen(onBack = { nav.popBackStack() }) }
        composable("booking") { BookingSettingsScreen(onBack = { nav.popBackStack() }) }
        composable("settings") { SettingsScreen(vm, onBack = { nav.popBackStack() }, onNavigate = { nav.navigate(it) }) }
        composable("notifications") { NotificationsScreen(onBack = { nav.popBackStack() }) }
        composable("help") { HelpScreen(onBack = { nav.popBackStack() }, onTutorial = { nav.navigate("tutorial") }) }
        composable("licenses") { LicensesScreen(onBack = { nav.popBackStack() }) }
        composable("tutorial") { TutorialScreen(onDone = { nav.popBackStack() }) }
    }
}
