package com.vendofacil.app.ui.more

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.CreditCardOff
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.AccessLevel
import com.vendofacil.app.core.AccessPolicy
import com.vendofacil.app.data.local.AccessEntity
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.Avatar
import com.vendofacil.app.ui.components.IconBadge
import com.vendofacil.app.ui.components.NavRow
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.RowGroup
import com.vendofacil.app.ui.components.SyncIndicator
import com.vendofacil.app.ui.components.TabScaffold
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.main.SyncStatus
import com.vendofacil.app.ui.settings.SettingsViewModel
import com.vendofacil.app.ui.theme.LocalExtendedColors
import com.vendofacil.app.ui.theme.Space
import java.time.Instant
import java.time.ZoneId
import org.koin.androidx.compose.koinViewModel

/** "Más" del dueño: cuenta, suscripción y el resto de las herramientas del negocio. */
@Composable
fun MoreScreen(sync: SyncStatus, level: AccessLevel, onNavigate: (String) -> Unit, vm: SettingsViewModel = koinViewModel()) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val access by vm.access.collectAsStateWithLifecycle()
    TabScaffold(title = stringResource(R.string.tab_more), actions = { SyncIndicator(sync.state, sync.pending) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(Modifier.readableWidth()) {
                ListItem(
                    headlineContent = { Text(profile?.displayName ?: stringResource(R.string.settings_your_account), style = MaterialTheme.typography.titleMedium) },
                    supportingContent = { Text(profile?.email.orEmpty()) },
                    leadingContent = { Avatar(profile?.displayName ?: "?", profile?.avatarUrl, size = 48.dp) },
                )
                SubscriptionSummary(access, level, onOpen = { onNavigate("subscription") }, modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s))

                RowGroup(stringResource(R.string.more_business), rows = listOf(
                    { NavRow(stringResource(R.string.business_title), Icons.Outlined.Storefront, { onNavigate("business") }, stringResource(R.string.business_subtitle)) },
                    { NavRow(stringResource(R.string.hours_title), Icons.Outlined.Schedule, { onNavigate("hours") }, stringResource(R.string.hours_subtitle)) },
                    { NavRow(stringResource(R.string.booking_title), Icons.Outlined.EventAvailable, { onNavigate("booking") }, stringResource(R.string.booking_subtitle)) },
                    { NavRow(stringResource(R.string.staff_title), Icons.Outlined.Badge, { onNavigate("staff") }, stringResource(R.string.staff_subtitle)) },
                    { NavRow(stringResource(R.string.plans_title), Icons.Outlined.CardMembership, { onNavigate("plans") }, stringResource(R.string.plans_subtitle)) },
                    { NavRow(stringResource(R.string.promo_title), Icons.Outlined.Campaign, { onNavigate("promotions") }, stringResource(R.string.promo_subtitle)) },
                ))
                RowGroup(stringResource(R.string.more_reports), rows = listOf(
                    { NavRow(stringResource(R.string.history_title), Icons.AutoMirrored.Outlined.ReceiptLong, { onNavigate("history") }, stringResource(R.string.history_subtitle)) },
                    { NavRow(stringResource(R.string.stats_title), Icons.Outlined.BarChart, { onNavigate("stats") }, stringResource(R.string.stats_subtitle)) },
                ))
                RowGroup(stringResource(R.string.more_app), rows = listOf(
                    { NavRow(stringResource(R.string.settings_title), Icons.Outlined.Settings, { onNavigate("settings") }, stringResource(R.string.settings_subtitle)) },
                    { NavRow(stringResource(R.string.notifications_title), Icons.Outlined.Notifications, { onNavigate("notifications") }, stringResource(R.string.notifications_subtitle)) },
                    { NavRow(stringResource(R.string.help_title), Icons.AutoMirrored.Outlined.HelpOutline, { onNavigate("help") }, stringResource(R.string.help_subtitle)) },
                ))
                Spacer(Modifier.height(Space.xxl))
            }
        }
    }
}

/** Estado de la suscripción en una tarjeta: activa, por vencer, con problema de pago o sin suscripción. */
@Composable
fun SubscriptionSummary(a: AccessEntity?, level: AccessLevel, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val ext = LocalExtendedColors.current
    val cs = MaterialTheme.colorScheme
    val problem = AccessPolicy.needsPaymentFix(a?.state)
    val active = a?.isEntitled == true && level == AccessLevel.FULL
    // Tarjeta neutra; el color va en el ícono: verde si está activa, ámbar si hay problema, principal si no hay.
    val iconTint = when { problem -> ext.warning; active -> cs.tertiary; else -> cs.primary }
    val date = a?.expiresAt?.let { Fmt.dateMedium(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()) }
    Panel(modifier.fillMaxWidth(), onClick = onOpen) {
      Column {
        Row(Modifier.padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(size = 44.dp, tint = iconTint) { Icon(if (problem) Icons.Outlined.CreditCardOff else Icons.Outlined.WorkspacePremium, null, Modifier.size(22.dp)) }
            Column(Modifier.weight(1f).padding(horizontal = Space.l)) {
                Text(stringResource(subscriptionStateText(a?.state)), style = MaterialTheme.typography.titleMedium)
                Text(when {
                    problem -> stringResource(R.string.sub_fix_payment)
                    active && date != null -> stringResource(if (a?.autoRenewing == true) R.string.sub_renews_on else R.string.sub_access_until, date)
                    else -> stringResource(R.string.sub_pitch_short)
                }, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
      }
    }
}

fun subscriptionStateText(state: String?): Int = when (state) {
    "active" -> R.string.sub_state_active; "in_grace" -> R.string.sub_state_in_grace; "on_hold" -> R.string.sub_state_on_hold
    "pending" -> R.string.sub_state_pending; "canceled" -> R.string.sub_state_canceled; "expired" -> R.string.sub_state_expired
    "paused" -> R.string.sub_state_paused; else -> R.string.sub_state_none
}
