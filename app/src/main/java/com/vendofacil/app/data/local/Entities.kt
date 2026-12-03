package com.vendofacil.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Producto o servicio (RD-02). Los montos en centavos y las fechas en milisegundos UTC (RF-LOC-07/08). */
@Entity(tableName = "products", indices = [Index("deletedAt"), Index("sortOrder")])
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val priceCents: Long,
    val costCents: Long?,
    val kind: String = "product",
    val description: String? = null,
    /** Archivo en el almacenamiento interno (RF-LOC-04); null si no hay foto o falta descargarla. */
    val photoLocalPath: String? = null,
    /** Ruta en el bucket product-photos (<uid>/<id>.jpg) cuando ya está en la nube. */
    val photoPath: String? = null,
    /** Sube cada vez que cambia la foto; el servidor nunca la deja retroceder. */
    val photoVersion: Int = 0,
    /** Versión de la foto que ya se subió (si es menor que photoVersion, falta subirla). */
    val photoUploadedVersion: Int = 0,
    val hidden: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    /** Baja lógica (RF-PRO-15). */
    val deletedAt: Long? = null,
    /** Control de existencias activado para este producto. */
    @ColumnInfo(defaultValue = "0") val trackStock: Boolean = false,
    /** Avisar cuando queden esta cantidad o menos; null = sin aviso. */
    val lowStockThreshold: Int? = null,
    /** Servicios: duración en minutos; con duración, los clientes lo pueden reservar. */
    val durationMinutes: Int? = null,
)

/** Venta (RD-03): instantánea del precio y costo al momento de vender (RF-PRO-14, RF-VEN-03). */
@Entity(tableName = "sales", indices = [Index("soldAt"), Index("productId")])
data class SaleEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val quantity: Int = 1,
    val unitPriceCents: Long,
    val unitCostCents: Long?,
    val soldAt: Long,
    val tzOffsetMinutes: Int,
    val voided: Boolean = false,
    val voidedAt: Long? = null,
    val deviceId: String,
    val createdAt: Long,
)

/** Preferencias (RD-04): una sola fila. Se sincronizan con la nube salvo los campos marcados como locales. */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 0,
    val buttonSize: Int = 3,
    val cutoffMinutes: Int = 0,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val theme: String = "system",
    val photosWifiOnly: Boolean = false,
    val pushDailySummary: Boolean = false,
    val pushSubscriptionAlerts: Boolean = true,
    val pushAnnouncements: Boolean = true,
    val pushSummaryMinutes: Int = 1260,
    /** Local: el tutorial inicial ya se mostró (RF-AYU-01). */
    val tutorialSeen: Boolean = false,
)

/** Marca del negocio (RD-11): una sola fila. */
@Entity(tableName = "business")
data class BusinessEntity(
    @PrimaryKey val id: Int = 0,
    val tradeName: String? = null,
    val logoLocalPath: String? = null,
    val logoPath: String? = null,
    val logoVersion: Int = 0,
    val logoUploadedVersion: Int = 0,
    val colorPrimary: String? = null,
    val colorSecondary: String? = null,
    val colorAccent: String? = null,
    /** Color de fondo de la app (#RRGGBB); null = el de la app. */
    val colorBackground: String? = null,
    val timezone: String = "America/Mexico_City",
    /** Horario semanal en JSON con el mismo formato que el servidor. */
    val hoursJson: String = "[]",
)

/**
 * Cola de cambios pendientes (RF-SYN-05): una fila por entidad modificada. El contenido se arma al enviar,
 * con el estado actual de la fila, así que varios cambios seguidos viajan como uno solo.
 * [revision] crece con cada cambio: solo se borra de la cola si no cambió mientras se enviaba.
 */
@Entity(tableName = "outbox", indices = [Index(value = ["entity", "entityId"], unique = true)])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val entity: String,
    val entityId: String,
    val revision: Int = 1,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    /** Rechazado por el servidor (validación, permisos): se conserva con su error (RF-SYN-12). */
    val failed: Boolean = false,
    val lastError: String? = null,
    val createdAt: Long,
)

/**
 * Movimiento de existencias (solo agregar): alta inicial, reabasto o ajuste.
 * Existencia actual = suma de movimientos − unidades vendidas no anuladas (core.Stock).
 */
@Entity(tableName = "stock_movements", indices = [Index("productId")])
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val delta: Int,
    /** initial · restock · adjust */
    val reason: String,
    val note: String? = null,
    val createdAt: Long,
)

/** Valores sueltos de sincronización: cursores, última sincronización, restauración. */
@Entity(tableName = "kv")
data class KeyValueEntity(@PrimaryKey val key: String, val value: String?)

/** Último estado de acceso verificado por el servidor (RF-SUS-10/11). */
@Entity(tableName = "access")
data class AccessEntity(
    @PrimaryKey val id: Int = 0,
    val state: String = "none",
    val isEntitled: Boolean = false,
    val expiresAt: Long? = null,
    val entitledUntil: Long? = null,
    val autoRenewing: Boolean = false,
    val verifiedAt: Long? = null,
    val offlineGraceDays: Int = 7,
    val minAppVersionCode: Int = 1,
    val maintenance: Boolean = false,
)

/** Datos de la cuenta conectada (RF-CTA-01). */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 0,
    val userId: String,
    val email: String?,
    val displayName: String?,
    val avatarUrl: String?,
)
