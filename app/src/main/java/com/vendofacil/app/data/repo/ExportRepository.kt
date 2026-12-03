package com.vendofacil.app.data.repo

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.vendofacil.app.R
import com.vendofacil.app.core.Contrast
import com.vendofacil.app.core.Csv
import com.vendofacil.app.core.Money
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.BusinessEntity
import com.vendofacil.app.data.local.ProductEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Exportar datos (RF-CTA-07) y compartir la lista de precios (RF-NEG-13). */
class ExportRepository(private val context: Context, private val db: AppDatabase) {
    private val dir get() = File(context.cacheDir, "exports").apply { mkdirs() }
    private fun uri(f: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
    private fun s(id: Int) = context.getString(id)

    /** Dos archivos CSV (productos y ventas) listos para abrir en Excel u Hojas de cálculo. */
    suspend fun exportCsv(): Intent = withContext(Dispatchers.IO) {
        val products = db.products().all()
        val stocks = products.filter { it.trackStock }.associate { it.id to db.stock().stockOf(it.id) }
        val pf = File(dir, s(R.string.csv_products_file))
        pf.bufferedWriter(Charsets.UTF_8).use { w ->
            w.write(Csv.BOM)
            w.write(Csv.row(s(R.string.csv_id), s(R.string.csv_name), s(R.string.csv_kind), s(R.string.csv_price), s(R.string.csv_cost),
                s(R.string.csv_description), s(R.string.csv_stock), s(R.string.csv_deleted)))
            for (p in products) w.write(Csv.row(
                p.id, p.name, s(if (p.kind == "service") R.string.kind_service else R.string.kind_product),
                Csv.amount(p.priceCents), Csv.amount(p.costCents), p.description, stocks[p.id]?.toString(),
                if (p.deletedAt != null) s(R.string.csv_yes) else s(R.string.csv_no),
            ))
        }
        val sf = File(dir, s(R.string.csv_sales_file))
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        sf.bufferedWriter(Charsets.UTF_8).use { w ->
            w.write(Csv.BOM)
            w.write(Csv.row(s(R.string.csv_id), s(R.string.csv_date), s(R.string.csv_product), s(R.string.csv_quantity),
                s(R.string.csv_unit_price), s(R.string.csv_unit_cost), s(R.string.csv_total), s(R.string.csv_voided)))
            for (r in db.sales().allRows()) {
                val local = Instant.ofEpochMilli(r.soldAt).atOffset(ZoneOffset.ofTotalSeconds(r.tzOffsetMinutes * 60))
                w.write(Csv.row(r.id, local.format(fmt), r.productName, r.quantity.toString(), Csv.amount(r.unitPriceCents),
                    Csv.amount(r.unitCostCents), Csv.amount(r.quantity * r.unitPriceCents),
                    if (r.voided) s(R.string.csv_yes) else s(R.string.csv_no)))
            }
        }
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/csv"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(uri(pf), uri(sf)))
            putExtra(Intent.EXTRA_SUBJECT, s(R.string.export_subject))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private suspend fun catalog(): Pair<BusinessEntity, List<ProductEntity>> {
        val b = db.business().get() ?: BusinessEntity()
        val list = db.products().all().filter { it.deletedAt == null && !it.hidden }.sortedWith(compareBy({ it.sortOrder }, { it.createdAt }))
        return b to list
    }

    /** Lista de precios como texto (WhatsApp, SMS). */
    suspend fun priceListText(): Intent {
        val (b, list) = catalog()
        val text = buildString {
            appendLine(b.tradeName ?: s(R.string.price_list_title))
            appendLine()
            list.forEach { appendLine("${it.name}: ${Money.format(it.priceCents)}") }
        }
        return Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text.trim()) }
    }

    /** Lista de precios como imagen con el nombre, el logotipo y los colores del negocio. */
    suspend fun priceListImage(): Intent = withContext(Dispatchers.IO) {
        val (b, list) = catalog()
        val width = 1080; val rowH = 96; val header = 260; val pad = 64
        val height = header + pad + list.size * rowH + pad
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        val brand = b.colorPrimary?.let { Contrast.parseHex(it) } ?: 0x1F6B42
        val (onBrand, _) = Contrast.bestTextOn(brand)
        c.drawRect(0f, 0f, width.toFloat(), header.toFloat(), Paint().apply { color = 0xFF000000.toInt() or brand })

        var textX = pad.toFloat()
        b.logoLocalPath?.let { path ->
            BitmapFactory.decodeFile(path)?.let { logo ->
                val size = header - 2 * 40f
                c.drawBitmap(logo, null, RectF(pad.toFloat(), 40f, pad + size, 40f + size), Paint(Paint.FILTER_BITMAP_FLAG))
                textX = pad + size + 40f
            }
        }
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() or onBrand; textSize = 64f; typeface = Typeface.DEFAULT_BOLD }
        val sub = Paint(title).apply { textSize = 40f; typeface = Typeface.DEFAULT }
        c.drawText(b.tradeName ?: s(R.string.price_list_title), textX, header / 2f + 10f, title)
        c.drawText(s(R.string.price_list_subtitle), textX, header / 2f + 70f, sub)

        val name = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1D2A35.toInt(); textSize = 44f }
        val price = Paint(name).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.RIGHT }
        val line = Paint().apply { color = 0xFFDCE3E8.toInt(); strokeWidth = 2f }
        list.forEachIndexed { i, p ->
            val y = header + pad + i * rowH + 60f
            val label = if (p.name.length > 34) p.name.take(33) + "…" else p.name
            c.drawText(label, pad.toFloat(), y, name)
            c.drawText(Money.format(p.priceCents), width - pad.toFloat(), y, price)
            c.drawLine(pad.toFloat(), y + 30f, width - pad.toFloat(), y + 30f, line)
        }
        val f = File(dir, "lista_de_precios.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri(f))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
