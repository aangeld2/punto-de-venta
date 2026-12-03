package com.vendofacil.app.ui.subscription

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.AccessPolicy
import com.vendofacil.app.data.remote.PriceDto
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.Pill
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.more.subscriptionStateText
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Space
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Currency
import java.util.Locale
import kotlin.math.max
import org.koin.androidx.compose.koinViewModel

/** Abre una página de Stripe en una pestaña personalizada (o el navegador). */
fun openInBrowser(context: Context, url: String) {
    runCatching { CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(url)) }
        .onFailure { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

/** Suscripción mensual del negocio, cobrada con Stripe (tarjeta, OXXO u otros medios que actives en Stripe). */
@Composable
fun SubscriptionScreen(onClose: () -> Unit, vm: SubscriptionViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var leftToStripe by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.open.collect { url -> leftToStripe = true; openInBrowser(context, url) } }
    // Al volver de Stripe se vuelve a leer el estado.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (leftToStripe) { leftToStripe = false; vm.refresh() } }
    val entitled = status?.isEntitled == true
    LaunchedEffect(entitled, ui.refreshed) { if (entitled && ui.refreshed) onClose() }

    DetailScaffold(title = stringResource(R.string.sub_screen_title), onBack = onClose) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).readableWidth().widthIn(max = 560.dp).padding(Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.l)) {
            Panel(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.padding(Space.xl), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Icon(Icons.Outlined.WorkspacePremium, null, Modifier.size(40.dp))
                    Text(stringResource(R.string.sub_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    when {
                        ui.loadingPrice -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        ui.price?.amount != null -> Text(stringResource(R.string.sub_price_per_month, formatPrice(ui.price!!)), style = MaterialTheme.typography.displaySmall)
                        else -> Unit
                    }
                    val trial = ui.price?.trialDays ?: 0
                    if (trial > 0 && (status == null || status?.state == "none"))
                        Pill(stringResource(R.string.sub_trial_info, trial), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    Text(stringResource(R.string.sub_renewal_info), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Column {
                Benefit(Icons.Outlined.CalendarMonth, R.string.sub_benefit_agenda)
                Benefit(Icons.Outlined.Groups, R.string.sub_benefit_clients)
                Benefit(Icons.Outlined.PointOfSale, R.string.sub_benefit_sales)
                Benefit(Icons.Outlined.CloudDone, R.string.sub_benefit_backup)
            }
            val s = status
            if (s != null && s.state != "none") {
                val expiryLine = s.expiresAt?.let { exp ->
                    val d = Fmt.dateMedium(Instant.ofEpochMilli(exp).atZone(ZoneId.systemDefault()).toLocalDate())
                    stringResource(if (s.state == "active" && s.autoRenewing) R.string.sub_renews_on else R.string.sub_access_until, d)
                }
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Info, null) },
                    headlineContent = { Text(stringResource(subscriptionStateText(s.state))) },
                    supportingContent = if (expiryLine != null) { { Text(expiryLine) } } else null,
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clip(MaterialTheme.shapes.large),
                )
                if (AccessPolicy.needsPaymentFix(s.state)) Banner(stringResource(R.string.sub_fix_payment), BannerTone.WARNING)
            }
            ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR) }
            if (!entitled) {
                Button(onClick = vm::subscribe, enabled = !ui.working, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    if (ui.working) CircularProgressIndicator(Modifier.size(24.dp), color = LocalContentColor.current, strokeWidth = 3.dp)
                    else {
                        val trial = ui.price?.trialDays ?: 0
                        Text(if (trial > 0 && (s == null || s.state == "none")) stringResource(R.string.sub_start_trial, trial)
                             else stringResource(R.string.sub_subscribe), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (s != null && s.state != "none") {
                FilledTonalButton(onClick = vm::manage, enabled = !ui.working, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.sub_manage))
                }
            }
            TextButton(onClick = vm::refresh, enabled = !ui.working, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.sub_restore))
            }
            Text(stringResource(R.string.sub_stripe_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Benefit(icon: ImageVector, text: Int) {
    ListItem(leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }, headlineContent = { Text(stringResource(text)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
}

/** Precio de Stripe (centavos) en la moneda del precio. */
fun formatPrice(p: PriceDto): String {
    val amount = (p.amount ?: 0) / 100.0
    val nf = NumberFormat.getCurrencyInstance(Locale.getDefault())
    runCatching { nf.currency = Currency.getInstance(p.currency.uppercase()) }
    return nf.format(amount)
}
