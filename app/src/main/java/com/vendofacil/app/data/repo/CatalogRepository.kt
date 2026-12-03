package com.vendofacil.app.data.repo

import android.net.Uri
import androidx.room.withTransaction
import com.vendofacil.app.core.ProductRules
import com.vendofacil.app.core.Stock
import com.vendofacil.app.data.images.CropRect
import com.vendofacil.app.data.images.ImageStore
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.local.StockMovementEntity
import com.vendofacil.app.data.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class ProductDraft(
    val id: String?,
    val name: String,
    val priceCents: Long,
    val costCents: Long?,
    val kind: String,
    val description: String?,
    val trackStock: Boolean = false,
    val lowStockThreshold: Int? = null,
    /** Existencia que el usuario escribió; null = no cambiarla. */
    val desiredStock: Long? = null,
    /** Servicios agendables: duración en minutos. */
    val durationMinutes: Int? = null,
)

sealed interface SaveResult {
    data class Saved(val id: String) : SaveResult
    data object LimitReached : SaveResult
}

/** Productos y servicios (RF-PRO, RF-NEG-10/11): todo se guarda primero en Room (RF-PRO-20). */
class CatalogRepository(
    private val db: AppDatabase,
    private val images: ImageStore,
    private val sync: SyncScheduler,
) {
    fun observeActive(): Flow<List<ProductEntity>> = db.products().observeActive()

    suspend fun get(id: String): ProductEntity? = db.products().get(id)

    /** Todos, incluidos los eliminados: el historial y las estadísticas conservan sus nombres (RF-PRO-15). */
    fun observeAllById(): Flow<Map<String, ProductEntity>> = db.products().observeAll().map { list -> list.associateBy { it.id } }

    suspend fun save(draft: ProductDraft, newPhoto: Uri?, removePhoto: Boolean, crop: CropRect? = null): SaveResult {
        val now = System.currentTimeMillis()
        val existing = draft.id?.let { db.products().get(it) }
        if (existing == null && db.products().countActive() >= ProductRules.MAX_ACTIVE) return SaveResult.LimitReached
        val id = existing?.id ?: UUID.randomUUID().toString()

        var photoLocal = existing?.photoLocalPath
        var photoPath = existing?.photoPath
        var version = existing?.photoVersion ?: 0
        var uploaded = existing?.photoUploadedVersion ?: 0
        val oldFile = photoLocal
        if (newPhoto != null) {
            version += 1
            photoLocal = images.saveProductPhoto(newPhoto, id, version, crop)
        } else if (removePhoto && (photoLocal != null || photoPath != null)) {
            version += 1
            photoLocal = null; photoPath = null; uploaded = version
        }

        val entity = ProductEntity(
            id = id,
            name = draft.name,
            priceCents = draft.priceCents,
            costCents = draft.costCents,
            kind = draft.kind,
            description = draft.description,
            photoLocalPath = photoLocal,
            photoPath = photoPath,
            photoVersion = version,
            photoUploadedVersion = uploaded,
            sortOrder = existing?.sortOrder ?: (db.products().maxSortOrder() + 1),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            trackStock = draft.trackStock,
            lowStockThreshold = if (draft.trackStock) draft.lowStockThreshold else null,
            durationMinutes = if (draft.kind == "service") draft.durationMinutes else null,
        )
        db.withTransaction {
            db.products().upsert(entity)
            db.outbox().enqueue(Entities.PRODUCT, id, now)
            // "Fijar existencias en N" se guarda como un ajuste por la diferencia (core.Stock).
            if (draft.trackStock && draft.desiredStock != null) {
                val delta = Stock.adjustmentFor(db.stock().stockOf(id), draft.desiredStock)
                if (delta != null) addMovement(id, delta, if (existing?.trackStock == true) "adjust" else "initial", now)
            }
        }
        if (oldFile != null && oldFile != photoLocal) images.delete(oldFile)
        sync.requestSoon()
        return SaveResult.Saved(id)
    }

    /** Existencia actual de cada producto con control activado. */
    fun observeStocks(): Flow<Map<String, Long>> = db.stock().observeStocks().map { l -> l.associate { it.productId to it.stock } }

    suspend fun stockOf(id: String): Long = db.stock().stockOf(id)

    /** Llegó mercancía: suma [quantity] a las existencias. */
    suspend fun restock(productId: String, quantity: Int) {
        if (quantity <= 0) return
        db.withTransaction { addMovement(productId, quantity, "restock", System.currentTimeMillis()) }
        sync.requestSoon()
    }

    private suspend fun addMovement(productId: String, delta: Int, reason: String, now: Long) {
        val m = StockMovementEntity(UUID.randomUUID().toString(), productId, delta, reason, null, now)
        db.stock().insert(m)
        db.outbox().enqueue(Entities.STOCK, m.id, now)
    }

    /** Baja lógica: las ventas históricas se conservan (RF-PRO-15). */
    suspend fun delete(id: String) {
        val p = db.products().get(id) ?: return
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.products().upsert(p.copy(deletedAt = now, updatedAt = now))
            db.outbox().enqueue(Entities.PRODUCT, id, now)
        }
        sync.requestSoon()
    }
}
