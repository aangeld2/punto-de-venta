package com.vendofacil.app.ui.agenda

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.Money
import com.vendofacil.app.data.remote.AppointmentDto
import com.vendofacil.app.data.remote.SlotDto
import com.vendofacil.app.data.remote.StaffDto
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.AppointmentStatusPill
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.DatePickerSheet
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.DropdownField
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.ErrorState
import com.vendofacil.app.ui.components.IconBadge
import com.vendofacil.app.ui.components.LeadCard
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.PollWhileVisible
import com.vendofacil.app.ui.components.TabScaffold
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.pressClick
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Space
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.koin.androidx.compose.koinViewModel

/** Agenda del dueño: semana, citas del día y cambio de estado (confirmada, atendiendo, completada…). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(onNew: () -> Unit, onOpenClient: (String) -> Unit, vm: AgendaViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var selected by remember { mutableStateOf<AppointmentDto?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    PollWhileVisible(intervalMs = 15_000) { vm.refresh(silent = true) }
    val message = ui.message?.let { apiErrorText(it) }
    LaunchedEffect(message) { if (message != null) { snackbar.showSnackbar(message); vm.consumeMessage() } }
    val today = Fmt.today(ui.timezone)

    TabScaffold(
        title = stringResource(R.string.tab_agenda),
        actions = {
            if (ui.day != today) TextButton(onClick = vm::today) { Text(stringResource(R.string.agenda_today)) }
            IconButton(onClick = { pickDate = true }) { Icon(Icons.Outlined.CalendarMonth, stringResource(R.string.agenda_pick_date)) }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onNew, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.agenda_new)) })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().readableWidth()) {
            WeekStrip(ui, today, onSelect = vm::select, onShift = vm::shiftWeek)
            val items = ui.on(ui.day)
            Text(Fmt.dayLong(ui.day), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = Space.l, end = Space.l, top = Space.m).semantics { heading() })
            Text(pluralStringResource(R.plurals.agenda_count, items.count { it.status != "cancelled" }, items.count { it.status != "cancelled" }),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.l))
            when {
                ui.loading && ui.week.isEmpty() -> LoadingState()
                ui.error != null && ui.week.isEmpty() -> ErrorState(apiErrorText(ui.error), vm::reload)
                items.isEmpty() -> EmptyState(Icons.Outlined.EventAvailable, stringResource(R.string.agenda_empty_title),
                    stringResource(R.string.agenda_empty_body), stringResource(R.string.agenda_empty_action), onNew)
                else -> LazyColumn(contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.m, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    items(items, key = { it.id }) { a -> AppointmentCard(a, ui.timezone) { selected = a } }
                }
            }
        }
    }

    selected?.let { a ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { selected = null }, sheetState = sheet) {
            AppointmentActions(a, ui.timezone,
                onStatus = { s -> vm.setStatus(a.id, s); selected = null },
                onClient = { selected = null; onOpenClient(a.clientId) })
        }
    }
    if (pickDate) DatePickerSheet(ui.day, onPick = vm::select, onDismiss = { pickDate = false })
}

/** Semana (lunes a domingo) con el número de citas de cada día. */
@Composable
private fun WeekStrip(ui: AgendaUi, today: LocalDate, onSelect: (LocalDate) -> Unit, onShift: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.xs, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.agenda_prev_week)) }
        (0L..6L).forEach { i ->
            val d = ui.weekStart.plusDays(i)
            val count = ui.on(d).count { it.status != "cancelled" }
            val isSel = d == ui.day
            val cs = MaterialTheme.colorScheme
            Column(
                Modifier.weight(1f).pressClick({ onSelect(d) }, onClickLabel = Fmt.dayLong(d), shape = MaterialTheme.shapes.medium)
                    .background(when { isSel -> cs.primary; d == today -> cs.secondaryContainer; else -> Color.Transparent })
                    .padding(vertical = Space.s),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(d.format(DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault())), style = MaterialTheme.typography.labelMedium,
                    color = if (isSel) cs.onPrimary else cs.onSurfaceVariant)
                Text(d.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium,
                    color = when { isSel -> cs.onPrimary; d == today -> cs.onSecondaryContainer; else -> cs.onSurface })
                Box(Modifier.padding(top = Space.xs).size(6.dp).clip(CircleShape)
                    .background(when { count == 0 -> Color.Transparent; isSel -> cs.onPrimary; else -> cs.tertiary }))
            }
        }
        IconButton(onClick = { onShift(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.agenda_next_week)) }
    }
}

/**
 * Cita: hora a la izquierda | servicio, cliente, profesional y estado.
 * Las atendidas llevan una palomita verde; las canceladas se ven atenuadas y tachadas.
 */
@Composable
private fun AppointmentCard(a: AppointmentDto, tz: String, onClick: () -> Unit) {
    val cancelled = a.status == "cancelled" || a.status == "no_show"
    val cs = MaterialTheme.colorScheme
    Box(Modifier.alpha(if (cancelled) 0.6f else 1f)) {
        LeadCard(
            lead = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = Space.l)) {
                    Text(Fmt.time(a.startsAt, tz), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black), color = cs.primary)
                    Text(Fmt.time(a.endsAt, tz), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            },
            onClick = onClick,
        ) {
            Text(a.serviceName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textDecoration = if (a.status == "cancelled") TextDecoration.LineThrough else null, modifier = Modifier.padding(end = 40.dp))
            Text(listOfNotNull(a.clientName, a.staffName).joinToString(" · "), style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.xs)) {
                AppointmentStatusPill(a.status)
                if (a.priceCents > 0) Text(Money.format(a.priceCents), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            }
            a.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2) }
        }
        if (a.status == "completed") IconBadge(Modifier.align(Alignment.TopEnd).padding(Space.m), size = 36.dp, tint = MaterialTheme.colorScheme.tertiary) {
            Icon(Icons.Filled.Check, null, Modifier.size(20.dp))
        }
    }
}

/** Acciones de una cita en una hoja inferior. */
@Composable
private fun AppointmentActions(a: AppointmentDto, tz: String, onStatus: (String) -> Unit, onClient: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = Space.xl)) {
        Text(a.serviceName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = Space.xl))
        Text(Fmt.dayAndTime(a.startsAt, tz) + " – " + Fmt.time(a.endsAt, tz), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.xl, vertical = Space.xs))
        Row(Modifier.padding(horizontal = Space.xl, vertical = Space.s)) { AppointmentStatusPill(a.status) }
        HorizontalDivider(Modifier.padding(vertical = Space.s), color = MaterialTheme.colorScheme.outlineVariant)
        val open = a.status !in setOf("completed", "cancelled")
        if (open && a.status != "confirmed") Action(Icons.Outlined.CheckCircle, R.string.appt_action_confirm) { onStatus("confirmed") }
        if (open && a.status != "in_progress") Action(Icons.Outlined.PlayCircle, R.string.appt_action_start) { onStatus("in_progress") }
        if (open) Action(Icons.Outlined.TaskAlt, R.string.appt_action_complete) { onStatus("completed") }
        if (open && a.status != "no_show") Action(Icons.Outlined.PersonOff, R.string.appt_action_no_show) { onStatus("no_show") }
        if (open) Action(Icons.Outlined.Cancel, R.string.appt_action_cancel, destructive = true) { onStatus("cancelled") }
        Action(Icons.Outlined.Person, R.string.appt_action_client, onClick = onClient)
    }
}

@Composable
private fun Action(icon: ImageVector, label: Int, destructive: Boolean = false, onClick: () -> Unit) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    ListItem(
        leadingContent = { Icon(icon, null, tint = color) },
        headlineContent = { Text(stringResource(label), color = color) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = Space.s),
    )
}

/** El dueño agenda una cita: cliente → servicio → profesional → día → horario libre. */
@Composable
fun NewAppointmentScreen(clientId: String?, onDone: () -> Unit, vm: NewAppointmentViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(clientId, ui.loading) { if (!ui.loading) vm.preselectClient(clientId) }
    LaunchedEffect(ui.done) { if (ui.done) onDone() }
    var pickDate by remember { mutableStateOf(false) }

    DetailScaffold(title = stringResource(R.string.agenda_new), onBack = onDone, bottomBar = {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Button(onClick = vm::save, enabled = ui.clientId != null && ui.serviceId != null && ui.slot != null && !ui.saving,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(Space.l).height(56.dp)) {
                Text(stringResource(R.string.agenda_book_action))
            }
        }
    }) { padding ->
        if (ui.loading) { LoadingState(Modifier.padding(padding)); return@DetailScaffold }
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            if (ui.clients.isEmpty()) Banner(stringResource(R.string.agenda_no_clients), BannerTone.INFO)
            if (ui.services.isEmpty()) Banner(stringResource(R.string.agenda_no_services), BannerTone.WARNING)
            DropdownField(stringResource(R.string.field_client), ui.clients, ui.clients.firstOrNull { it.clientId == ui.clientId }, { it.name }, { vm.setClient(it.clientId) })
            DropdownField(stringResource(R.string.field_service), ui.services, ui.services.firstOrNull { it.id == ui.serviceId },
                { it.name + " · " + Fmt.duration(it.durationMinutes ?: 0) }, { vm.setService(it.id) })
            if (ui.staff.isNotEmpty()) {
                val any = StaffDto(id = "", name = stringResource(R.string.staff_any))
                DropdownField(stringResource(R.string.field_staff), listOf(any) + ui.staff, ui.staff.firstOrNull { it.id == ui.staffId } ?: any,
                    { it.name }, { vm.setStaff(it.id.ifEmpty { null }) })
            }
            OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(Fmt.dayLong(ui.date))
            }
            SlotGrid(ui.slots, ui.slot, ui.timezone, ui.loadingSlots, ui.serviceId != null, onPick = vm::setSlot)
            OutlinedTextField(ui.note, vm::setNote, label = { Text(stringResource(R.string.field_note)) }, modifier = Modifier.fillMaxWidth())
            ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR) }
        }
    }
    if (pickDate) DatePickerSheet(ui.date, onPick = vm::setDate, onDismiss = { pickDate = false })
}

/** Horarios libres como chips; el elegido queda marcado. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlotGrid(slots: List<SlotDto>, selected: SlotDto?, tz: String, loading: Boolean, ready: Boolean, onPick: (SlotDto) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(stringResource(R.string.slots_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        when {
            !ready -> Text(stringResource(R.string.slots_pick_service), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            slots.isEmpty() -> Text(stringResource(R.string.slots_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                slots.forEach { s ->
                    FilterChip(selected = selected?.startsAt == s.startsAt, onClick = { onPick(s) },
                        label = { Text(Fmt.time(s.startsAt, tz)) },
                        leadingIcon = if (selected?.startsAt == s.startsAt) { { Icon(Icons.Filled.Check, null, Modifier.size(FilterChipDefaults.IconSize)) } } else null)
                }
            }
        }
    }
}
