package com.vendofacil.app.ui.business

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stars
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.Contrast
import com.vendofacil.app.core.Hours
import com.vendofacil.app.core.HoursError
import com.vendofacil.app.data.images.ImageStore
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.BusinessLogo
import com.vendofacil.app.ui.components.ColorPickerDialog
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.CropDialog
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.DropdownField
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.SectionHeader
import com.vendofacil.app.ui.components.SwitchRow
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Brand
import com.vendofacil.app.ui.theme.Space
import com.vendofacil.app.ui.theme.VendoTheme
import java.time.ZoneId
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

private fun colorOf(hex: String): Color? = Contrast.parseHex(hex)?.let { Color(0xFF000000 or it.toLong()) }

/** Mi negocio: nombre, logotipo y colores, con vista previa real del tema que verán dueño y clientes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessScreen(onBack: () -> Unit, onHours: () -> Unit, vm: BusinessViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val images: ImageStore = koinInject()
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var toCrop by rememberSaveable { mutableStateOf<Uri?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) toCrop = cameraUri }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) toCrop = uri }

    DetailScaffold(title = stringResource(R.string.business_title), onBack = onBack, actions = {
        IconButton(onClick = { confirmReset = true }) { Icon(Icons.Outlined.RestartAlt, stringResource(R.string.business_reset)) }
    }) { padding ->
        if (!ui.loaded) return@DetailScaffold
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            OutlinedTextField(ui.tradeName, { v -> vm.update { it.copy(tradeName = v) } }, label = { Text(stringResource(R.string.business_trade_name)) },
                isError = ui.tradeName.trim().length > 60, supportingText = { Text("${ui.tradeName.trim().length}/60") },
                singleLine = true, modifier = Modifier.fillMaxWidth())

            Header(stringResource(R.string.business_logo))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                BusinessLogo(ui.logo, ui.tradeName.ifBlank { "?" }, size = 72.dp)
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        FilledTonalButton(onClick = {
                            val f = images.newCameraFile()
                            cameraUri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
                            takePicture.launch(cameraUri!!)
                        }) { Text(stringResource(R.string.photo_take)) }
                        OutlinedButton(onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text(stringResource(R.string.photo_gallery))
                        }
                    }
                    if (ui.logo != null) TextButton(onClick = vm::removeLogo) { Text(stringResource(R.string.business_logo_remove)) }
                    if (ui.savingLogo) LinearProgressIndicator(Modifier.width(120.dp))
                }
            }

            Header(stringResource(R.string.business_colors))
            Text(stringResource(R.string.business_palettes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                items(PALETTES) { p ->
                    val selected = p.primary.equals(ui.primary, true) && p.secondary.equals(ui.secondary, true)
                    val shape = MaterialTheme.shapes.large
                    Column(Modifier.clip(shape)
                        .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
                        .clickable(role = Role.Button) { vm.applyPalette(p) }.padding(Space.m), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(p.primary, p.secondary, p.accent).forEach { hex ->
                                Box(Modifier.size(26.dp).clip(CircleShape).background(colorOf(hex)!!).border(2.dp, MaterialTheme.colorScheme.surface, CircleShape))
                            }
                        }
                        Text(stringResource(p.name), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = Space.xs))
                    }
                }
            }
            ColorField(R.string.business_color_primary, ui.primary, vm.valid(ui.primary), vm.lowContrast(ui.primary)) { v -> vm.update { it.copy(primary = v) } }
            ColorField(R.string.business_color_secondary, ui.secondary, vm.valid(ui.secondary), vm.lowContrast(ui.secondary)) { v -> vm.update { it.copy(secondary = v) } }
            ColorField(R.string.business_color_accent, ui.accent, vm.valid(ui.accent), vm.lowContrast(ui.accent)) { v -> vm.update { it.copy(accent = v) } }
            ColorField(R.string.business_color_background, ui.background, vm.valid(ui.background), false) { v -> vm.update { it.copy(background = v) } }

            Header(stringResource(R.string.business_preview))
            BrandPreview(ui)

            if (ui.saved) Banner(stringResource(R.string.business_saved), BannerTone.INFO)
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.action_save)) }
            OutlinedButton(onClick = onHours, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.hours_title)) }
        }
    }
    toCrop?.let { uri -> CropDialog(uri, onDone = { rect -> vm.setLogo(uri, rect); toCrop = null }, onCancel = { toCrop = null }) }
    if (confirmReset) ConfirmDialog(stringResource(R.string.business_reset), stringResource(R.string.business_reset_body),
        stringResource(R.string.business_reset_action), onConfirm = vm::reset, onDismiss = { confirmReset = false }, destructive = true)
}

@Composable
private fun ColorField(label: Int, value: String, valid: Boolean, lowContrast: Boolean, onChange: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val title = stringResource(label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(colorOf(value) ?: MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable(onClickLabel = stringResource(R.string.color_pick)) { picking = true })
        OutlinedTextField(value, { onChange(it.trim().take(7)) }, label = { Text(title) }, singleLine = true,
            placeholder = { Text("#RRGGBB") }, isError = !valid,
            supportingText = {
                Text(when {
                    !valid -> stringResource(R.string.business_color_invalid)
                    lowContrast -> stringResource(R.string.business_color_low_contrast)
                    value.isBlank() -> stringResource(R.string.business_color_default)
                    else -> ""
                })
            },
            trailingIcon = {
                Row {
                    IconButton(onClick = { picking = true }) { Icon(Icons.Outlined.Palette, stringResource(R.string.color_pick)) }
                    if (value.isNotBlank()) IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Clear, stringResource(R.string.color_clear)) }
                }
            },
            modifier = Modifier.padding(start = Space.m).fillMaxWidth())
    }
    if (picking) ColorPickerDialog(title, value, onPick = onChange, onDismiss = { picking = false })
}

@Composable
private fun Header(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = Space.s).semantics { heading() })
}

/** Vista previa real: se dibuja dentro de un VendoTheme con la marca que se está editando. */
@Composable
private fun BrandPreview(ui: BrandUi) {
    fun hex(v: String) = v.trim().takeIf { it.isNotEmpty() && Contrast.parseHex(it) != null }
    val brand = Brand(hex(ui.primary), hex(ui.secondary), hex(ui.accent), hex(ui.background))
    Surface(shape = MaterialTheme.shapes.extraLarge, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        VendoTheme(brand, applySystemBars = false) {
            val cs = MaterialTheme.colorScheme
            Column(Modifier.background(cs.surface)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
                    BusinessLogo(ui.logo, ui.tradeName.ifBlank { stringResource(R.string.app_name) }, size = 32.dp)
                    Text(ui.tradeName.ifBlank { stringResource(R.string.app_name) }, style = MaterialTheme.typography.titleLarge, color = cs.onSurface,
                        maxLines = 1, modifier = Modifier.padding(start = Space.s))
                }
                Surface(color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l)) {
                    Column(Modifier.padding(Space.l)) {
                        Text(stringResource(R.string.sell_today), style = MaterialTheme.typography.labelLarge)
                        Text("$1,250.00", style = MaterialTheme.typography.headlineSmall)
                    }
                }
                Row(Modifier.padding(Space.l), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    Card(colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh), shape = MaterialTheme.shapes.large, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                            Text("$25.00", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = cs.secondary, contentColor = cs.onSecondary),
                                modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.sell_button)) }
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer),
                        shape = MaterialTheme.shapes.large, modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            Icon(Icons.Outlined.Stars, null)
                            Text("120", style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.client_points), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().background(cs.surfaceContainer).padding(vertical = Space.m), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Box(Modifier.size(64.dp, 32.dp).background(cs.secondaryContainer, CircleShape))
                    Box(Modifier.size(24.dp).background(cs.onSurfaceVariant.copy(alpha = 0.38f), CircleShape))
                    Box(Modifier.size(24.dp).background(cs.onSurfaceVariant.copy(alpha = 0.38f), CircleShape))
                }
            }
        }
    }
}

/** Horas cada 30 minutos; el cierre puede ser 24:00. */
private val TIMES = (0 until 48).map { "%02d:%02d".format(it / 2, (it % 2) * 30) }

private fun errorText(e: HoursError) = when (e) {
    HoursError.INVALID_DAY -> R.string.hours_err_day
    HoursError.CLOSED_WITH_INTERVALS -> R.string.hours_err_closed
    HoursError.NEEDS_INTERVAL -> R.string.hours_err_needs_interval
    HoursError.TOO_MANY -> R.string.hours_err_too_many
    HoursError.FORMAT -> R.string.hours_err_format
    HoursError.OPEN_AFTER_CLOSE -> R.string.hours_err_order
    HoursError.OVERLAP -> R.string.hours_err_overlap
}

/** Horario de atención (también define qué horarios pueden reservar los clientes). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HoursScreen(onBack: () -> Unit, vm: HoursViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val dayNames = stringArrayResource(R.array.week_days)
    var copyFrom by remember { mutableStateOf<Int?>(null) }

    DetailScaffold(title = stringResource(R.string.hours_title), onBack = onBack, bottomBar = {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Button(onClick = vm::save, enabled = Hours.isValid(ui.week), modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(Space.l).height(56.dp)) {
                Text(stringResource(if (ui.saved) R.string.business_saved else R.string.action_save))
            }
        }
    }) { padding ->
        if (!ui.loaded) return@DetailScaffold
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(stringResource(R.string.hours_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ui.week.forEach { d ->
                val error = Hours.dayError(d)
                Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .toggleable(value = !d.closed, role = Role.Switch, onValueChange = { vm.setOpen(d.day, it) }).padding(Space.xs),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(dayNames[d.day - 1], style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(stringResource(if (d.closed) R.string.hours_closed else R.string.hours_open), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = Space.s))
                            Switch(checked = !d.closed, onCheckedChange = null)
                        }
                        d.intervals.forEachIndexed { i, iv ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                                TimeButton(iv.open, TIMES) { vm.setTime(d.day, i, true, it) }
                                Text("–")
                                TimeButton(iv.close, TIMES.drop(1) + "24:00") { vm.setTime(d.day, i, false, it) }
                                IconButton(onClick = { vm.removeInterval(d.day, i) }) { Icon(Icons.Outlined.Close, stringResource(R.string.hours_remove_shift)) }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            if (!d.closed && d.intervals.size < 3) TextButton(onClick = { vm.addInterval(d.day) }) { Text(stringResource(R.string.hours_add_shift)) }
                            TextButton(onClick = { copyFrom = d.day }) { Text(stringResource(R.string.hours_copy_to)) }
                        }
                        error?.let { Text(stringResource(errorText(it)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            Header(stringResource(R.string.hours_timezone))
            DropdownField(stringResource(R.string.hours_timezone), (MEXICO_ZONES + ZoneId.systemDefault().id).distinct(), ui.timezone,
                { it.substringAfter('/').replace('_', ' ') }, vm::setTimezone)
        }
    }

    copyFrom?.let { from ->
        var targets by remember(from) { mutableStateOf(setOf<Int>()) }
        AlertDialog(
            onDismissRequest = { copyFrom = null },
            title = { Text(stringResource(R.string.hours_copy_title, dayNames[from - 1])) },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    (1..7).filter { it != from }.forEach { day ->
                        FilterChip(selected = day in targets, onClick = { targets = if (day in targets) targets - day else targets + day },
                            label = { Text(dayNames[day - 1]) },
                            leadingIcon = if (day in targets) { { Icon(Icons.Filled.Check, null, Modifier.size(FilterChipDefaults.IconSize)) } } else null)
                    }
                }
            },
            confirmButton = { TextButton(enabled = targets.isNotEmpty(), onClick = { vm.copyTo(from, targets); copyFrom = null }) { Text(stringResource(R.string.action_apply)) } },
            dismissButton = { TextButton(onClick = { copyFrom = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun TimeButton(value: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(value) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { t -> DropdownMenuItem(text = { Text(t) }, onClick = { onPick(t); open = false }) }
        }
    }
}

/** Reservas y directorio: código para unirse, aparecer en el catálogo, datos de contacto, puntos y reglas. */
@Composable
fun BookingSettingsScreen(onBack: () -> Unit, vm: BookingSettingsViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s = ui.settings
    val context = LocalContext.current
    val inviteText = stringResource(R.string.clients_invite_text, s.joinCode)
    val shareTitle = stringResource(R.string.clients_invite)

    DetailScaffold(title = stringResource(R.string.booking_title), onBack = onBack, bottomBar = {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Button(onClick = vm::save, enabled = !ui.loading && !ui.saving, modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(Space.l).height(56.dp)) {
                Text(stringResource(if (ui.saved) R.string.business_saved else R.string.action_save))
            }
        }
    }) { padding ->
        if (ui.loading) { LoadingState(Modifier.padding(padding)); return@DetailScaffold }
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth()) {
            ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR, Modifier.padding(Space.l)) }
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(Space.l)) {
                Column(Modifier.padding(Space.xl), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Text(stringResource(R.string.clients_code_label), style = MaterialTheme.typography.labelLarge)
                    Text(s.joinCode, style = MaterialTheme.typography.displaySmall, letterSpacing = 6.sp)
                    Text(stringResource(R.string.booking_code_help), style = MaterialTheme.typography.bodyMedium)
                    FilledTonalButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, inviteText) }
                        context.startActivity(Intent.createChooser(send, shareTitle))
                    }) {
                        Icon(Icons.Outlined.Share, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(shareTitle)
                    }
                }
            }
            SwitchRow(stringResource(R.string.booking_listed), s.listed, { v -> vm.update { it.copy(listed = v) } },
                stringResource(R.string.booking_listed_help), Icons.Outlined.TravelExplore)
            SwitchRow(stringResource(R.string.booking_enabled), s.bookingEnabled, { v -> vm.update { it.copy(bookingEnabled = v) } },
                stringResource(R.string.booking_enabled_help), Icons.Outlined.EventAvailable)

            SectionHeader(stringResource(R.string.booking_profile))
            Column(Modifier.padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedTextField(s.category.orEmpty(), { v -> vm.update { it.copy(category = v.take(40)) } }, label = { Text(stringResource(R.string.booking_category)) },
                    placeholder = { Text(stringResource(R.string.booking_category_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(s.description.orEmpty(), { v -> vm.update { it.copy(description = v.take(200)) } }, label = { Text(stringResource(R.string.booking_description)) },
                    supportingText = { Text("${s.description.orEmpty().length}/200") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(s.address.orEmpty(), { v -> vm.update { it.copy(address = v.take(120)) } }, label = { Text(stringResource(R.string.booking_address)) },
                    leadingIcon = { Icon(Icons.Outlined.Place, null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(s.phone.orEmpty(), { v -> vm.update { it.copy(phone = v.take(30)) } }, label = { Text(stringResource(R.string.booking_phone)) },
                    leadingIcon = { Icon(Icons.Outlined.Call, null) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            }

            SectionHeader(stringResource(R.string.booking_rules))
            Column(Modifier.padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                DropdownField(stringResource(R.string.booking_slot), listOf(10, 15, 20, 30, 45, 60), s.slotMinutes, { "$it min" }, { v -> vm.update { it.copy(slotMinutes = v) } })
                DropdownField(stringResource(R.string.booking_notice), listOf(0, 30, 60, 120, 240, 720, 1440), s.minNoticeMinutes,
                    { if (it == 0) context.getString(R.string.booking_notice_none) else Fmt.duration(it) }, { v -> vm.update { it.copy(minNoticeMinutes = v) } })
                DropdownField(stringResource(R.string.booking_ahead), listOf(7, 14, 30, 60, 90, 180), s.maxDaysAhead,
                    { context.resources.getQuantityString(R.plurals.days, it, it) }, { v -> vm.update { it.copy(maxDaysAhead = v) } })
            }

            SectionHeader(stringResource(R.string.booking_points))
            Column(Modifier.padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedTextField(s.pointsPerVisit.toString(), { v -> vm.update { it.copy(pointsPerVisit = v.filter(Char::isDigit).take(4).toIntOrNull()?.coerceAtMost(1000) ?: 0) } },
                    label = { Text(stringResource(R.string.booking_points_per_visit)) }, supportingText = { Text(stringResource(R.string.booking_points_help)) },
                    leadingIcon = { Icon(Icons.Outlined.Stars, null) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(Space.xl))
        }
    }
}
