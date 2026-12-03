package com.vendofacil.app.data.repo

import androidx.room.withTransaction
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.local.ProductSoldToday
import com.vendofacil.app.data.local.SaleEntity
import com.vendofacil.app.data.local.SaleRow
import com.vendofacil.app.data.session.DeviceIds
import com.vendofacil.app.data.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import java.util.TimeZone
import java.util.UUID

/** Ventas (RF-VEN): se guardan en Room antes de confirmar al usuario y funcionan sin conexión (RF-VEN-04). */
class SalesRepository(
    private val db: AppDatabase,
    private val device: DeviceIds,
    private val sync: SyncScheduler,
) {
    /** Una unidad, con el precio y costo vigentes y el desfase de zona actual (RF-VEN-02/03/10). */
    suspend fun sell(product: ProductEntity): String {
        val now = System.currentTimeMillis()
        val sale = SaleEntity(
            id = UUID.randomUUID().toString(),
            productId = product.id,
            quantity = 1,
            unitPriceCents = product.priceCents,
            unitCostCents = product.costCents,
            soldAt = now,
            tzOffsetMinutes = TimeZone.getDefault().getOffset(now) / 60_000,
            deviceId = device.installationId,
            createdAt = now,
        )
        db.withTransaction {
            db.sales().insert(sale)
            db.outbox().enqueue(Entities.SALE, sale.id, now)
        }
        // Espera unos segundos antes de subir: si el usuario toca "Deshacer", viaja como una sola operación.
        sync.requestSoon(delaySeconds = 8)
        return sale.id
    }

    /** Anulación (RF-VEN-07 deshacer, RF-VEN-13): baja lógica; la anulación prevalece al sincronizar. */
    suspend fun void(saleId: String) {
        val s = db.sales().get(saleId) ?: return
        if (s.voided) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.sales().upsert(s.copy(voided = true, voidedAt = now))
            db.outbox().enqueue(Entities.SALE, saleId, now)
        }
        sync.requestSoon()
    }

    fun observeUnitsForDay(epochDay: Long, cutoff: Int): Flow<List<ProductSoldToday>> =
        db.sales().observeUnitsForDay(epochDay, cutoff)

    fun observeRange(fromDay: Long, toDay: Long, cutoff: Int): Flow<List<SaleRow>> =
        db.sales().observeRange(fromDay, toDay, cutoff)
}
