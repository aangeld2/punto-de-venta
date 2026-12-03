package com.vendofacil.app.ui.staff

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.remote.StaffDto
import com.vendofacil.app.ui.components.Avatar
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.Pill
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Space
import org.koin.androidx.compose.koinViewModel

/** Personal: quién atiende y qué servicios da cada quien. Los clientes lo eligen al reservar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StaffScreen(onBack: () -> Unit, vm: StaffViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<StaffDto?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<StaffDto?>(null) }

    DetailScaffold(title = stringResource(R.string.staff_title), onBack = onBack, floatingActionButton = {
        ExtendedFloatingActionButton(onClick = { creating = true }, icon = { Icon(Icons.Filled.PersonAdd, null) }, text = { Text(stringResource(R.string.staff_add)) })
    }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Text(stringResource(R.string.staff_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Space.l))
                ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR, Modifier.padding(horizontal = Space.l)) }
            }
            when {
                ui.loading -> item { LoadingState() }
                ui.items.isEmpty() -> item { EmptyState(Icons.Outlined.Badge, stringResource(R.string.staff_empty_title), stringResource(R.string.staff_empty_body)) }
                else -> items(ui.items, key = { it.id }) { s ->
                    val names = s.serviceIds?.mapNotNull { id -> ui.services.firstOrNull { it.id == id }?.name }.orEmpty()
                    ListItem(
                        leadingContent = { Avatar(s.name, null) },
                        headlineContent = { Text(s.name) },
                        supportingContent = {
                            Text(listOfNotNull(s.title, if (names.isEmpty()) stringResource(R.string.staff_all_services) else names.joinToString(", "))
                                .joinToString(" · "), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = { if (!s.active) Pill(stringResource(R.string.staff_inactive), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant) },
                        modifier = Modifier.clickable { editing = s },
                    )
                }
            }
        }
    }
    if (creating || editing != null) {
        StaffDialog(editing, ui.services,
            onSave = { name, title, ids, active -> vm.save(editing?.id, name, title, ids, active); editing = null; creating = false },
            onDelete = editing?.let { s -> { deleting = s; editing = null } },
            onDismiss = { editing = null; creating = false })
    }
    deleting?.let { s -> ConfirmDialog(stringResource(R.string.staff_delete_title), stringResource(R.string.staff_delete_body, s.name),
        stringResource(R.string.action_delete), onConfirm = { vm.delete(s.id) }, onDismiss = { deleting = null }, destructive = true) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffDialog(s: StaffDto?, services: List<ProductEntity>, onSave: (String, String, List<String>, Boolean) -> Unit,
                        onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(s?.name.orEmpty()) }
    var title by remember { mutableStateOf(s?.title.orEmpty()) }
    var active by remember { mutableStateOf(s?.active ?: true) }
    var ids by remember { mutableStateOf(s?.serviceIds.orEmpty().toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (s == null) R.string.staff_add else R.string.staff_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.field_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(title, { title = it.take(40) }, label = { Text(stringResource(R.string.staff_role)) },
                    placeholder = { Text(stringResource(R.string.staff_role_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (services.isNotEmpty()) {
                    Text(stringResource(R.string.staff_services), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.staff_services_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        services.forEach { p ->
                            FilterChip(selected = p.id in ids, onClick = { ids = if (p.id in ids) ids - p.id else ids + p.id }, label = { Text(p.name) })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().toggleable(value = active, role = Role.Switch, onValueChange = { active = it }).padding(vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.staff_active), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = active, onCheckedChange = null)
                }
                if (onDelete != null) TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(R.string.action_delete))
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name, title, ids.toList(), active) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
