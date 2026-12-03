package com.vendofacil.app.ui.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.AccessLevel
import com.vendofacil.app.core.Money
import com.vendofacil.app.data.local.SaleRow
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.theme.Space
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import org.koin.androidx.compose.koinViewModel

private val hourFormat = DateTimeFormatter.ofPattern("HH:mm")

/** Historial de ventas de un día, con anulación (las anuladas se ven tachadas y lo dicen). */
@Composable
fun HistoryScreen(level: AccessLevel, onBack: () -> Unit, vm: HistoryViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var toVoid by remember { mutableStateOf<SaleRow?>(null) }
    DetailScaffold(title = stringResource(R.string.history_title), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.readableWidth().padding(horizontal = Space.l, vertical = Space.s)) {
                Row(Modifier.fillMaxWidth().padding(Space.s), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = vm::previous) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.history_previous_day)) }
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (ui.day == ui.today) stringResource(R.string.sell_today) else Fmt.dayLong(LocalDate.ofEpochDay(ui.day)),
                            style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                        Text(Money.format(ui.totalCents), style = MaterialTheme.typography.headlineMedium)
                    }
                    IconButton(onClick = vm::next, enabled = ui.day < ui.today) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.history_next_day)) }
                }
            }
            if (ui.loaded && ui.rows.isEmpty()) {
                EmptyState(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.history_empty_title), stringResource(R.string.history_empty_body))
                return@Column
            }
            LazyColumn(Modifier.readableWidth()) {
                items(ui.rows, key = { it.id }) { r ->
                    val local = Instant.ofEpochMilli(r.soldAt).atOffset(ZoneOffset.ofTotalSeconds(r.tzOffsetMinutes * 60))
                    val deco = if (r.voided) TextDecoration.LineThrough else null
                    ListItem(
                        overlineContent = { Text(local.format(hourFormat), textDecoration = deco) },
                        headlineContent = { Text(stringResource(R.string.history_line, r.quantity, r.productName ?: stringResource(R.string.product_deleted)), textDecoration = deco) },
                        supportingContent = if (r.voided) { { Text(stringResource(R.string.history_voided), color = MaterialTheme.colorScheme.error) } } else null,
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(Money.format(r.quantity * r.unitPriceCents), style = MaterialTheme.typography.titleMedium, textDecoration = deco)
                                if (!r.voided && level == AccessLevel.FULL) TextButton(onClick = { toVoid = r }) { Text(stringResource(R.string.history_void)) }
                            }
                        },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
    toVoid?.let { r ->
        ConfirmDialog(stringResource(R.string.history_void_title),
            stringResource(R.string.history_void_body, r.productName ?: stringResource(R.string.product_deleted), Money.format(r.quantity * r.unitPriceCents)),
            stringResource(R.string.history_void), onConfirm = { vm.void(r.id) }, onDismiss = { toVoid = null }, destructive = true)
    }
}
