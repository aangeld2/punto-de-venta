package com.vendofacil.app.ui.clients

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.Money
import com.vendofacil.app.data.remote.ClientDetailDto
import com.vendofacil.app.data.remote.LedgerDto
import com.vendofacil.app.data.remote.MembershipDto
import com.vendofacil.app.data.remote.PlanDto
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.code
import com.vendofacil.app.ui.components.AppointmentStatusPill
import com.vendofacil.app.ui.components.Avatar
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.DateBlock
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.ErrorState
import com.vendofacil.app.ui.components.Figure
import com.vendofacil.app.ui.components.IconBadge
import com.vendofacil.app.ui.components.Label
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.Pill
import com.vendofacil.app.ui.components.ProgressDots
import com.vendofacil.app.ui.components.SectionHeader
import com.vendofacil.app.ui.components.SoftDivider
import com.vendofacil.app.ui.components.TabScaffold
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.LocalExtendedColors
import com.vendofacil.app.ui.theme.Space
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import org.koin.androidx.compose.koinViewModel

/** Clientes: búsqueda, membresía vigente, puntos y cómo invitar (código del negocio). */
@Composable
fun ClientsScreen(onOpen: (String) -> Unit, vm: ClientsViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val inviteText = ui.joinCode?.let { stringResource(R.string.clients_invite_text, it) }
    val shareTitle = stringResource(R.string.clients_invite)

    TabScaffold(title = stringResource(R.string.tab_clients), actions = {
        if (inviteText != null) IconButton(onClick = {
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, inviteText) }
            context.startActivity(Intent.createChooser(send, shareTitle))
        }) { Icon(Icons.Outlined.PersonAdd, shareTitle) }
    }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(bottom = Space.xxl)) {
            item {
                OutlinedTextField(ui.query, vm::setQuery, placeholder = { Text(stringResource(R.string.clients_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) }, singleLine = true, shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s))
                ui.joinCode?.let { code ->
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s)) {
                        Row(Modifier.padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.clients_code_label), style = MaterialTheme.typography.labelLarge)
                                Text(code, style = MaterialTheme.typography.headlineSmall, letterSpacing = 4.sp)
                                Text(stringResource(R.string.clients_code_help), style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(Icons.Outlined.QrCode2, null, Modifier.size(32.dp))
                        }
                    }
                }
            }
            when {
                ui.loading && ui.items.isEmpty() -> item { LoadingState() }
                ui.error != null && ui.items.isEmpty() -> item { ErrorState(apiErrorText(ui.error), { vm.load() }) }
                ui.items.isEmpty() -> item {
                    EmptyState(Icons.Outlined.Groups, stringResource(R.string.clients_empty_title), stringResource(R.string.clients_empty_body))
                }
                else -> items(ui.items, key = { it.clientId }) { c ->
                    ListItem(
                        leadingContent = { Avatar(c.name, c.avatarUrl) },
                        headlineContent = { Text(c.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(c.membership?.let { stringResource(R.string.clients_membership_until, it.planName, Fmt.dateMedium(Fmt.parseDate(it.endsOn))) }
                                ?: stringResource(R.string.clients_no_membership), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(pluralStringResource(R.plurals.points, c.points, c.points), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                                if (c.upcoming > 0) Text(pluralStringResource(R.plurals.upcoming_count, c.upcoming, c.upcoming), style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        modifier = Modifier.clickable { onOpen(c.clientId) },
                    )
                }
            }
        }
    }
}

/** Ficha del cliente: membresía, puntos, visitas, citas y notas privadas. */
@Composable
fun ClientDetailScreen(clientId: String, onBack: () -> Unit, onBook: (String) -> Unit, onPlans: () -> Unit, vm: ClientDetailViewModel = koinViewModel()) {
    LaunchedEffect(clientId) { vm.load(clientId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(ui.message) { ui.message?.let { snackbar.showSnackbar(context.getString(it)); vm.consumeMessage() } }
    var assign by remember { mutableStateOf(false) }
    var points by remember { mutableStateOf<Boolean?>(null) }   // true = sumar, false = canjear
    var cancel by remember { mutableStateOf<MembershipDto?>(null) }
    val d = ui.detail
    // Cada visita registrada en esta pantalla muestra una palomita en la tarjeta del cliente.
    var stamped by remember { mutableIntStateOf(0) }
    LaunchedEffect(ui.message) { if (ui.message == R.string.client_visit_recorded) stamped++ }

    DetailScaffold(title = d?.name ?: "", onBack = onBack, snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = { onBook(clientId) }, icon = { Icon(Icons.Outlined.EditCalendar, null) },
            text = { Text(stringResource(R.string.agenda_new)) }) }) { padding ->
        if (d == null) {
            Box(Modifier.padding(padding)) { if (ui.error != null) ErrorState(apiErrorText(ui.error), vm::refresh) else LoadingState() }
            return@DetailScaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                ClientStampCard(d, stamped, working = ui.working, onStamp = vm::recordVisit, onRedeem = { points = false },
                    modifier = Modifier.padding(Space.l))
                ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR, Modifier.padding(horizontal = Space.l)) }

                SectionHeader(stringResource(R.string.client_membership), action = {
                    TextButton(onClick = { if (ui.plans.isEmpty()) onPlans() else assign = true }) {
                        Text(stringResource(if (d.membership == null) R.string.client_assign else R.string.client_renew))
                    }
                })
                val m = d.membership
                if (m == null) Text(stringResource(R.string.clients_no_membership), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.l))
                else MembershipCard(m, Modifier.padding(horizontal = Space.l), onCancel = { cancel = m })
            }
            item { SectionHeader(stringResource(R.string.client_appointments)) }
            if (d.appointments.isEmpty()) item { Muted(stringResource(R.string.client_no_appointments)) }
            items(d.appointments.take(10), key = { it.id }) { a ->
                ListItem(
                    leadingContent = { DateBlock(Fmt.at(a.startsAt, null).toLocalDate(), Modifier.width(48.dp).padding(vertical = 0.dp)) },
                    headlineContent = { Text(a.serviceName) },
                    supportingContent = { Text(Fmt.time(a.startsAt, null)) },
                    trailingContent = { AppointmentStatusPill(a.status) },
                )
            }
            item { SectionHeader(stringResource(R.string.client_points_history), action = {
                TextButton(onClick = { points = true }) { Text(stringResource(R.string.client_add_points)) }
            }) }
            if (d.ledger.isEmpty()) item { Muted(stringResource(R.string.client_no_points)) }
            items(d.ledger.take(15)) { l -> LedgerRow(l) }
            item {
                SectionHeader(stringResource(R.string.client_notes))
                var notes by rememberSaveable(d.notes) { mutableStateOf(d.notes.orEmpty()) }
                OutlinedTextField(notes, { notes = it.take(300) }, placeholder = { Text(stringResource(R.string.client_notes_hint)) },
                    supportingText = { Text("${notes.length}/300") }, modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l))
                TextButton(onClick = { vm.saveNotes(notes) }, enabled = notes != d.notes.orEmpty(), modifier = Modifier.padding(horizontal = Space.s)) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (assign) PlanPickerDialog(ui.plans, onPick = { vm.assign(it.id); assign = false }, onDismiss = { assign = false })
    points?.let { add -> PointsDialog(add, max = d?.points ?: 0, onConfirm = { n, note -> if (add) vm.addPoints(n, note) else vm.redeem(n, note) }, onDismiss = { points = null }) }
    cancel?.let { m -> ConfirmDialog(stringResource(R.string.client_cancel_membership_title), stringResource(R.string.client_cancel_membership_body, m.planName),
        stringResource(R.string.client_cancel_membership), onConfirm = { vm.cancelMembership(m.id) }, onDismiss = { cancel = null }, destructive = true) }
}

/**
 * Tarjeta del cliente: foto y nombre arriba, separador, y abajo sus puntos y visitas con el botón principal
 * "Registrar visita". Al registrarla aparece una palomita verde en la esquina.
 */
@Composable
private fun ClientStampCard(d: ClientDetailDto, stamped: Int, working: Boolean, onStamp: () -> Unit, onRedeem: () -> Unit, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.large
    Box(modifier) {
        Panel(Modifier.fillMaxWidth(), shape = shape) {
            Row(Modifier.height(96.dp).padding(horizontal = Space.xl), verticalAlignment = Alignment.CenterVertically) {
                Avatar(d.name, d.avatarUrl, size = 56.dp)
                Column(Modifier.padding(start = Space.l).weight(1f)) {
                    Text(d.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.client_since, Fmt.dateMedium(d.joinedAt, null)), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            SoftDivider(Modifier.padding(horizontal = Space.l))
            Column(Modifier.padding(Space.xl), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                Row {
                    Figure(stringResource(R.string.client_points), d.points.toString(), Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
                    Figure(stringResource(R.string.client_visits), d.visits.size.toString(), Modifier.weight(1f))
                }
                d.email?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    Button(onClick = onStamp, enabled = !working, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.AddTask, null, Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.client_record_visit))
                    }
                    OutlinedButton(onClick = onRedeem, enabled = !working && d.points > 0, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.client_redeem))
                    }
                }
            }
        }
        if (stamped > 0) key(stamped) {
            IconBadge(Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 20.dp), size = 56.dp, tint = MaterialTheme.colorScheme.tertiary, pop = true) {
                Icon(Icons.Filled.Check, null, Modifier.size(28.dp))
            }
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.l))
}

/**
 * Membresía: arriba el plan con su insignia de vigencia; abajo los días restantes en grande y,
 * si el plan tiene visitas contadas (hasta 20), un punto por visita usada.
 */
@Composable
fun MembershipCard(m: MembershipDto, modifier: Modifier = Modifier, onCancel: (() -> Unit)? = null) {
    val today = LocalDate.now()
    val ends = Fmt.parseDate(m.endsOn)
    val daysLeft = ChronoUnit.DAYS.between(today, ends).coerceAtLeast(0)
    val ext = LocalExtendedColors.current
    val soon = daysLeft <= 3
    val shape = MaterialTheme.shapes.large
    Panel(modifier.fillMaxWidth(), shape = shape) {
        Row(Modifier.height(88.dp).padding(horizontal = Space.xl), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(stringResource(R.string.client_membership))
                Text(m.planName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconBadge(size = 48.dp, tint = if (soon) ext.warning else MaterialTheme.colorScheme.tertiary) {
                Icon(if (soon) Icons.Outlined.HourglassBottom else Icons.Filled.Check, null, Modifier.size(24.dp))
            }
        }
        SoftDivider(Modifier.padding(horizontal = Space.l))
        Column(Modifier.padding(Space.xl), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Figure(stringResource(R.string.membership_left_label), daysLeft.toString(), Modifier.weight(1f),
                    color = if (soon) ext.onWarningContainer else MaterialTheme.colorScheme.onSurface)
                Column(horizontalAlignment = Alignment.End) {
                    Label(stringResource(R.string.membership_until_label))
                    Text(Fmt.dateMedium(ends), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (soon) Pill(stringResource(R.string.membership_ends_soon), ext.warningContainer, ext.onWarningContainer)
            val total = m.visitsIncluded
            when {
                total == null -> Text(stringResource(R.string.membership_unlimited), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                total in 1..20 -> {
                    Label(stringResource(R.string.membership_visits, m.visitsUsed, total))
                    ProgressDots(filled = m.visitsUsed, total = total)
                }
                else -> {
                    Label(stringResource(R.string.membership_visits, m.visitsUsed, total))
                    LinearProgressIndicator(progress = { (m.visitsUsed.toFloat() / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                }
            }
            m.benefits?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (onCancel != null) TextButton(onClick = onCancel, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.client_cancel_membership)) }
        }
    }
}

@Composable
fun LedgerRow(l: LedgerDto) {
    val positive = l.delta > 0
    ListItem(
        leadingContent = { Icon(if (positive) Icons.Outlined.AddCircleOutline else Icons.Outlined.RemoveCircleOutline, null,
            tint = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) },
        headlineContent = { Text(l.note ?: stringResource(when (l.reason) { "visit" -> R.string.points_reason_visit; "redeem" -> R.string.points_reason_redeem; else -> R.string.points_reason_adjust })) },
        supportingContent = { Text(Fmt.dateMedium(l.createdAt, null)) },
        trailingContent = { Text((if (positive) "+" else "") + l.delta, style = MaterialTheme.typography.titleMedium,
            color = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) },
    )
}

@Composable
private fun PlanPickerDialog(plans: List<PlanDto>, onPick: (PlanDto) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.CardMembership, null) },
        title = { Text(stringResource(R.string.client_assign_title)) },
        text = {
            Column {
                plans.forEach { p ->
                    ListItem(
                        headlineContent = { Text(p.name) },
                        supportingContent = { Text(planSummary(p)) },
                        trailingContent = { Text(Money.format(p.priceCents), style = MaterialTheme.typography.labelLarge) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable { onPick(p) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun planSummary(p: PlanDto): String = listOfNotNull(
    pluralStringResource(R.plurals.days, p.durationDays, p.durationDays),
    p.visitsIncluded?.let { pluralStringResource(R.plurals.visits, it, it) } ?: stringResource(R.string.membership_unlimited),
).joinToString(" · ")

@Composable
private fun PointsDialog(add: Boolean, max: Int, onConfirm: (Int, String) -> Unit, onDismiss: () -> Unit) {
    var qty by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val n = qty.toIntOrNull()?.takeIf { it > 0 && (add || it <= max) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Stars, null) },
        title = { Text(stringResource(if (add) R.string.client_add_points else R.string.client_redeem)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                if (!add) Text(pluralStringResource(R.plurals.points_available, max, max), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(qty, { qty = it.filter(Char::isDigit).take(6) }, label = { Text(stringResource(R.string.client_points)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(note, { note = it.take(120) }, label = { Text(stringResource(R.string.field_note)) }, singleLine = true)
            }
        },
        confirmButton = { TextButton(enabled = n != null, onClick = { onConfirm(n!!, note); onDismiss() }) { Text(stringResource(R.string.action_apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
