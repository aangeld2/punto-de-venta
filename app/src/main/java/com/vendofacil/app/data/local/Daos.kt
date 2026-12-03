package com.vendofacil.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class ProductStock(val productId: String, val stock: Long)

data class ProductSoldToday(val productId: String, val units: Long)

data class SaleRow(
    val id: String,
    val productId: String,
    val productName: String?,
    val quantity: Int,
    val unitPriceCents: Long,
    val unitCostCents: Long?,
    val soldAt: Long,
    val tzOffsetMinutes: Int,
    val voided: Boolean,
)

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE deletedAt IS NULL AND hidden = 0 ORDER BY sortOrder, createdAt")
    fun observeActive(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun get(id: String): ProductEntity?

    @Query("SELECT * FROM products")
    suspend fun all(): List<ProductEntity>

    @Query("SELECT * FROM products")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT COUNT(*) FROM products WHERE deletedAt IS NULL")
    suspend fun countActive(): Int

    @Query("SELECT COUNT(*) FROM products")
    suspend fun countAll(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM products")
    suspend fun maxSortOrder(): Int

    @Upsert
    suspend fun upsert(p: ProductEntity)

    /** Fotos tomadas en este teléfono que faltan por subir (RF-SYN-13). */
    @Query("SELECT * FROM products WHERE photoLocalPath IS NOT NULL AND photoUploadedVersion < photoVersion")
    suspend fun pendingPhotoUploads(): List<ProductEntity>

    /** Fotos que están en la nube y no en el teléfono (RF-SYN-14). */
    @Query("SELECT * FROM products WHERE photoPath IS NOT NULL AND photoLocalPath IS NULL AND deletedAt IS NULL")
    suspend fun pendingPhotoDownloads(): List<ProductEntity>
}

@Dao
interface SaleDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(s: SaleEntity)

    @Upsert
    suspend fun upsert(s: SaleEntity)

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun get(id: String): SaleEntity?

    @Query("DELETE FROM sales WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM sales")
    suspend fun count(): Int

    /** Unidades vendidas por producto en el día comercial (RF-VEN-06). Misma fórmula que core.BusinessDay. */
    @Query("""SELECT productId, SUM(quantity) AS units FROM sales
              WHERE voided = 0 AND ((soldAt / 60000) + tzOffsetMinutes - :cutoff) / 1440 = :epochDay
              GROUP BY productId""")
    fun observeUnitsForDay(epochDay: Long, cutoff: Int): Flow<List<ProductSoldToday>>

    /** Ventas de un rango de días comerciales, con el nombre del producto (historial y estadísticas). */
    @Query("""SELECT s.id, s.productId, p.name AS productName, s.quantity, s.unitPriceCents, s.unitCostCents,
                     s.soldAt, s.tzOffsetMinutes, s.voided
              FROM sales s LEFT JOIN products p ON p.id = s.productId
              WHERE ((s.soldAt / 60000) + s.tzOffsetMinutes - :cutoff) / 1440 BETWEEN :fromDay AND :toDay
              ORDER BY s.soldAt DESC""")
    fun observeRange(fromDay: Long, toDay: Long, cutoff: Int): Flow<List<SaleRow>>

    @Query("""SELECT s.id, s.productId, p.name AS productName, s.quantity, s.unitPriceCents, s.unitCostCents,
                     s.soldAt, s.tzOffsetMinutes, s.voided
              FROM sales s LEFT JOIN products p ON p.id = s.productId ORDER BY s.soldAt""")
    suspend fun allRows(): List<SaleRow>
}

@Dao
interface StockDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(m: StockMovementEntity)

    @Query("SELECT * FROM stock_movements WHERE id = :id")
    suspend fun get(id: String): StockMovementEntity?

    @Query("SELECT COUNT(*) FROM stock_movements")
    suspend fun count(): Int

    /** Existencia de cada producto con control activado: movimientos − ventas no anuladas. */
    @Query("""SELECT p.id AS productId,
                     COALESCE((SELECT SUM(m.delta) FROM stock_movements m WHERE m.productId = p.id), 0)
                   - COALESCE((SELECT SUM(s.quantity) FROM sales s WHERE s.productId = p.id AND s.voided = 0), 0) AS stock
              FROM products p WHERE p.trackStock = 1 AND p.deletedAt IS NULL""")
    fun observeStocks(): Flow<List<ProductStock>>

    @Query("""SELECT COALESCE((SELECT SUM(m.delta) FROM stock_movements m WHERE m.productId = :productId), 0)
                   - COALESCE((SELECT SUM(s.quantity) FROM sales s WHERE s.productId = :productId AND s.voided = 0), 0)""")
    suspend fun stockOf(productId: String): Long
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 0")
    fun observe(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 0")
    suspend fun get(): SettingsEntity?

    @Upsert
    suspend fun upsert(s: SettingsEntity)
}

@Dao
interface BusinessDao {
    @Query("SELECT * FROM business WHERE id = 0")
    fun observe(): Flow<BusinessEntity?>

    @Query("SELECT * FROM business WHERE id = 0")
    suspend fun get(): BusinessEntity?

    @Upsert
    suspend fun upsert(b: BusinessEntity)
}

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox WHERE entity = :entity AND entityId = :id")
    suspend fun find(entity: String, id: String): OutboxEntity?

    @Insert
    suspend fun insert(o: OutboxEntity)

    @Query("UPDATE outbox SET revision = revision + 1, attempts = 0, nextAttemptAt = 0, failed = 0, lastError = NULL WHERE seq = :seq")
    suspend fun bump(seq: Long)

    /** Pendientes listos para enviar, en orden de dependencias: preferencias, marca, productos y ventas. */
    @Query("""SELECT * FROM outbox WHERE failed = 0 AND nextAttemptAt <= :now
              ORDER BY CASE entity WHEN 'settings' THEN 0 WHEN 'business' THEN 1 WHEN 'product' THEN 2 ELSE 3 END, seq
              LIMIT :limit""")
    suspend fun due(now: Long, limit: Int): List<OutboxEntity>

    @Query("DELETE FROM outbox WHERE seq = :seq AND revision = :revision")
    suspend fun deleteIfUnchanged(seq: Long, revision: Int)

    @Query("UPDATE outbox SET attempts = attempts + 1, nextAttemptAt = :next, lastError = :error WHERE seq = :seq")
    suspend fun scheduleRetry(seq: Long, next: Long, error: String?)

    @Query("UPDATE outbox SET failed = 1, lastError = :error WHERE seq = :seq AND revision = :revision")
    suspend fun markFailed(seq: Long, revision: Int, error: String?)

    @Query("SELECT COUNT(*) FROM outbox")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox WHERE failed = 1")
    fun observeFailedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM outbox WHERE failed = 1 AND entity = :entity")
    suspend fun countFailed(entity: String): Int

    @Query("DELETE FROM outbox WHERE failed = 1 AND entity = :entity")
    suspend fun deleteFailed(entity: String)

    /** Vuelve a intentar lo rechazado (p. ej. después de corregir un permiso en el servidor). */
    @Query("UPDATE outbox SET failed = 0, attempts = 0, nextAttemptAt = 0 WHERE failed = 1")
    suspend fun resetFailed()

    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM outbox WHERE entity = :entity AND entityId = :id")
    suspend fun isPending(entity: String, id: String): Int
}

@Dao
interface KeyValueDao {
    @Query("SELECT value FROM kv WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Query("SELECT value FROM kv WHERE `key` = :key")
    fun observe(key: String): Flow<String?>

    @Upsert
    suspend fun put(e: KeyValueEntity)

    @Query("DELETE FROM kv WHERE `key` = :key")
    suspend fun delete(key: String)
}

@Dao
interface AccessDao {
    @Query("SELECT * FROM access WHERE id = 0")
    fun observe(): Flow<AccessEntity?>

    @Query("SELECT * FROM access WHERE id = 0")
    suspend fun get(): AccessEntity?

    @Upsert
    suspend fun upsert(a: AccessEntity)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 0")
    fun observe(): Flow<ProfileEntity?>

    @Upsert
    suspend fun upsert(p: ProfileEntity)
}
