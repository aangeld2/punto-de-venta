package com.vendofacil.app.ui.sell

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.core.Grid
import com.vendofacil.app.core.Money
import com.vendofacil.app.core.Stock
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.BusinessLogo
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.Label
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.Pill
import com.vendofacil.app.ui.components.ProductImage
import com.vendofacil.app.ui.components.SoftDivider
import com.vendofacil.app.ui.components.StockLabel
import com.vendofacil.app.ui.components.SyncIndicator
import com.vendofacil.app.ui.components.TabScaffold
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.main.SyncStatus
import com.vendofacil.app.ui.theme.Emphasis
import com.vendofacil.app.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** Vender: un toque por venta, con total del día, deshacer y estado del respaldo. */
@Composable
fun SellScreen(
    sync: SyncStatus,
    onOpenSubscription: () -> Unit,
    onAddProduct: () -> Unit,
    vm: SellViewModel = koinViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val view = LocalView.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    var outOfStock by remember { mutableStateOf<ProductEntity?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is SellEvent.Sold -> {
                    if (ui.settings.vibrationEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (ui.settings.soundEnabled) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
                    snackbar.currentSnackbarData?.dismiss()
                    scope.launch {
                        val timer = launch { delay(5_000); snackbar.currentSnackbarData?.dismiss() }
                        val r = snackbar.showSnackbar(context.getString(R.string.sell_sold, e.productName),
                            actionLabel = context.getString(R.string.action_undo), duration = SnackbarDuration.Indefinite)
                        timer.cancel()
                        if (r == SnackbarResult.ActionPerformed) vm.undo(e.saleId)
                    }
                }
                SellEvent.NeedsSubscription -> onOpenSubscription()
                is SellEvent.ConfirmOutOfStock -> outOfStock = e.product
            }
        }
    }

    TabScaffold(
        title = ui.business.tradeName ?: stringResource(R.string.app_name),
        navigationIcon = {
            if (ui.business.logoLocalPath != null || ui.business.tradeName != null) {
                BusinessLogo(ui.business.logoLocalPath, ui.business.tradeName ?: "", Modifier.padding(start = Space.l, end = Space.xs), size = 32.dp)
            }
        },
        actions = { SyncIndicator(sync.state, sync.pending) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val columns = Grid.columns(minOf(maxWidth.value, 840f) - 32f, ui.settings.buttonSize)
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.readableWidth(),
                contentPadding = PaddingValues(start = Space.l, end = Space.l, top = 0.dp, bottom = Space.xxl),
                horizontalArrangement = Arrangement.spacedBy(Space.m),
                verticalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) { TodaySummary(ui) }
                if (ui.readOnly) item(span = { GridItemSpan(maxLineSpan) }) {
                    Banner(stringResource(R.string.sell_read_only), BannerTone.WARNING, action = stringResource(R.string.sub_subscribe), onAction = onOpenSubscription)
                }
                if (ui.loaded && ui.products.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.sell_empty_title), stringResource(R.string.sell_empty_body),
                        action = stringResource(R.string.sell_empty_action), onAction = onAddProduct)
                }
                items(ui.products, key = { it.id }) { p ->
                    ProductTile(p, ui.unitsToday[p.id] ?: 0L, if (p.trackStock) ui.stocks[p.id] ?: 0L else null, ui.readOnly) { vm.sell(p) }
                }
            }
        }
    }
    outOfStock?.let { p ->
        ConfirmDialog(stringResource(R.string.stock_out_title), stringResource(R.string.stock_out_body, p.name),
            stringResource(R.string.stock_out_sell_anyway), onConfirm = { vm.sellAnyway(p) }, onDismiss = { outOfStock = null })
    }
}

/**
 * Resumen del día en una línea, sin tarjeta: "Hoy", el total grande y cuántos se han vendido; a la derecha,
 * si hay horario, si el negocio está abierto. Un separador fino lo distingue de los productos.
 */
@Composable
private fun TodaySummary(ui: SellUi) {
    val units = ui.unitsToday.values.sum()
    Column(Modifier.fillMaxWidth().padding(bottom = Space.xs)) {
        Row(Modifier.fillMaxWidth().padding(top = Space.s, bottom = Space.l), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Label(stringResource(R.string.sell_today))
                Text(Money.format(ui.totalTodayCents), style = Emphasis.figure, maxLines = 1)
                Text(if (units == 0L) stringResource(R.string.sell_none) else pluralStringResource(R.plurals.units_sold, units.toInt(), units),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ui.openNow?.let { open ->
                Pill(stringResource(if (open) R.string.hours_open_now else R.string.hours_closed_now),
                    if (open) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    if (open) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    Modifier.padding(bottom = Space.xs))
            }
        }
        SoftDivider()
    }
}

/**
 * Producto para vender: toda la tarjeta es el botón (blanco grande, imposible de errar), con un "+" redondo
 * en la foto que lo indica. Se toca cientos de veces al día: solo se hunde un poco (0.97) y vibra, sin más
 * animación; si fue por error, el aviso trae "Deshacer". Lo vendido hoy es un número rosa en la esquina.
 */
@Composable
private fun ProductTile(p: ProductEntity, unitsToday: Long, stock: Long?, readOnly: Boolean, onSell: () -> Unit) {
    val soldToday = pluralStringResource(R.plurals.sold_today, unitsToday.toInt(), unitsToday)
    val sellLabel = stringResource(R.string.sell_action_label, p.name)
    val cs = MaterialTheme.colorScheme
    Panel(onClick = onSell, onClickLabel = sellLabel) {
        Column(Modifier.padding(Space.s)) {
            Box {
                ProductImage(p.photoLocalPath, p.name, Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                if (unitsToday > 0) Text("$unitsToday", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = cs.onPrimary,
                    modifier = Modifier.align(Alignment.TopStart).padding(Space.s).clip(CircleShape).background(cs.primary)
                        .padding(horizontal = Space.s, vertical = 2.dp).semantics { contentDescription = soldToday })
                if (!readOnly) Box(Modifier.align(Alignment.BottomEnd).padding(Space.s).size(36.dp).clip(CircleShape).background(cs.primary),
                    contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(20.dp)) }
            }
            Text(p.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = Space.xs, end = Space.xs, top = Space.s))
            Row(Modifier.padding(start = Space.xs, end = Space.xs, top = 2.dp, bottom = Space.xs), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Text(Money.format(p.priceCents), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                StockLabel(Stock.level(p.trackStock, stock, p.lowStockThreshold), stock)
            }
        }
    }
}
