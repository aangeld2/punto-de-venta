package com.vendofacil.app.ui.client

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.DayHours
import com.vendofacil.app.core.Interval
import com.vendofacil.app.core.Money
import com.vendofacil.app.data.remote.AppointmentDto
import com.vendofacil.app.data.remote.BusinessCard
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.agenda.SlotGrid
import com.vendofacil.app.ui.clients.LedgerRow
import com.vendofacil.app.ui.clients.MembershipCard
import com.vendofacil.app.ui.code
import com.vendofacil.app.ui.components.AppointmentStatusPill
import com.vendofacil.app.ui.components.Avatar
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.BusinessLogo
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.DateBlock
import com.vendofacil.app.ui.components.DatePickerSheet
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.ErrorState
import com.vendofacil.app.ui.components.IconBadge
import com.vendofacil.app.ui.components.Label
import com.vendofacil.app.ui.components.LeadCard
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.NavRow
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.Pill
import com.vendofacil.app.ui.components.PollWhileVisible
import com.vendofacil.app.ui.components.ProgressDots
import com.vendofacil.app.ui.components.RowGroup
import com.vendofacil.app.ui.components.SectionHeader
import com.vendofacil.app.ui.components.SoftDivider
import com.vendofacil.app.ui.components.TabScaffold
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.pressClick
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.main.AppViewModel
import com.vendofacil.app.ui.settings.SettingsViewModel
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Emphasis
import com.vendofacil.app.ui.theme.Space
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.koin.androidx.compose.koinViewModel

/** Catálogo de negocios: buscar en el directorio o entrar con el código que dio el negocio. */
@Composable
fun DirectoryScreen(onJoined: (BusinessCard) -> Unit, onBack: (() -> Unit)?, vm: DirectoryViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.joined) { ui.joined?.let { onJoined(it); vm.consumeJoined() } }
    var preview by remember { mutableStateOf<BusinessCard?>(null) }
    val content: @Composable (PaddingValues) -> Unit = { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(bottom = Space.xxl)) {
            item {
                if (onBack == null) Column(Modifier.padding(start = Space.l, end = Space.l, top = Space.l)) {
                    Text(stringResource(R.string.directory_welcome), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.directory_welcome_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs))
                }
                Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(Space.l)) {
                    Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        Text(stringResource(R.string.directory_code_title), style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            OutlinedTextField(ui.code, vm::setCode, placeholder = { Text("ABC234") }, singleLine = true,
                                textStyle = MaterialTheme.typography.titleLarge.copy(letterSpacing = 4.sp),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { vm.findCode() }),
                                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.weight(1f))
                            FilledIconButton(onClick = vm::findCode, enabled = ui.code.length == 6 && !ui.joining, modifier = Modifier.size(56.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.directory_find))
                            }
                        }
                        Text(stringResource(R.string.directory_code_help), style = MaterialTheme.typography.bodySmall)
                    }
                }
                ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR, Modifier.padding(horizontal = Space.l)) }
                SectionHeader(stringResource(R.string.directory_title))
                OutlinedTextField(ui.query, vm::setQuery, placeholder = { Text(stringResource(R.string.directory_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true, shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l))
                if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s))
            }
            if (!ui.loading && ui.results.isEmpty()) item {
                EmptyState(Icons.Outlined.TravelExplore, stringResource(R.string.directory_empty_title), stringResource(R.string.directory_empty_body))
            }
            items(ui.results, key = { it.id }) { b ->
                ListItem(
                    leadingContent = { BusinessLogo(null, b.tradeName) },
                    headlineContent = { Text(b.tradeName) },
                    supportingContent = { Text(listOfNotNull(b.category, b.address).joinToString(" · ").ifEmpty { b.description.orEmpty() }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    trailingContent = { if (b.isMember) Icon(Icons.Filled.CheckCircle, stringResource(R.string.directory_member), tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { preview = b },
                )
            }
        }
    }
    if (onBack != null) DetailScaffold(title = stringResource(R.string.directory_title), onBack = onBack, content = content)
    else TabScaffold(title = stringResource(R.string.app_name), content = content)

    val found = ui.found
    (found ?: preview)?.let { b ->
        JoinDialog(b, joining = ui.joining, onJoin = { vm.join(b, withCode = found != null) },
            onDismiss = { preview = null; if (found != null) vm.setCode(ui.code) })
    }
}

@Composable
private fun JoinDialog(b: BusinessCard, joining: Boolean, onJoin: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { BusinessLogo(null, b.tradeName, size = 56.dp) },
        title = { Text(b.tradeName, textAlign = TextAlign.Center) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                b.category?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                b.description?.let { Text(it) }
                b.address?.let { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Place, null, Modifier.size(18.dp)); Text(it, Modifier.padding(start = Space.s)) } }
                b.phone?.let { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Call, null, Modifier.size(18.dp)); Text(it, Modifier.padding(start = Space.s)) } }
                Text(stringResource(R.string.directory_join_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onJoin, enabled = !joining) { Text(stringResource(if (b.isMember) R.string.directory_open else R.string.directory_join)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Inicio del cliente con la marca del negocio: membresía, puntos, próxima cita y promociones. */
@Composable
fun ClientHomeScreen(vm: ClientViewModel, onBook: (String?) -> Unit, onSwitch: () -> Unit, onAppointments: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val b = ui.selected ?: return
    val home = ui.home
    PollWhileVisible(60_000) { vm.refreshHome(silent = true) }
    TabScaffold(
        title = b.tradeName,
        navigationIcon = { BusinessLogo(ui.logo, b.tradeName, Modifier.padding(start = Space.m, end = Space.xs)) },
        actions = { IconButton(onClick = onSwitch) { Icon(Icons.Outlined.SwapHoriz, stringResource(R.string.client_switch_business)) } },
        floatingActionButton = {
            if (home?.business?.bookingEnabled == true && home.services.isNotEmpty())
                ExtendedFloatingActionButton(onClick = { onBook(null) }, icon = { Icon(Icons.Filled.EditCalendar, null) }, text = { Text(stringResource(R.string.client_book_now)) })
        },
    ) { padding ->
        when {
            home == null && ui.loading -> LoadingState(Modifier.padding(padding))
            home == null -> Box(Modifier.padding(padding)) { ErrorState(apiErrorText(ui.error), vm::reloadHome) }
            else -> LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(),
                contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.s, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                item {
                    Text(stringResource(R.string.client_greeting), style = MaterialTheme.typography.headlineSmall)
                    b.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
                item { LoyaltyCard(points = home.points, perVisit = home.business.pointsPerVisit, visits = home.visits.size,
                    lastVisit = home.visits.firstOrNull()?.let { Fmt.dateMedium(it.visitedAt, b.timezone) }) }
                item {
                    val next = home.upcoming.firstOrNull()
                    SectionTitle(stringResource(R.string.client_next_appointment))
                    if (next == null) Panel(Modifier.fillMaxWidth(), onClick = if (home.business.bookingEnabled && home.services.isNotEmpty()) { { onBook(null) } } else null) {
                        Row(Modifier.padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.EventAvailable, null, tint = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.client_no_upcoming), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Space.m))
                        }
                    }
                    else ClientAppointmentCard(next, b.timezone, onClick = onAppointments)
                }
                item {
                    val m = home.membership
                    SectionTitle(stringResource(R.string.client_membership))
                    if (m != null) MembershipCard(m)
                    else Panel(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CardMembership, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.padding(start = Space.m)) {
                                Text(stringResource(R.string.clients_no_membership), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.client_no_membership_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (home.promotions.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.client_promotions)) }
                    items(home.promotions, key = { it.id }) { p ->
                        LeadCard(lead = { Icon(Icons.Outlined.LocalOffer, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) },
                            leadWidth = 56.dp) {
                            Row {
                                Column(Modifier.padding(start = Space.m)) {
                                    Text(p.title, style = MaterialTheme.typography.titleSmall)
                                    Text(p.body, style = MaterialTheme.typography.bodyMedium)
                                    Text(Fmt.dateMedium(p.createdAt, b.timezone), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                if (home.ledger.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.client_points_history)) }
                    items(home.ledger.take(5)) { l -> LedgerRow(l) }
                }
                item { BusinessInfo(home.business) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.fillMaxWidth().padding(top = Space.m, bottom = Space.xs).semantics { heading() })
}

/** Dirección, teléfono y horario del negocio. */
@Composable
private fun BusinessInfo(b: BusinessCard) {
    val uri = LocalUriHandler.current
    val dayNames = stringArrayResource(R.array.week_days)
    Panel(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.padding(vertical = Space.s)) {
            b.address?.let { a -> ListItem(leadingContent = { Icon(Icons.Outlined.Place, null) }, headlineContent = { Text(a) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { uri.openUri("geo:0,0?q=" + Uri.encode(a)) }) }
            b.phone?.let { p -> ListItem(leadingContent = { Icon(Icons.Outlined.Call, null) }, headlineContent = { Text(p) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { uri.openUri("tel:" + p.filter { it.isDigit() || it == '+' }) }) }
            val week = hoursOf(b)
            if (week.isNotEmpty()) ListItem(
                leadingContent = { Icon(Icons.Outlined.Schedule, null) },
                headlineContent = { Text(stringResource(R.string.hours_title)) },
                supportingContent = {
                    Column {
                        week.sortedBy { it.day }.forEach { d ->
                            Text(dayNames[d.day - 1] + ": " + if (d.closed || d.intervals.isEmpty()) stringResource(R.string.hours_closed)
                                else d.intervals.joinToString(", ") { "${it.open}–${it.close}" }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

/** Horario del negocio a partir del JSON del servidor. */
fun hoursOf(b: BusinessCard): List<DayHours> {
    val arr = b.hours as? JsonArray ?: return emptyList()
    return arr.mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val day = o["day"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
        val closed = o["closed"]?.jsonPrimitive?.booleanOrNull ?: false
        val intervals = (o["intervals"] as? JsonArray)?.mapNotNull { iv ->
            val io = iv as? JsonObject ?: return@mapNotNull null
            val open = io["open"]?.jsonPrimitive?.contentOrNull; val close = io["close"]?.jsonPrimitive?.contentOrNull
            if (open != null && close != null) Interval(open, close) else null
        }.orEmpty()
        DayHours(day, closed, intervals)
    }
}

/** Cita del cliente: fecha a la izquierda | servicio, horario, profesional y estado. */
@Composable
fun ClientAppointmentCard(a: AppointmentDto, tz: String, onClick: (() -> Unit)? = null, onCancel: (() -> Unit)? = null) {
    val z = Fmt.at(a.startsAt, tz)
    LeadCard(lead = { DateBlock(z.toLocalDate()) }, onClick = onClick) {
        Text(a.serviceName, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(Fmt.time(a.startsAt, tz) + " – " + Fmt.time(a.endsAt, tz), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary)
        a.staffName?.let { Text(stringResource(R.string.client_with_staff, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs)) {
            AppointmentStatusPill(a.status)
            Spacer(Modifier.weight(1f))
            if (onCancel != null) TextButton(onClick = onCancel, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(R.string.appt_action_cancel))
            }
        }
    }
}

/**
 * Tarjeta de lealtad del cliente: arriba los puntos en grande y cuánto suma cada visita;
 * abajo sus visitas como puntos (hasta 10).
 */
@Composable
private fun LoyaltyCard(points: Int, perVisit: Int, visits: Int, lastVisit: String?) {
    val shape = MaterialTheme.shapes.large
    Panel(Modifier.fillMaxWidth(), shape = shape) {
        Row(Modifier.padding(start = Space.xl, end = Space.xl, top = Space.xl, bottom = Space.l), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(stringResource(R.string.client_points))
                Text(points.toString(), style = Emphasis.figure, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Label(stringResource(R.string.client_points_per_visit, perVisit))
                lastVisit?.let { Text(stringResource(R.string.client_last_visit, it), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.xs)) }
            }
        }
        SoftDivider(Modifier.padding(horizontal = Space.l))
        Column(Modifier.padding(Space.xl), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Label(pluralStringResource(R.plurals.visits, visits, visits))
            ProgressDots(filled = visits.coerceAtMost(10), total = 10)
        }
    }
}

/** Servicios del negocio con precio y duración; cada uno se puede reservar. */
@Composable
fun ServicesScreen(vm: ClientViewModel, onBook: (String) -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val home = ui.home
    TabScaffold(title = stringResource(R.string.tab_book)) { padding ->
        when {
            home == null -> LoadingState(Modifier.padding(padding))
            !home.business.bookingEnabled -> Box(Modifier.padding(padding)) {
                EmptyState(Icons.Outlined.EventBusy, stringResource(R.string.client_booking_off_title), stringResource(R.string.client_booking_off_body))
            }
            home.services.isEmpty() -> Box(Modifier.padding(padding)) {
                EmptyState(Icons.Outlined.EventBusy, stringResource(R.string.client_no_services_title), stringResource(R.string.client_no_services_body))
            }
            else -> LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(Space.l),
                verticalArrangement = Arrangement.spacedBy(Space.s)) {
                item { Text(stringResource(R.string.client_pick_service), style = MaterialTheme.typography.titleMedium) }
                items(home.services, key = { it.id }) { s ->
                    Panel(Modifier.fillMaxWidth(), onClick = { onBook(s.id) }, onClickLabel = stringResource(R.string.client_book_now)) {
                        Row(Modifier.padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                                Text(s.name, style = MaterialTheme.typography.titleMedium)
                                s.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2) }
                                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                                    Pill(Fmt.duration(s.durationMinutes), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                    Pill(Money.format(s.priceCents), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            FilledTonalIconButton(onClick = { onBook(s.id) }) { Icon(Icons.Filled.EditCalendar, stringResource(R.string.client_book_now)) }
                        }
                    }
                }
            }
        }
    }
}

/** Reservar: servicio, profesional (opcional), día y horario libre; se confirma al instante. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookScreen(businessId: String, serviceId: String?, onBack: () -> Unit, onBooked: () -> Unit, vm: BookViewModel = koinViewModel()) {
    LaunchedEffect(businessId) { vm.start(businessId, serviceId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    var pickDate by remember { mutableStateOf(false) }
    PollWhileVisible(30_000) { if (ui.slot == null && !ui.booking) vm.loadSlots() }
    val booked = ui.booked

    DetailScaffold(title = stringResource(R.string.book_title), onBack = onBack, bottomBar = {
        if (booked == null) Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.navigationBarsPadding().padding(Space.l)) {
                ui.slot?.let { s ->
                    Text(Fmt.dayShort(Fmt.at(s.startsAt, ui.timezone).toLocalDate()) + " · " + Fmt.time(s.startsAt, ui.timezone) +
                        (ui.service?.let { " · " + it.name } ?: ""), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = Space.s))
                }
                Button(onClick = vm::book, enabled = ui.slot != null && !ui.booking, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    if (ui.booking) CircularProgressIndicator(Modifier.size(24.dp), color = LocalContentColor.current, strokeWidth = 3.dp)
                    else Text(stringResource(R.string.book_confirm))
                }
            }
        }
    }) { padding ->
        val home = ui.home
        when {
            booked != null -> BookedState(booked, ui.timezone, onBooked, Modifier.padding(padding))
            ui.loading -> LoadingState(Modifier.padding(padding))
            home == null -> Box(Modifier.padding(padding)) { ErrorState(apiErrorText(ui.error), onBack) }
            else -> Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                StepTitle(1, stringResource(R.string.book_step_service))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    home.services.forEach { s ->
                        FilterChip(selected = ui.serviceId == s.id, onClick = { vm.setService(s.id) },
                            label = { Text(s.name + " · " + Fmt.duration(s.durationMinutes)) })
                    }
                }
                if (home.staff.isNotEmpty()) {
                    StepTitle(2, stringResource(R.string.book_step_staff))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        FilterChip(selected = ui.staffId == null, onClick = { vm.setStaff(null) }, label = { Text(stringResource(R.string.staff_any)) })
                        ui.staffForService.forEach { s ->
                            FilterChip(selected = ui.staffId == s.id, onClick = { vm.setStaff(s.id) }, label = { Text(s.name) },
                                leadingIcon = { Avatar(s.name, null, size = 24.dp) })
                        }
                    }
                }
                StepTitle(if (home.staff.isNotEmpty()) 3 else 2, stringResource(R.string.book_step_day))
                val today = Fmt.today(ui.timezone)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    items((0L..20L).map { today.plusDays(it) }) { d ->
                        val sel = d == ui.date
                        val cs = MaterialTheme.colorScheme
                        Column(Modifier.width(56.dp).pressClick({ vm.setDate(d) }, onClickLabel = Fmt.dayLong(d), shape = MaterialTheme.shapes.medium)
                            .background(if (sel) cs.primary else cs.surfaceContainerLowest)
                            .border(1.dp, if (sel) cs.primary else cs.outlineVariant, MaterialTheme.shapes.medium).padding(vertical = Space.m), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())), style = MaterialTheme.typography.labelMedium,
                                color = if (sel) cs.onPrimary else cs.onSurfaceVariant)
                            Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge, color = if (sel) cs.onPrimary else cs.onSurface)
                        }
                    }
                    item {
                        OutlinedIconButton(onClick = { pickDate = true }, modifier = Modifier.size(56.dp, 72.dp)) {
                            Icon(Icons.Outlined.CalendarMonth, stringResource(R.string.agenda_pick_date))
                        }
                    }
                }
                Text(Fmt.dayLong(ui.date), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SlotGrid(ui.slots, ui.slot, ui.timezone, ui.loadingSlots, ui.serviceId != null, onPick = vm::setSlot)
                OutlinedTextField(ui.note, vm::setNote, label = { Text(stringResource(R.string.book_note)) }, modifier = Modifier.fillMaxWidth())
                ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR) }
            }
        }
    }
    if (pickDate) DatePickerSheet(ui.date, onPick = vm::setDate, onDismiss = { pickDate = false })
}

@Composable
private fun StepTitle(n: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Space.m).semantics { heading() })
    }
}

@Composable
private fun BookedState(a: AppointmentDto, tz: String, onDone: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize().readableWidth().padding(Space.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        IconBadge(size = 112.dp, tint = MaterialTheme.colorScheme.tertiary, pop = true) {
            Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.appt_status_confirmed), modifier = Modifier.size(48.dp))
        }
        Text(stringResource(R.string.book_done_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Space.xl))
        Text(stringResource(R.string.book_done_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = Space.s))
        Spacer(Modifier.height(Space.l))
        ClientAppointmentCard(a, tz)
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(top = Space.xl).height(56.dp)) { Text(stringResource(R.string.book_done_action)) }
    }
}

/** Mis citas: próximas (con cancelar) e historial. */
@Composable
fun MyAppointmentsScreen(vm: ClientViewModel, onBook: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val home = ui.home
    val tz = ui.selected?.timezone
    var cancel by remember { mutableStateOf<AppointmentDto?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val msg = ui.message?.let { apiErrorText(it) }
    LaunchedEffect(msg) { if (msg != null) { snackbar.showSnackbar(msg); vm.consumeMessage() } }
    TabScaffold(title = stringResource(R.string.tab_appointments), snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        when {
            home == null -> LoadingState(Modifier.padding(padding))
            home.upcoming.isEmpty() && home.past.isEmpty() -> Box(Modifier.padding(padding)) {
                EmptyState(Icons.Outlined.Event, stringResource(R.string.client_no_appointments_title), stringResource(R.string.client_no_appointments_body),
                    if (home.business.bookingEnabled && home.services.isNotEmpty()) stringResource(R.string.client_book_now) else null, onBook)
            }
            else -> LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                if (home.upcoming.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.client_upcoming)) }
                    items(home.upcoming, key = { it.id }) { a ->
                        ClientAppointmentCard(a, tz ?: home.business.timezone,
                            onCancel = if (a.status in setOf("pending", "confirmed")) { { cancel = a } } else null)
                    }
                }
                if (home.past.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.client_past)) }
                    items(home.past, key = { "p" + it.id }) { a ->
                        ListItem(
                            headlineContent = { Text(a.serviceName) },
                            supportingContent = { Text(Fmt.dayAndTime(a.startsAt, tz)) },
                            trailingContent = { AppointmentStatusPill(a.status) },
                        )
                    }
                }
            }
        }
    }
    cancel?.let { a ->
        ConfirmDialog(stringResource(R.string.client_cancel_title), stringResource(R.string.client_cancel_body, a.serviceName, Fmt.dayAndTime(a.startsAt, tz)),
            stringResource(R.string.appt_action_cancel), onConfirm = { vm.cancel(a.id) }, onDismiss = { cancel = null }, destructive = true)
    }
}

/** Perfil del cliente: cuenta, negocios, notificaciones, ajustes y sesión. */
@Composable
fun ClientProfileScreen(app: AppViewModel, vm: ClientViewModel, onNavigate: (String) -> Unit, settings: SettingsViewModel = koinViewModel()) {
    val profile by settings.profile.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    TabScaffold(title = stringResource(R.string.tab_profile)) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.readableWidth()) {
                Column(Modifier.fillMaxWidth().padding(Space.l), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(profile?.displayName ?: "?", profile?.avatarUrl, size = 80.dp)
                    Text(profile?.displayName ?: stringResource(R.string.settings_your_account), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Space.m))
                    Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RowGroup(stringResource(R.string.client_my_businesses), rows = ui.businesses.map { b -> @Composable {
                    ListItem(
                        leadingContent = { BusinessLogo(if (b.id == ui.selected?.id) ui.logo else null, b.tradeName, size = 36.dp) },
                        headlineContent = { Text(b.tradeName) },
                        supportingContent = { Text(pluralStringResource(R.plurals.points, b.points, b.points)) },
                        trailingContent = { if (b.id == ui.selected?.id) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { vm.select(b) },
                    )
                } } + listOf<@Composable () -> Unit>({ NavRow(stringResource(R.string.client_add_business), Icons.Outlined.AddBusiness, { onNavigate("directory") }) }))
                RowGroup(stringResource(R.string.more_app), rows = listOf(
                    { NavRow(stringResource(R.string.notifications_title), Icons.Outlined.Notifications, { onNavigate("notifications") }) },
                    { NavRow(stringResource(R.string.settings_title), Icons.Outlined.Settings, { onNavigate("settings") }) },
                    { NavRow(stringResource(R.string.help_title), Icons.AutoMirrored.Outlined.HelpOutline, { onNavigate("help") }) },
                ))
                Spacer(Modifier.height(Space.xxl))
            }
        }
    }
}

/** Mis negocios: cambiar de negocio, agregar otro o quitarlo de la lista. */
@Composable
fun MyBusinessesScreen(vm: ClientViewModel, onBack: () -> Unit, onAdd: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var leaving by remember { mutableStateOf<BusinessCard?>(null) }
    DetailScaffold(title = stringResource(R.string.client_my_businesses), onBack = onBack, floatingActionButton = {
        ExtendedFloatingActionButton(onClick = onAdd, icon = { Icon(Icons.Outlined.AddBusiness, null) }, text = { Text(stringResource(R.string.client_add_business)) })
    }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(bottom = 96.dp)) {
            items(ui.businesses, key = { it.id }) { b ->
                ListItem(
                    leadingContent = { BusinessLogo(if (b.id == ui.selected?.id) ui.logo else null, b.tradeName) },
                    headlineContent = { Text(b.tradeName) },
                    supportingContent = {
                        Text(listOfNotNull(b.membership?.planName, pluralStringResource(R.plurals.points, b.points, b.points)).joinToString(" · "))
                    },
                    trailingContent = {
                        IconButton(onClick = { leaving = b }) { Icon(Icons.Outlined.Close, stringResource(R.string.client_leave)) }
                    },
                    modifier = Modifier.clickable { vm.select(b); onBack() },
                )
            }
        }
    }
    leaving?.let { b ->
        ConfirmDialog(stringResource(R.string.client_leave_title), stringResource(R.string.client_leave_body, b.tradeName),
            stringResource(R.string.client_leave), onConfirm = { vm.leave(b.id) }, onDismiss = { leaving = null }, destructive = true)
    }
}
