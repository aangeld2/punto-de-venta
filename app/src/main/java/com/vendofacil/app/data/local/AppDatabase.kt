package com.vendofacil.app.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Base de datos local: única fuente de verdad de la interfaz (RF-LOC-01/03).
 * Al cambiar el esquema: subir [version], exportar el esquema (carpeta app/schemas) y agregar una
 * migración; nunca usar fallbackToDestructiveMigration (RF-LOC-06).
 */
@Database(
    entities = [
        ProductEntity::class, SaleEntity::class, SettingsEntity::class, BusinessEntity::class,
        OutboxEntity::class, KeyValueEntity::class, AccessEntity::class, ProfileEntity::class,
        StockMovementEntity::class,
    ],
    version = 4,
    exportSchema = true,
    // 1 → 2: existencias (columnas en products y tabla stock_movements). Room genera la migración a partir de
    // los esquemas exportados en app/schemas; los datos existentes se conservan (RF-LOC-06).
    // 2 → 3: color de fondo de la marca (business.colorBackground).
    // 3 → 4: duración de los servicios (products.durationMinutes) para las reservas.
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun products(): ProductDao
    abstract fun sales(): SaleDao
    abstract fun settings(): SettingsDao
    abstract fun business(): BusinessDao
    abstract fun outbox(): OutboxDao
    abstract fun kv(): KeyValueDao
    abstract fun access(): AccessDao
    abstract fun profile(): ProfileDao
    abstract fun stock(): StockDao
}
