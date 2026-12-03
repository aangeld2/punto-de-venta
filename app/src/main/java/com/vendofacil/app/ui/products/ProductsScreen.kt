package com.vendofacil.app.ui.products

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.vendofacil.app.R
import com.vendofacil.app.core.AccessLevel
import com.vendofacil.app.core.Money
import com.vendofacil.app.core.ProductRules
import com.vendofacil.app.core.Stock
import com.vendofacil.app.data.images.ImageStore
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.ui.Fmt
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.ConfirmDialog
import com.vendofacil.app.ui.components.CropDialog
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.Pill
import com.vendofacil.app.ui.components.ProductImage
import com.vendofacil.app.ui.components.StockLabel
import com.vendofacil.app.ui.components.TabScaffold
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Space
import kotlin.math.min
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Catálogo: productos y servicios (los servicios con duración se pueden reservar). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(level: AccessLevel, onEdit: (String) -> Unit, onOpenSubscription: () -> Unit, vm: ProductsViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val chooser = stringResource(R.string.share_price_list)
    LaunchedEffect(Unit) { vm.share.collect { context.startActivity(Intent.createChooser(it, chooser)) } }
    val readOnly = level == AccessLevel.READ_ONLY
    val add = { if (readOnly) onOpenSubscription() else onEdit("new") }
    var restockFor by remember { mutableStateOf<ProductEntity?>(null) }
    var shareMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    TabScaffold(title = stringResource(R.string.tab_catalog), actions = {
        if (!ui.products.isNullOrEmpty()) Box {
            IconButton(onClick = { shareMenu = true }) { Icon(Icons.Outlined.Share, stringResource(R.string.share_price_list)) }
            DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.share_as_image)) }, leadingIcon = { Icon(Icons.Outlined.Image, null) },
                    onClick = { shareMenu = false; vm.sharePriceList(true) })
                DropdownMenuItem(text = { Text(stringResource(R.string.share_as_text)) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Notes, null) },
                    onClick = { shareMenu = false; vm.sharePriceList(false) })
            }
        }
    }, floatingActionButton = {
        if (ui.total > 0) ExtendedFloatingActionButton(onClick = add, expanded = !listState.isScrollInProgress,
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.action_add)) })
    }) { padding ->
        val list = ui.products ?: return@TabScaffold
        if (ui.total == 0) {
            Box(Modifier.padding(padding)) {
                EmptyState(Icons.Outlined.Inventory2, stringResource(R.string.products_empty_title), stringResource(R.string.products_empty_body),
                    stringResource(R.string.products_empty_action), add)
            }
            return@TabScaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize().readableWidth(), state = listState) {
            item {
                val options = listOf(KindFilter.ALL to R.string.filter_all, KindFilter.PRODUCTS to R.string.filter_products, KindFilter.SERVICES to R.string.filter_services)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s)) {
                    options.forEachIndexed { i, (f, label) ->
                        SegmentedButton(selected = ui.filter == f, onClick = { vm.setFilter(f) },
                            shape = SegmentedButtonDefaults.itemShape(i, options.size)) { Text(stringResource(label), maxLines = 1) }
                    }
                }
                Text(stringResource(R.string.products_count, ui.total, ProductRules.MAX_ACTIVE), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s))
            }
            items(list, key = { it.id }) { p ->
                val stock = if (p.trackStock) ui.stocks[p.id] ?: 0L else null
                ListItem(
                    headlineContent = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            Text(buildString {
                                append(Money.format(p.priceCents))
                                p.costCents?.let { append("  ·  "); append(context.getString(R.string.products_cost_short, Money.format(it))) }
                                if (p.kind == "service") {
                                    append("  ·  ")
                                    append(p.durationMinutes?.let { Fmt.duration(it) } ?: context.getString(R.string.kind_service))
                                }
                            })
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                                StockLabel(Stock.level(p.trackStock, stock, p.lowStockThreshold), stock)
                                if (p.kind == "service" && p.durationMinutes != null) Pill(stringResource(R.string.service_bookable),
                                    MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    },
                    leadingContent = { ProductImage(p.photoLocalPath, p.name, Modifier.size(56.dp)) },
                    trailingContent = if (p.trackStock && !readOnly) { { TextButton(onClick = { restockFor = p }) { Text(stringResource(R.string.stock_restock)) } } } else null,
                    modifier = Modifier.clickable { if (readOnly) onOpenSubscription() else onEdit(p.id) },
                )
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
    restockFor?.let { p -> RestockDialog(p.name, onConfirm = { q -> vm.restock(p.id, q) }, onDismiss = { restockFor = null }) }
}

/** Llegó mercancía: suma unidades a las existencias. */
@Composable
private fun RestockDialog(name: String, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var qty by remember { mutableStateOf("") }
    val value = Stock.parseQuantity(qty)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.AddBox, null) },
        title = { Text(stringResource(R.string.stock_restock_title, name)) },
        text = {
            OutlinedTextField(qty, { qty = it }, label = { Text(stringResource(R.string.stock_restock_quantity)) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { TextButton(enabled = value != null, onClick = { onConfirm(value!!); onDismiss() }) { Text(stringResource(R.string.action_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Alta y edición de un producto o servicio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditScreen(id: String?, level: AccessLevel, onDone: () -> Unit, vm: ProductEditViewModel = koinViewModel()) {
    LaunchedEffect(id) { vm.load(id) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.done) { if (ui.done) onDone() }
    val context = LocalContext.current
    val images: ImageStore = koinInject()
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var toCrop by rememberSaveable { mutableStateOf<Uri?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val readOnly = level == AccessLevel.READ_ONLY

    // Cámara del sistema (sin permiso de cámara) y selector de fotos (sin permisos de almacenamiento); luego se encuadra.
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) toCrop = cameraUri }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) toCrop = uri }

    DetailScaffold(
        title = stringResource(if (id == null) R.string.product_new else R.string.product_edit),
        onBack = onDone,
        actions = { if (id != null && !readOnly) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.action_delete)) } },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth().padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            val photoModifier = Modifier.size(160.dp).align(Alignment.CenterHorizontally)
            when {
                ui.newPhoto != null -> AsyncImage(model = ui.newPhoto, contentDescription = null, contentScale = ContentScale.Crop, modifier = photoModifier.clip(MaterialTheme.shapes.large))
                !ui.removePhoto && ui.currentPhoto != null -> ProductImage(ui.currentPhoto, ui.name, photoModifier)
                else -> ProductImage(null, ui.name.ifBlank { "?" }, photoModifier)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally)) {
                FilledTonalButton(enabled = !readOnly, onClick = {
                    val f = images.newCameraFile()
                    cameraUri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
                    takePicture.launch(cameraUri!!)
                }) {
                    Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.photo_take))
                }
                OutlinedButton(enabled = !readOnly, onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.photo_gallery))
                }
            }
            if (ui.newPhoto != null || (!ui.removePhoto && ui.currentPhoto != null))
                TextButton(enabled = !readOnly, onClick = vm::removePhoto, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.photo_remove)) }

            val kinds = listOf("product" to R.string.kind_product, "service" to R.string.kind_service)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                kinds.forEachIndexed { i, (k, label) ->
                    SegmentedButton(selected = ui.kind == k, onClick = { vm.update { it.copy(kind = k) } }, enabled = !readOnly,
                        shape = SegmentedButtonDefaults.itemShape(i, kinds.size)) { Text(stringResource(label)) }
                }
            }
            OutlinedTextField(ui.name, { v -> vm.update { it.copy(name = v, nameError = null) } }, label = { Text(stringResource(R.string.field_name)) },
                isError = ui.nameError != null, supportingText = { Text(ui.nameError?.let { stringResource(it) } ?: "${ui.name.trim().length}/40") },
                singleLine = true, enabled = !readOnly, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(ui.price, { v -> vm.update { it.copy(price = v, priceError = null) } }, label = { Text(stringResource(R.string.field_price)) },
                prefix = { Text("$") }, isError = ui.priceError != null,
                supportingText = if (ui.priceError != null) { { Text(stringResource(ui.priceError!!)) } } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, enabled = !readOnly, modifier = Modifier.fillMaxWidth())
            if (ui.kind == "service") {
                OutlinedTextField(ui.duration, { v -> vm.update { it.copy(duration = v.filter(Char::isDigit).take(3), durationError = null) } },
                    label = { Text(stringResource(R.string.field_duration)) }, suffix = { Text("min") }, isError = ui.durationError != null,
                    supportingText = { Text(stringResource(ui.durationError ?: R.string.field_duration_help)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, enabled = !readOnly, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(ui.cost, { v -> vm.update { it.copy(cost = v, costError = null) } }, label = { Text(stringResource(R.string.field_cost)) },
                prefix = { Text("$") }, isError = ui.costError != null,
                supportingText = { Text(stringResource(ui.costError ?: R.string.field_cost_help)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, enabled = !readOnly, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(ui.description, { v -> vm.update { it.copy(description = v, descriptionError = null) } }, label = { Text(stringResource(R.string.field_description)) },
                isError = ui.descriptionError != null, supportingText = { Text(ui.descriptionError?.let { stringResource(it) } ?: "${ui.description.trim().length}/140") },
                enabled = !readOnly, modifier = Modifier.fillMaxWidth())

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = ui.trackStock, enabled = !readOnly, role = Role.Switch,
                onValueChange = { v -> vm.update { it.copy(trackStock = v, stockError = null) } }), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = Space.l)) {
                    Text(stringResource(R.string.stock_track), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.stock_track_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = ui.trackStock, enabled = !readOnly, onCheckedChange = null)
            }
            if (ui.trackStock) {
                OutlinedTextField(ui.stock, { v -> vm.update { it.copy(stock = v, stockError = null) } }, label = { Text(stringResource(R.string.stock_current)) },
                    isError = ui.stockError != null,
                    supportingText = { Text(ui.stockError?.let { stringResource(it) } ?: stringResource(R.string.stock_current_help)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, enabled = !readOnly, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(ui.lowThreshold, { v -> vm.update { it.copy(lowThreshold = v, stockError = null) } }, label = { Text(stringResource(R.string.stock_low_threshold)) },
                    supportingText = { Text(stringResource(R.string.stock_low_threshold_help)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, enabled = !readOnly, modifier = Modifier.fillMaxWidth())
            }

            if (id != null) Text(stringResource(R.string.product_price_change_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ui.message?.let { Banner(stringResource(it), BannerTone.ERROR) }
            Button(onClick = vm::save, enabled = !ui.saving && !readOnly, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.action_save)) }
        }
    }
    toCrop?.let { uri -> CropDialog(uri, onDone = { rect -> vm.setPhoto(uri, rect); toCrop = null }, onCancel = { toCrop = null }) }
    if (confirmDelete) ConfirmDialog(
        stringResource(R.string.product_delete_title), stringResource(R.string.product_delete_body),
        stringResource(R.string.action_delete), onConfirm = vm::delete, onDismiss = { confirmDelete = false }, destructive = true,
    )
}
