package com.vendofacil.app.ui.settings

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.BuildConfig
import com.vendofacil.app.R
import com.vendofacil.app.core.Grid
import com.vendofacil.app.data.repo.RoleRepository
import com.vendofacil.app.locale.AppLanguage
import com.vendofacil.app.ui.asString
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.NavRow
import com.vendofacil.app.ui.components.SectionHeader
import com.vendofacil.app.ui.components.SwitchRow
import com.vendofacil.app.ui.components.SyncState
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.main.AppViewModel
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Space
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.update
import org.koin.androidx.compose.koinViewModel

/**
 * Ajustes de la app. El dueño ve además la venta (botones, sonido, corte del día) y el respaldo;
 * ambos roles ven idioma, modo de uso, información, sesión y eliminación de la cuenta.
 */
@Composable
fun SettingsScreen(app: AppViewModel, onBack: () -> Unit, onNavigate: (String) -> Unit, vm: SettingsViewModel = koinViewModel()) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val role by app.roleValue.collectAsStateWithLifecycle()
    val sync by app.sync.collectAsStateWithLifecycle()
    val owner = role != RoleRepository.CLIENT
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    var confirmSignOut by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }
    var switchDialog by remember { mutableStateOf(false) }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val shareTitle = stringResource(R.string.export_title)
    LaunchedEffect(Unit) { vm.share.collect { context.startActivity(Intent.createChooser(it, shareTitle)) } }

    DetailScaffold(title = stringResource(R.string.settings_title), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.readableWidth()) {
                if (owner) {
                    SectionHeader(stringResource(R.string.settings_button_size))
                    var level by remember(prefs.buttonSize) { mutableFloatStateOf(prefs.buttonSize.toFloat()) }
                    val labels = stringArrayResource(R.array.button_sizes)
                    Column(Modifier.padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        Text(labels[(level.toInt() - Grid.MIN_LEVEL).coerceIn(0, labels.lastIndex)], style = MaterialTheme.typography.bodyLarge)
                        Slider(value = level, onValueChange = { level = it }, valueRange = Grid.MIN_LEVEL.toFloat()..Grid.MAX_LEVEL.toFloat(), steps = 3,
                            onValueChangeFinished = { vm.update { it.copy(buttonSize = level.toInt()) } })
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                            repeat(2) {
                                Surface(color = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary, shape = CircleShape,
                                    modifier = Modifier.width((Grid.minCellDp(level.toInt()) * 0.6f).dp).height((Grid.minCellDp(level.toInt()) * 0.3f).dp.coerceAtLeast(40.dp))) {
                                    Box(contentAlignment = Alignment.Center) { Text(stringResource(R.string.sell_button), style = MaterialTheme.typography.labelLarge) }
                                }
                            }
                        }
                    }

                    SectionHeader(stringResource(R.string.settings_sales))
                    CutoffPicker(prefs.cutoffMinutes) { m -> vm.update { it.copy(cutoffMinutes = m) } }
                    SwitchRow(stringResource(R.string.settings_sound), prefs.soundEnabled, { v -> vm.update { it.copy(soundEnabled = v) } }, icon = Icons.AutoMirrored.Outlined.VolumeUp)
                    SwitchRow(stringResource(R.string.settings_vibration), prefs.vibrationEnabled, { v -> vm.update { it.copy(vibrationEnabled = v) } }, icon = Icons.Outlined.Vibration)
                    SwitchRow(stringResource(R.string.settings_keep_screen_on), prefs.keepScreenOn, { v -> vm.update { it.copy(keepScreenOn = v) } }, icon = Icons.Outlined.WbSunny)
                    SwitchRow(stringResource(R.string.settings_photos_wifi), prefs.photosWifiOnly, { v -> vm.update { it.copy(photosWifiOnly = v) } }, icon = Icons.Outlined.Wifi)

                    SectionHeader(stringResource(R.string.settings_backup))
                    ListItem(
                        headlineContent = { Text(stringResource(when (sync.state) {
                            SyncState.SYNCED -> R.string.sync_state_synced; SyncState.PENDING -> R.string.sync_state_pending_short
                            SyncState.OFFLINE -> R.string.sync_state_offline; SyncState.ERROR -> R.string.sync_state_error
                        })) },
                        supportingContent = {
                            Text(lastSync?.let { stringResource(R.string.settings_last_backup, dateFormat.format(Date(it))) } ?: stringResource(R.string.settings_no_backup))
                        },
                        leadingContent = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                        trailingContent = { if (ui.syncing || ui.exporting) CircularProgressIndicator(Modifier.size(24.dp)) },
                    )
                    Row(Modifier.padding(horizontal = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        FilledTonalButton(onClick = vm::syncNow, enabled = !ui.syncing) { Text(stringResource(R.string.settings_sync_now)) }
                        OutlinedButton(onClick = vm::exportCsv, enabled = !ui.exporting) { Text(stringResource(R.string.export_title)) }
                    }
                    ui.message?.let { Text(it.asString(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s)) }
                }

                SectionHeader(stringResource(R.string.settings_general))
                val langNames = stringArrayResource(R.array.language_names)
                NavRow(stringResource(R.string.settings_language), Icons.Outlined.Language, { languageDialog = true },
                    langNames[AppLanguage.supported.indexOf(AppLanguage.current()).coerceAtLeast(0)])
                NavRow(stringResource(if (owner) R.string.settings_use_as_client else R.string.settings_use_as_owner),
                    if (owner) Icons.Outlined.Face else Icons.Outlined.Storefront, { switchDialog = true },
                    stringResource(if (owner) R.string.settings_use_as_client_help else R.string.settings_use_as_owner_help))

                SectionHeader(stringResource(R.string.settings_info))
                NavRow(stringResource(R.string.legal_privacy), Icons.Outlined.Policy, { uri.openUri(BuildConfig.PRIVACY_URL) })
                NavRow(stringResource(R.string.legal_terms), Icons.Outlined.Description, { uri.openUri(BuildConfig.TERMS_URL) })
                NavRow(stringResource(R.string.licenses_title), Icons.Outlined.Code, { onNavigate("licenses") })
                Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s))

                HorizontalDivider(Modifier.padding(vertical = Space.s), color = MaterialTheme.colorScheme.outlineVariant)
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_sign_out)) },
                    leadingContent = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                    modifier = Modifier.clickable { confirmSignOut = true },
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.delete_account)) },
                    leadingContent = { Icon(Icons.Outlined.DeleteForever, contentDescription = null) },
                    colors = ListItemDefaults.colors(headlineColor = MaterialTheme.colorScheme.error, leadingIconColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.clickable { deleteDialog = true },
                )
                Spacer(Modifier.height(Space.xl))
            }
        }
    }

    if (languageDialog) {
        val names = stringArrayResource(R.array.language_names)
        AlertDialog(
            onDismissRequest = { languageDialog = false },
            icon = { Icon(Icons.Outlined.Language, null) },
            title = { Text(stringResource(R.string.settings_language)) },
            text = {
                Column(Modifier.selectableGroup()) {
                    AppLanguage.supported.forEachIndexed { i, tag ->
                        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).selectable(selected = AppLanguage.current() == tag, role = Role.RadioButton,
                            onClick = { languageDialog = false; vm.setLanguage(tag) }).padding(vertical = Space.m, horizontal = Space.s),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = AppLanguage.current() == tag, onClick = null)
                            Text(names[i], Modifier.padding(start = Space.m), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { languageDialog = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }

    if (switchDialog) ConfirmDialog(
        stringResource(if (owner) R.string.settings_use_as_client else R.string.settings_use_as_owner),
        stringResource(if (owner) R.string.switch_to_client_body else R.string.switch_to_owner_body),
        stringResource(R.string.action_switch),
        onConfirm = { app.switchRole(if (owner) RoleRepository.CLIENT else RoleRepository.OWNER); onBack() },
        onDismiss = { switchDialog = false },
    )

    if (confirmSignOut) ConfirmDialog(stringResource(R.string.sign_out_title), stringResource(R.string.sign_out_body),
        stringResource(R.string.settings_sign_out), onConfirm = vm::requestSignOut, onDismiss = { confirmSignOut = false })

    ui.unsyncedOnSignOut?.let { n ->
        ConfirmDialog(stringResource(R.string.sign_out_unsynced_title), stringResource(R.string.sign_out_unsynced_body, n),
            stringResource(R.string.sign_out_anyway), onConfirm = vm::confirmSignOutLosingChanges, onDismiss = vm::dismissUnsynced, destructive = true)
    }

    if (deleteDialog) {
        var typed by remember { mutableStateOf("") }
        val word = stringResource(R.string.delete_confirm_word)
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            icon = { Icon(Icons.Outlined.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Text(stringResource(R.string.delete_body))
                    if (owner) Text(stringResource(R.string.delete_subscription_warning), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    OutlinedTextField(typed, { typed = it }, label = { Text(stringResource(R.string.delete_type_word, word)) }, singleLine = true)
                    if (ui.deleting) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = typed.trim().equals(word, ignoreCase = true) && !ui.deleting, onClick = vm::deleteAccount,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleteDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** Hora en que empieza el día de ventas (para negocios que cierran después de medianoche). */
@Composable
private fun CutoffPicker(minutes: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_cutoff)) },
        supportingContent = { Text(stringResource(R.string.settings_cutoff_help)) },
        leadingContent = { Icon(Icons.Outlined.Bedtime, contentDescription = null) },
        trailingContent = {
            Box {
                OutlinedButton(onClick = { open = true }) { Text("%02d:00".format(minutes / 60)) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    (0..23).forEach { h -> DropdownMenuItem(text = { Text("%02d:00".format(h)) }, onClick = { onChange(h * 60); open = false }) }
                }
            }
        },
    )
}
