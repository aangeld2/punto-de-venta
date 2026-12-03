package com.vendofacil.app.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.vendofacil.app.R
import com.vendofacil.app.core.Money
import com.vendofacil.app.core.QuickRange
import com.vendofacil.app.core.StatsSummary
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.EmptyState
import com.vendofacil.app.ui.components.MetricCard
import com.vendofacil.app.ui.components.ProductImage
import com.vendofacil.app.ui.components.SectionHeader
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.theme.Space
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

private val quickLabels = linkedMapOf(
    QuickRange.TODAY to R.string.range_today, QuickRange.YESTERDAY to R.string.range_yesterday, QuickRange.LAST_7_DAYS to R.string.range_last_7,
    QuickRange.THIS_WEEK to R.string.range_this_week, QuickRange.THIS_MONTH to R.string.range_this_month, QuickRange.LAST_MONTH to R.string.range_last_month,
)
private val shortDate get() = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

/** Estadísticas de ventas: totales, ganancia, ventas por día y lo más vendido. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onBack: () -> Unit, vm: StatsViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    DetailScaffold(title = stringResource(R.string.stats_title), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).readableWidth()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Space.l, vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                quickLabels.forEach { (q, label) -> FilterChip(selected = ui.selection.quick == q, onClick = { vm.quick(q) }, label = { Text(stringResource(label)) }) }
                FilterChip(selected = ui.selection.custom != null, onClick = { picking = true }, leadingIcon = { Icon(Icons.Outlined.DateRange, null, Modifier.size(FilterChipDefaults.IconSize)) },
                    label = { Text(ui.selection.custom?.let { "${LocalDate.ofEpochDay(it.from).format(shortDate)} – ${LocalDate.ofEpochDay(it.to).format(shortDate)}" } ?: stringResource(R.string.range_custom)) })
            }
            val s = ui.summary ?: return@Column
            if (s.isEmpty) { EmptyState(Icons.Outlined.BarChart, stringResource(R.string.stats_empty_title), stringResource(R.string.stats_empty_body)); return@Column }

            Row(Modifier.fillMaxWidth().padding(horizontal = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                MetricCard(stringResource(R.string.stats_sales), Money.format(s.totalCents), Modifier.weight(1f), Icons.Outlined.Payments)
                MetricCard(stringResource(if (s.profitIsEstimated) R.string.stats_profit_estimated else R.string.stats_profit), Money.format(s.profitCents),
                    Modifier.weight(1f), Icons.AutoMirrored.Outlined.TrendingUp)
            }
            Row(Modifier.fillMaxWidth().padding(Space.l, Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                MetricCard(stringResource(R.string.stats_count), "${s.salesCount}", Modifier.weight(1f), Icons.AutoMirrored.Outlined.ReceiptLong)
                MetricCard(stringResource(R.string.stats_units), "${s.units}", Modifier.weight(1f), Icons.Outlined.ShoppingBag)
            }
            if (s.profitIsEstimated) Text(stringResource(R.string.stats_estimated_note),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.l))

            if (s.daily.size > 1) {
                SectionHeader(stringResource(R.string.stats_by_day))
                Row(Modifier.padding(horizontal = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    Legend(MaterialTheme.colorScheme.primary, stringResource(R.string.stats_sales))
                    Legend(MaterialTheme.colorScheme.secondary, stringResource(R.string.stats_profit))
                }
                DailyBars(s, Modifier.fillMaxWidth().height(180.dp).padding(Space.l))
            }

            SectionHeader(stringResource(R.string.stats_top))
            s.ranking.forEachIndexed { i, r ->
                val p = ui.products[r.productId]
                ListItem(
                    leadingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(28.dp))
                            ProductImage(p?.photoLocalPath, p?.name ?: "?", Modifier.size(48.dp))
                        }
                    },
                    headlineContent = { Text(p?.name ?: stringResource(R.string.product_deleted), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(pluralStringResource(R.plurals.units, r.units.toInt(), r.units)) },
                    trailingContent = { Text(Money.format(r.amountCents), style = MaterialTheme.typography.titleMedium) },
                )
            }
            Spacer(Modifier.height(Space.l))
        }
    }
    if (picking) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(enabled = state.selectedStartDateMillis != null, onClick = {
                    val from = state.selectedStartDateMillis!! / 86_400_000L
                    val to = (state.selectedEndDateMillis ?: state.selectedStartDateMillis!!) / 86_400_000L
                    vm.custom(from, to); picking = false
                }) { Text(stringResource(R.string.action_apply)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DateRangePicker(state, modifier = Modifier.height(480.dp)) }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).background(color, MaterialTheme.shapes.extraSmall))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
    }
}

/**
 * Ventas (color principal) y ganancia (secundario) por día, con Vico. Columnas con la punta redondeada,
 * guías punteadas del rol outlineVariant y montos abreviados en el eje. La descripción para lectores de pantalla
 * nombra el mejor día.
 */
@Composable
private fun DailyBars(s: StatsSummary, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val best = s.daily.maxByOrNull { it.salesCents }
    val description = stringResource(R.string.stats_chart_description,
        best?.let { "${LocalDate.ofEpochDay(it.epochDay).format(shortDate)}, ${Money.format(it.salesCents)}" } ?: "—")
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(s.daily) {
        producer.runTransaction {
            columnSeries {
                series(s.daily.map { it.salesCents / 100.0 })
                series(s.daily.map { it.profitCents.coerceAtLeast(0) / 100.0 })
            }
        }
    }
    val days = remember(s.daily) { s.daily.map { LocalDate.ofEpochDay(it.epochDay) } }
    val dayLabel = remember(days) { CartesianValueFormatter { _, x, _ -> days.getOrNull(x.toInt())?.dayOfMonth?.toString() ?: " " } }
    val moneyLabel = remember { CartesianValueFormatter { _, y, _ -> if (y >= 1000) "$" + (y / 1000).roundToInt() + "k" else "$" + y.roundToInt() } }
    val top = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    ProvideVicoTheme(rememberM3VicoTheme(lineColor = cs.outlineVariant, textColor = cs.onSurfaceVariant)) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberColumnCartesianLayer(
                    ColumnCartesianLayer.ColumnProvider.series(
                        rememberLineComponent(Fill(cs.primary), 8.dp, top),
                        rememberLineComponent(Fill(cs.secondary), 8.dp, top),
                    ),
                    columnCollectionSpacing = 12.dp,
                ),
                startAxis = VerticalAxis.rememberStart(line = null, tick = null, valueFormatter = moneyLabel),
                bottomAxis = HorizontalAxis.rememberBottom(guideline = null, valueFormatter = dayLabel),
            ),
            modelProducer = producer,
            modifier = modifier.semantics { contentDescription = description },
        )
    }
}
