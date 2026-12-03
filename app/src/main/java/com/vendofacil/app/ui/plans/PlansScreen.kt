package com.vendofacil.app.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.Money
import com.vendofacil.app.data.remote.PlanDto
import com.vendofacil.app.ui.clients.planSummary
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.Pill
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Space
import org.koin.androidx.compose.koinViewModel

/** Planes de membresía: precio, vigencia en días, visitas incluidas y beneficios. */
@Composable
fun PlansScreen(onBack: () -> Unit, vm: PlansViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<PlanDto?>(null) }
    var creating by remember { mutableStateOf(false) }

    DetailScaffold(title = stringResource(R.string.plans_title), onBack = onBack, floatingActionButton = {
        ExtendedFloatingActionButton(onClick = { creating = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.plans_add)) })
    }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(start = Space.l, end = Space.l, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s)) {
            item {
                Text(stringResource(R.string.plans_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Space.l))
                ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR) }
            }
            when {
                ui.loading -> item { LoadingState() }
                ui.items.isEmpty() -> item { EmptyState(Icons.Outlined.CardMembership, stringResource(R.string.plans_empty_title), stringResource(R.string.plans_empty_body)) }
                else -> items(ui.items, key = { it.id }) { p ->
                    Panel(Modifier.fillMaxWidth().alpha(if (p.active) 1f else 0.6f), onClick = { editing = p }) {
                        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(Money.format(p.priceCents), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(planSummary(p), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            p.benefits?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            if (!p.active) Pill(stringResource(R.string.plans_inactive), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    if (creating || editing != null) PlanDialog(editing, onSave = { p -> vm.save(p, isNew = editing == null); editing = null; creating = false },
        onDismiss = { editing = null; creating = false })
}

@Composable
private fun PlanDialog(p: PlanDto?, onSave: (PlanDto) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(p?.name.orEmpty()) }
    var price by remember { mutableStateOf(p?.let { Money.toInput(it.priceCents) }.orEmpty()) }
    var days by remember { mutableStateOf((p?.durationDays ?: 30).toString()) }
    var visits by remember { mutableStateOf(p?.visitsIncluded?.toString().orEmpty()) }
    var benefits by remember { mutableStateOf(p?.benefits.orEmpty()) }
    var active by remember { mutableStateOf(p?.active ?: true) }
    val priceCents = Money.parse(price)
    val dayCount = days.toIntOrNull()?.takeIf { it in 1..730 }
    val visitCount = visits.takeIf { it.isNotBlank() }?.toIntOrNull()
    val visitsOk = visits.isBlank() || (visitCount != null && visitCount in 1..999)
    val valid = name.isNotBlank() && priceCents != null && dayCount != null && visitsOk
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (p == null) R.string.plans_add else R.string.plans_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.field_name)) },
                    placeholder = { Text(stringResource(R.string.plans_name_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(price, { price = it }, label = { Text(stringResource(R.string.field_price)) }, prefix = { Text("$") }, singleLine = true,
                    isError = price.isNotBlank() && priceCents == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(days, { days = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.plans_days)) },
                    supportingText = { Text(stringResource(R.string.plans_days_help)) }, isError = dayCount == null, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(visits, { visits = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.plans_visits)) },
                    supportingText = { Text(stringResource(R.string.plans_visits_help)) }, isError = !visitsOk, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(benefits, { benefits = it.take(300) }, label = { Text(stringResource(R.string.plans_benefits)) },
                    placeholder = { Text(stringResource(R.string.plans_benefits_hint)) }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().toggleable(value = active, role = Role.Switch, onValueChange = { active = it }).padding(vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.plans_active), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.plans_active_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = active, onCheckedChange = null)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(PlanDto(id = p?.id ?: "", name = name, benefits = benefits, priceCents = priceCents ?: 0, durationDays = dayCount ?: 30,
                    visitsIncluded = visitCount, active = active))
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
