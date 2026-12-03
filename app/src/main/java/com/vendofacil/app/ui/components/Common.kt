package com.vendofacil.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import com.valentinilk.shimmer.shimmer
import com.vendofacil.app.R
import com.vendofacil.app.core.StockLevel
import com.vendofacil.app.ui.code
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.LocalExtendedColors
import com.vendofacil.app.ui.theme.Motion
import com.vendofacil.app.ui.theme.Space
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay

/** Foto del producto o, si no tiene, su inicial sobre un contenedor tonal. */
@Composable
fun ProductImage(path: String?, name: String, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.medium
    if (path != null) {
        AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.clip(shape))
    } else {
        Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Foto de perfil de Google o iniciales en un círculo tonal. */
@Composable
fun Avatar(name: String, url: String?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" }
    Box(modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        Text(initials, style = if (size >= 56.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer)
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
    }
}

/** Logotipo del negocio (archivo local) o su inicial. */
@Composable
fun BusinessLogo(path: String?, name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        if (path != null) AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        else Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

enum class SyncState { SYNCED, PENDING, OFFLINE, ERROR }

/** Estado de la copia en la nube: ícono y texto (no solo color). */
@Composable
fun SyncIndicator(state: SyncState, pending: Int, modifier: Modifier = Modifier) {
    val (icon, label, tint) = when (state) {
        SyncState.SYNCED -> Triple(Icons.Filled.CloudDone, stringResource(R.string.sync_state_synced), MaterialTheme.colorScheme.onSurfaceVariant)
        SyncState.PENDING -> Triple(Icons.Filled.CloudSync, pluralStringResource(R.plurals.sync_state_pending, pending, pending), MaterialTheme.colorScheme.onSurfaceVariant)
        SyncState.OFFLINE -> Triple(Icons.Filled.CloudOff, stringResource(R.string.sync_state_offline), MaterialTheme.colorScheme.onSurfaceVariant)
        SyncState.ERROR -> Triple(Icons.Filled.ErrorOutline, stringResource(R.string.sync_state_error), MaterialTheme.colorScheme.error)
    }
    Icon(icon, contentDescription = label, tint = tint, modifier = modifier.padding(Space.m))
}

/** Pantalla vacía: ícono en círculo tonal, título que enseña qué va aquí y la acción para empezar. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.xxl, vertical = Space.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBadge(size = 88.dp, tint = MaterialTheme.colorScheme.primary) { Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp)) }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space.xl))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Space.s).widthIn(max = 360.dp))
        if (action != null) Button(onClick = onAction, modifier = Modifier.padding(top = Space.xl).heightIn(min = 48.dp)) { Text(action) }
    }
}

/** Carga: siluetas con brillo en el lugar del contenido (no un círculo girando en medio de la nada). */
@Composable
fun LoadingState(modifier: Modifier = Modifier, rows: Int = 4) {
    val label = stringResource(R.string.loading)
    // Brillo suave que recorre las siluetas (compose-shimmer); sin brillo si el sistema quitó las animaciones.
    val shine = if (Motion.reduced()) Modifier else Modifier.shimmer()
    Column(modifier.fillMaxWidth().then(shine).padding(Space.l).semantics { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(Space.m)) {
        repeat(rows) { i ->
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(Space.l),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                Column(Modifier.padding(start = Space.l).weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Box(Modifier.fillMaxWidth(if (i % 2 == 0) 0.6f else 0.45f).height(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                    Box(Modifier.fillMaxWidth(0.3f).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
                }
            }
        }
    }
}

/** Error al cargar datos en línea, con reintento. */
@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    EmptyState(Icons.Filled.WifiOff, stringResource(R.string.error_title), message, stringResource(R.string.action_retry), onRetry)
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() },
                colors = if (destructive) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors()) {
                Text(confirm)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Existencias como etiqueta tonal: agotado (error), pocas (aviso), normal. */
@Composable
fun StockLabel(level: StockLevel, stock: Long?, modifier: Modifier = Modifier) {
    if (level == StockLevel.NOT_TRACKED || stock == null) return
    val ext = LocalExtendedColors.current
    // Texto de color, sin píldora: al lado del precio, una caja más saturaría la tarjeta.
    val (color, text) = when (level) {
        StockLevel.OUT -> MaterialTheme.colorScheme.error to stringResource(R.string.stock_out)
        StockLevel.LOW -> ext.warning to stringResource(R.string.stock_low, stock)
        else -> MaterialTheme.colorScheme.onSurfaceVariant to stringResource(R.string.stock_left, stock)
    }
    Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, modifier = modifier)
}

/** Etiqueta de estado: píldora tonal con el texto en el color del rol. */
@Composable
fun Pill(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Surface(color = container, contentColor = content, shape = CircleShape, modifier = modifier) {
        Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/** Estado de una cita: píldora tonal del color del estado ("Confirmada", "Atendida"…). */
@Composable
fun AppointmentStatusPill(status: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalExtendedColors.current
    val (bg, fg, label) = when (status) {
        "pending" -> Triple(ext.warningContainer, ext.onWarningContainer, R.string.appt_status_pending)
        "confirmed" -> Triple(cs.primaryContainer, cs.onPrimaryContainer, R.string.appt_status_confirmed)
        "in_progress" -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, R.string.appt_status_in_progress)
        "completed" -> Triple(cs.tertiaryContainer, cs.onTertiaryContainer, R.string.appt_status_completed)
        "no_show" -> Triple(cs.surfaceContainerHighest, cs.onSurfaceVariant, R.string.appt_status_no_show)
        else -> Triple(cs.errorContainer, cs.onErrorContainer, R.string.appt_status_cancelled)
    }
    Surface(color = bg, contentColor = fg, shape = CircleShape, modifier = modifier) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/** Encabezado de sección: título mediano con acción opcional a la derecha. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = Space.l, end = if (action != null) Space.s else Space.l, top = Space.l),
        verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
        action?.invoke()
    }
}

/** Ancho de lectura cómodo en tabletas: el contenido no pasa de 840 dp y queda centrado. */
fun Modifier.readableWidth(): Modifier = this.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 840.dp)

/** Cifra destacada en una tarjeta: etiqueta y número grande tabular. */
@Composable
fun MetricCard(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Panel(modifier.semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(end = Space.xs))
                Label(label)
            }
            Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

enum class BannerTone { INFO, WARNING, ERROR }

/** Aviso en la pantalla: tira tonal con filo de color a la izquierda, ícono y acción opcional. */
@Composable
fun Banner(text: String, tone: BannerTone = BannerTone.INFO, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalExtendedColors.current
    val (bg, fg, edge, icon) = when (tone) {
        BannerTone.INFO -> listOf(cs.secondaryContainer, cs.onSecondaryContainer, cs.secondary, Icons.Outlined.Info)
        BannerTone.WARNING -> listOf(ext.warningContainer, ext.onWarningContainer, ext.warning, Icons.Outlined.WarningAmber)
        BannerTone.ERROR -> listOf(cs.errorContainer, cs.onErrorContainer, cs.error, Icons.Outlined.ErrorOutline)
    }
    bg as Color; fg as Color; edge as Color; icon as ImageVector
    Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(bg).drawBehind { drawRect(edge, size = size.copy(width = 4.dp.toPx())) }
        .padding(start = Space.l, end = Space.s, top = Space.m, bottom = Space.m).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = fg, modifier = Modifier.weight(1f).padding(horizontal = Space.m))
        if (action != null) TextButton(onClick = onAction, colors = ButtonDefaults.textButtonColors(contentColor = fg)) { Text(action) }
    }
}

/** Pantalla de una pestaña principal: barra superior M3 que se eleva (tono) al desplazar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabScaffold(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = navigationIcon, actions = actions, scrollBehavior = scroll,
                colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer))
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = snackbarHost,
        // La barra de navegación del sistema ya la cubre la navegación adaptable.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        content = content,
    )
}

/** Pantalla de detalle: barra superior con "Volver". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = actions, scrollBehavior = scroll,
            )
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = snackbarHost,
        bottomBar = bottomBar,
        content = content,
    )
}

/** Fila de lista que alterna un interruptor: toda la fila es el objetivo táctil. */
@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, supporting: String? = null, icon: ImageVector? = null, enabled: Boolean = true) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (supporting != null) { { Text(supporting) } } else null,
        leadingContent = if (icon != null) { { Icon(icon, contentDescription = null) } } else null,
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    )
}

/** Fila que abre otra pantalla. */
@Composable
fun NavRow(title: String, icon: ImageVector, onClick: () -> Unit, supporting: String? = null, trailing: (@Composable () -> Unit)? = null) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (supporting != null) { { Text(supporting) } } else null,
        leadingContent = {
            Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        trailingContent = { if (trailing != null) trailing() else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/**
 * Grupo de filas en una tarjeta (como en los ajustes del teléfono): título pequeño arriba y las filas juntas,
 * separadas por líneas finas que empiezan después del ícono.
 */
@Composable
fun RowGroup(title: String?, modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>) {
    Column(modifier.padding(horizontal = Space.l)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = Space.l, top = Space.xl, bottom = Space.s).semantics { heading() })
        Panel(Modifier.fillMaxWidth()) {
            rows.forEachIndexed { i, row ->
                if (i > 0) SoftDivider(Modifier.padding(start = 68.dp))
                row()
            }
        }
    }
}

/** Selector de opciones de una lista (menú desplegable expuesto de M3). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownField(label: String, options: List<T>, selected: T?, optionLabel: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected?.let(optionLabel).orEmpty(), onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(optionLabel(o)) }, onClick = { onSelect(o); open = false },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding)
            }
        }
    }
}

/** Diálogo de fecha de M3. Devuelve la fecha elegida (zona UTC del selector). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerSheet(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) { DatePicker(state = state) }
}

/** Mensaje de error del servidor (código) en palabras. */
@Composable
fun apiErrorText(code: String?): String = stringResource(when (code) {
    "slot_taken" -> R.string.err_slot_taken
    "too_soon" -> R.string.err_too_soon
    "too_far" -> R.string.err_too_far
    "outside_hours" -> R.string.err_outside_hours
    "too_many_appointments" -> R.string.err_too_many_appointments
    "booking_disabled" -> R.string.err_booking_disabled
    "service_not_bookable" -> R.string.err_service_not_bookable
    "staff_unavailable" -> R.string.err_staff_unavailable
    "code_not_found" -> R.string.err_code_not_found
    "code_required" -> R.string.err_code_required
    "own_business" -> R.string.err_own_business
    "not_a_member" -> R.string.err_not_a_member
    "not_enough_points" -> R.string.err_not_enough_points
    "promotion_limit" -> R.string.err_promotion_limit
    "plan_not_found" -> R.string.err_plan_not_found
    "already_closed" -> R.string.err_already_closed
    "not_allowed" -> R.string.err_not_allowed
    "network" -> R.string.err_network
    "server_misconfigured" -> R.string.err_payments_not_ready
    else -> R.string.err_generic
})

/** Recarga periódica solo mientras la pantalla está visible (datos en vivo: agenda, horarios libres). */
@Composable
fun PollWhileVisible(intervalMs: Long = 30_000, block: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val current by rememberUpdatedState(block)
    LaunchedEffect(lifecycle) {
        var first = true
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Al volver a la pantalla (de otra pantalla o de otra app) se recarga de inmediato, sin esperar el intervalo.
            if (!first) current()
            first = false
            while (true) { delay(intervalMs); current() }
        }
    }
}
