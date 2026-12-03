package com.vendofacil.app.ui.promotions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.LoadingState
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.SectionHeader
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.theme.Space
import org.koin.androidx.compose.koinViewModel

/** Promociones: se envían como notificación a todos los clientes (máximo 3 al día). */
@Composable
fun PromotionsScreen(onBack: () -> Unit, vm: PromotionsViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    LaunchedEffect(ui.sentTo) {
        ui.sentTo?.let { n ->
            title = ""; body = ""
            snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.promo_sent, n, n)); vm.consume()
        }
    }

    DetailScaffold(title = stringResource(R.string.promo_title), onBack = onBack, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), contentPadding = PaddingValues(bottom = Space.xxl)) {
            item {
                Panel(Modifier.fillMaxWidth().padding(Space.l), shape = MaterialTheme.shapes.extraLarge) {
                    Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Campaign, null)
                            Text(stringResource(R.string.promo_new), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Space.m))
                        }
                        Text(stringResource(R.string.promo_help), style = MaterialTheme.typography.bodyMedium)
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface)
                        OutlinedTextField(title, { title = it.take(60) }, label = { Text(stringResource(R.string.promo_field_title)) }, singleLine = true,
                            supportingText = { Text("${title.length}/60") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(body, { body = it.take(240) }, label = { Text(stringResource(R.string.promo_field_body)) }, minLines = 3,
                            supportingText = { Text("${body.length}/240") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                        ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR) }
                        Button(onClick = { confirm = true }, enabled = title.isNotBlank() && body.isNotBlank() && !ui.sending, modifier = Modifier.align(Alignment.End)) {
                            Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                            Text(stringResource(R.string.promo_send))
                        }
                    }
                }
                SectionHeader(stringResource(R.string.promo_sent_title))
            }
            when {
                ui.loading -> item { LoadingState() }
                ui.items.isEmpty() -> item {
                    Text(stringResource(R.string.promo_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Space.l))
                }
                else -> items(ui.items, key = { it.id }) { p ->
                    ListItem(
                        headlineContent = { Text(p.title) },
                        supportingContent = { Text(p.body, maxLines = 3, overflow = TextOverflow.Ellipsis) },
                        overlineContent = { Text(Fmt.dateMedium(p.createdAt, null) + " · " + pluralStringResource(R.plurals.recipients, p.recipients, p.recipients)) },
                    )
                }
            }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.promo_confirm_title), stringResource(R.string.promo_confirm_body),
        stringResource(R.string.promo_send), onConfirm = { vm.send(title, body) }, onDismiss = { confirm = false })
}
