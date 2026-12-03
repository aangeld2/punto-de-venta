package com.vendofacil.app.ui.notifications

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.SectionHeader
import com.vendofacil.app.ui.components.apiErrorText
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.data.local.SettingsEntity
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.SwitchRow
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Space
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private val SUMMARY_TIMES = (12 * 2 until 48).map { it * 30 }   // de 12:00 a 23:30

/** Notificaciones: el permiso se pide al activar un aviso; las de citas siempre llegan si hay permiso. */
@Composable
fun NotificationsScreen(onBack: () -> Unit, client: Boolean = false, vm: NotificationsViewModel = koinViewModel()) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val granted by vm.permission.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshPermission() }
    var pending by remember { mutableStateOf<((SettingsEntity) -> SettingsEntity)?>(null) }

    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.onPermissionResult(ok)
        if (ok) pending?.let { vm.update(it) }
        pending = null
    }
    fun enable(change: (SettingsEntity) -> SettingsEntity) {
        if (!granted && Build.VERSION.SDK_INT >= 33) { pending = change; request.launch(Manifest.permission.POST_NOTIFICATIONS) }
        else vm.update(change)
    }

    DetailScaffold(title = stringResource(R.string.notifications_title), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth()) {
            ReceivedSection(history, onRetry = vm::loadHistory)
            SectionHeader(stringResource(R.string.notifications_prefs))
            if (!granted) Banner(stringResource(R.string.notifications_permission_off), BannerTone.WARNING, Modifier.padding(Space.l),
                action = stringResource(if (Build.VERSION.SDK_INT >= 33) R.string.notifications_allow else R.string.notifications_open_settings),
                onAction = {
                    if (Build.VERSION.SDK_INT >= 33) request.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                })
            ListItem(
                leadingContent = { Icon(Icons.Outlined.EventAvailable, null) },
                headlineContent = { Text(stringResource(R.string.notifications_appointments)) },
                supportingContent = { Text(stringResource(if (client) R.string.notifications_appointments_help_client else R.string.notifications_appointments_help_owner)) },
            )
            if (!client) {
                SwitchRow(stringResource(R.string.notifications_subscription), prefs.pushSubscriptionAlerts,
                    { on -> if (on) enable { it.copy(pushSubscriptionAlerts = true) } else vm.update { it.copy(pushSubscriptionAlerts = false) } },
                    stringResource(R.string.notifications_subscription_help), Icons.Outlined.WorkspacePremium)
                SwitchRow(stringResource(R.string.notifications_daily), prefs.pushDailySummary,
                    { on -> if (on) enable { it.copy(pushDailySummary = true) } else vm.update { it.copy(pushDailySummary = false) } },
                    stringResource(R.string.notifications_daily_help), Icons.Outlined.Summarize)
                if (prefs.pushDailySummary) {
                    var open by remember { mutableStateOf(false) }
                    Row(Modifier.padding(horizontal = Space.l, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.notifications_daily_time), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Box {
                            OutlinedButton(onClick = { open = true }) { Text("%02d:%02d".format(prefs.pushSummaryMinutes / 60, prefs.pushSummaryMinutes % 60)) }
                            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                SUMMARY_TIMES.forEach { m ->
                                    DropdownMenuItem(text = { Text("%02d:%02d".format(m / 60, m % 60)) }, onClick = { vm.update { it.copy(pushSummaryMinutes = m) }; open = false })
                                }
                            }
                        }
                    }
                }
            }
            SwitchRow(stringResource(if (client) R.string.notifications_promotions else R.string.notifications_announcements), prefs.pushAnnouncements,
                { on -> if (on) enable { it.copy(pushAnnouncements = true) } else vm.update { it.copy(pushAnnouncements = false) } },
                stringResource(if (client) R.string.notifications_promotions_help else R.string.notifications_announcements_help), Icons.Outlined.Campaign)
            Text(stringResource(R.string.notifications_quiet_hours), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Space.l))
        }
    }
}

private const val HISTORY_PREVIEW = 10

/** Avisos recibidos: los de los últimos 90 días, aunque no hayan llegado al teléfono en su momento. */
@Composable
private fun ReceivedSection(ui: HistoryUi, onRetry: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    SectionHeader(stringResource(R.string.notifications_history))
    when {
        ui.loading -> LoadingState(rows = 3)
        ui.error != null && ui.items.isEmpty() -> Banner(apiErrorText(ui.error), BannerTone.WARNING, Modifier.padding(horizontal = Space.l),
            action = stringResource(R.string.action_retry), onAction = onRetry)
        ui.items.isEmpty() -> Text(stringResource(R.string.notifications_history_empty), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s))
        else -> {
            val zone = remember { java.time.ZoneId.systemDefault().id }
            (if (all) ui.items else ui.items.take(HISTORY_PREVIEW)).forEach { n ->
                ListItem(
                    leadingContent = { Icon(kindIcon(n.kind), null, tint = MaterialTheme.colorScheme.primary) },
                    overlineContent = { Text(Fmt.dayAndTime(n.createdAt, zone)) },
                    headlineContent = { Text(n.title) },
                    supportingContent = {
                        Column {
                            if (n.body.isNotBlank()) Text(n.body)
                            if (!n.delivered) Text(stringResource(R.string.notifications_not_delivered), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                )
            }
            if (!all && ui.items.size > HISTORY_PREVIEW) TextButton(onClick = { all = true }, modifier = Modifier.padding(horizontal = Space.s)) {
                Text(stringResource(R.string.notifications_history_more, ui.items.size - HISTORY_PREVIEW))
            }
        }
    }
}

private fun kindIcon(kind: String): ImageVector = when (kind) {
    "appointment", "reminder" -> Icons.Outlined.EventAvailable
    "daily_summary" -> Icons.Outlined.Summarize
    "subscription" -> Icons.Outlined.WorkspacePremium
    "membership" -> Icons.Outlined.CardMembership
    else -> Icons.Outlined.Campaign
}
