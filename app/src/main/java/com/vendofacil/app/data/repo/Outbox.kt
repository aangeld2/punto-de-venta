package com.vendofacil.app.data.repo

import com.vendofacil.app.data.local.OutboxDao
import com.vendofacil.app.data.local.OutboxEntity

object Entities {
    const val PRODUCT = "product"
    const val SALE = "sale"
    const val SETTINGS = "settings"
    const val BUSINESS = "business"
    const val STOCK = "stock"
    const val SINGLETON_ID = "me"
}

/** Registra un cambio pendiente; debe llamarse dentro de la misma transacción que el cambio (RF-SYN-05). */
suspend fun OutboxDao.enqueue(entity: String, id: String, now: Long = System.currentTimeMillis()) {
    val existing = find(entity, id)
    if (existing == null) insert(OutboxEntity(entity = entity, entityId = id, createdAt = now)) else bump(existing.seq)
}
