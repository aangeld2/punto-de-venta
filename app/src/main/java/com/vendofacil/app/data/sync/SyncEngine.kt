package com.vendofacil.app.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.withTransaction
import com.vendofacil.app.core.ItemOutcome
import com.vendofacil.app.core.SyncRules
import com.vendofacil.app.data.images.ImageStore
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.BusinessEntity
import com.vendofacil.app.data.local.KeyValueEntity
import com.vendofacil.app.data.local.OutboxEntity
import com.vendofacil.app.data.local.ProductEntity
import com.vendofacil.app.data.local.SaleEntity
import com.vendofacil.app.data.local.SettingsEntity
import com.vendofacil.app.data.local.StockMovementEntity
import com.vendofacil.app.locale.AppLanguage
import com.vendofacil.app.data.remote.AccountSummary
import com.vendofacil.app.data.remote.ApiException
import com.vendofacil.app.data.remote.PushResult
import com.vendofacil.app.data.remote.RemoteBusiness
import com.vendofacil.app.data.remote.RemoteProduct
import com.vendofacil.app.data.remote.RemoteSale
import com.vendofacil.app.data.remote.RemoteSettings
import com.vendofacil.app.data.remote.RemoteStockMovement
import com.vendofacil.app.data.remote.SupabaseApi
import com.vendofacil.app.data.repo.Entities
import com.vendofacil.app.data.repo.enqueue
import com.vendofacil.app.data.session.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.OffsetDateTime

data class SyncOutcome(val pushed: Int, val pulled: Int, val needsRetry: Boolean)

/** Etapas visibles de la restauración en un teléfono nuevo (RF-SYN-16); [stage] es un código (SyncEngine.STAGE_*). */
data class RestoreProgress(val stage: String, val done: Int, val total: Int)

/**
 * Motor de sincronización (DS-14, DS-15): sube fotos, envía la cola en lotes idempotentes (RF-SYN-06/07),
 * descarga lo nuevo desde el último cursor (RF-SYN-08) y resuelve conflictos con la marca de tiempo del
 * servidor (RF-SYN-09). Las ventas solo se agregan; la anulación prevalece (RF-SYN-10).
 */
class SyncEngine(
    private val context: Context,
    private val db: AppDatabase,
    private val api: SupabaseApi,
    private val sessions: SessionStore,
    private val images: ImageStore,
    private val json: Json,
) {
    private val lock = Mutex()
    private val _restore = MutableStateFlow<RestoreProgress?>(null)
    val restoreProgress: StateFlow<RestoreProgress?> = _restore

    suspend fun syncNow(): SyncOutcome = lock.withLock {
        recoverRejected()
        queueLanguageIfChanged()
        uploadPhotos()
        uploadLogo()
        val (pushed, retry) = pushAll()
        pushBackground()
        val pulled = pullAll(onStage = null)
        downloadPhotos()
        downloadLogo()
        db.kv().put(KeyValueEntity(K_LAST_SUCCESS, System.currentTimeMillis().toString()))
        SyncOutcome(pushed, pulled, retry)
    }

    /**
     * Restauración completa (RF-AUT-05, RF-SYN-15..18): primero preferencias, marca y productos para que el
     * usuario pueda vender pronto; luego ventas e imágenes. Se reanuda desde el último cursor guardado.
     */
    suspend fun restore(summary: AccountSummary) = lock.withLock {
        try {
            pullAll(onStage = { stage, done -> _restore.value = RestoreProgress(stage, done, totalFor(stage, summary)) })
            // Verificación de conteos; si falta algo, se repite desde cero una vez (RF-SYN-18).
            if (db.products().countAll() < summary.counts.productsTotal || db.sales().count() < summary.counts.salesTotal ||
                db.stock().count() < summary.counts.stockTotal) {
                listOf(K_PROD_SINCE, K_PROD_ID, K_SALE_SINCE, K_SALE_ID, K_STOCK_SINCE, K_STOCK_ID).forEach { db.kv().put(KeyValueEntity(it, null)) }
                pullAll(onStage = { stage, done -> _restore.value = RestoreProgress(stage, done, totalFor(stage, summary)) })
            }
            _restore.value = RestoreProgress(STAGE_PHOTOS, 0, 0)
            downloadPhotos()
            downloadLogo()
            db.kv().put(KeyValueEntity(K_RESTORED, "1"))
        } finally {
            _restore.value = null
        }
    }

    private fun totalFor(stage: String, s: AccountSummary) = when (stage) {
        STAGE_PRODUCTS -> s.counts.productsTotal.toInt()
        STAGE_SALES -> s.counts.salesTotal.toInt()
        STAGE_STOCK -> s.counts.stockTotal.toInt()
        else -> 0
    }

    suspend fun isRestored(): Boolean = db.kv().get(K_RESTORED) == "1"
    suspend fun markRestored() = db.kv().put(KeyValueEntity(K_RESTORED, "1"))

    // ------------------------------------------------------------------ Subida

    private suspend fun uploadPhotos() {
        val uid = sessions.current()?.userId ?: return
        if (wifiOnlyBlocked()) return
        for (p in db.products().pendingPhotoUploads()) {
            val local = p.photoLocalPath ?: continue
            val path = "$uid/${p.id}.jpg"
            val bytes = runCatching { images.read(local) }.getOrNull() ?: continue
            api.upload("product-photos", path, bytes, "image/jpeg")
            db.withTransaction {
                val current = db.products().get(p.id) ?: return@withTransaction
                // Solo si la foto no cambió mientras se subía.
                if (current.photoVersion == p.photoVersion) {
                    db.products().upsert(current.copy(photoPath = path, photoUploadedVersion = p.photoVersion))
                    db.outbox().enqueue(Entities.PRODUCT, p.id)
                }
            }
        }
    }

    /** Envía la cola en lotes; devuelve (aplicados, hay reintentos pendientes). */
    private suspend fun pushAll(): Pair<Int, Boolean> {
        var applied = 0
        var retryLater = false
        while (true) {
            val batch = db.outbox().due(System.currentTimeMillis(), SyncRules.PUSH_BATCH)
            if (batch.isEmpty()) break
            val payload = ArrayList<JsonObject>(batch.size)
            val sent = ArrayList<OutboxEntity>(batch.size)
            for (o in batch) {
                val item = buildItem(o)
                if (item == null) { db.outbox().deleteIfUnchanged(o.seq, o.revision); continue }
                payload += item; sent += o
            }
            if (payload.isEmpty()) continue
            val response = api.rpc("push_changes", buildJsonObject { put("p_changes", JsonArray(payload)) })
            val results = json.decodeFromJsonElement(ListSerializer(PushResult.serializer()), response)
            var anyProgress = false
            for (r in results) {
                val o = sent.getOrNull(r.index) ?: continue
                when (SyncRules.outcome(r.status)) {
                    ItemOutcome.DONE -> { db.outbox().deleteIfUnchanged(o.seq, o.revision); applied++; anyProgress = true }
                    ItemOutcome.RETRY -> {
                        retryLater = true
                        db.outbox().scheduleRetry(o.seq, System.currentTimeMillis() + SyncRules.backoffMillis(o.attempts), r.code)
                    }
                    ItemOutcome.FAILED -> db.outbox().markFailed(o.seq, o.revision, r.code ?: r.message)
                }
            }
            if (!anyProgress) break   // todo quedó para reintento o rechazado: no insistir en este ciclo
        }
        return applied to retryLater
    }

    /**
     * Una vez por arranque de la app, lo que el servidor rechazó se vuelve a intentar: un rechazo puede deberse a
     * un problema del servidor ya corregido (como un permiso faltante) y si no, la cola quedaba atorada para siempre.
     * Un cambio de marca rechazado se descarta y la marca se vuelve a bajar de la nube: podría traer el nombre o los
     * colores vacíos y borrarlos allá.
     */
    private suspend fun recoverRejected() {
        if (recovered) return
        db.withTransaction {
            if (db.outbox().countFailed(Entities.BUSINESS) > 0) {
                db.outbox().deleteFailed(Entities.BUSINESS)
                db.kv().delete(K_BIZ_SINCE)
            }
            db.outbox().resetFailed()
        }
        recovered = true
    }

    private fun iso(ms: Long?): String? = ms?.let { Instant.ofEpochMilli(it).toString() }
    private fun parseMs(s: String?): Long? = s?.let { OffsetDateTime.parse(it).toInstant().toEpochMilli() }

    private suspend fun buildItem(o: OutboxEntity): JsonObject? {
        val data: JsonObject = when (o.entity) {
            Entities.PRODUCT -> {
                val p = db.products().get(o.entityId) ?: return null
                buildJsonObject {
                    put("id", p.id); put("name", p.name); put("price_cents", p.priceCents); put("cost_cents", p.costCents)
                    put("kind", p.kind); put("description", p.description)
                    // Solo se anuncia la foto que ya está en la nube.
                    put("photo_path", p.photoPath); put("photo_version", p.photoUploadedVersion)
                    put("hidden", p.hidden); put("sort_order", p.sortOrder)
                    put("track_stock", p.trackStock); put("low_stock_threshold", p.lowStockThreshold)
                    put("duration_minutes", if (p.kind == "service") p.durationMinutes else null)
                    put("created_at", iso(p.createdAt)); put("deleted_at", iso(p.deletedAt))
                }
            }
            Entities.SALE -> {
                val s = db.sales().get(o.entityId) ?: return null
                buildJsonObject {
                    put("id", s.id); put("product_id", s.productId); put("quantity", s.quantity)
                    put("unit_price_cents", s.unitPriceCents); put("unit_cost_cents", s.unitCostCents)
                    put("sold_at", iso(s.soldAt)); put("tz_offset_minutes", s.tzOffsetMinutes)
                    put("voided", s.voided); put("voided_at", iso(s.voidedAt)); put("device_id", s.deviceId)
                    put("created_at", iso(s.createdAt))
                }
            }
            Entities.SETTINGS -> {
                val s = db.settings().get() ?: return null
                buildJsonObject {
                    put("button_size", s.buttonSize); put("cutoff_minutes", s.cutoffMinutes)
                    put("sound_enabled", s.soundEnabled); put("vibration_enabled", s.vibrationEnabled)
                    put("keep_screen_on", s.keepScreenOn); put("theme", s.theme); put("photos_wifi_only", s.photosWifiOnly)
                    put("push_daily_summary", s.pushDailySummary); put("push_subscription_alerts", s.pushSubscriptionAlerts)
                    put("push_announcements", s.pushAnnouncements); put("push_summary_minutes", s.pushSummaryMinutes)
                    put("language", AppLanguage.resolved())
                }
            }
            Entities.BUSINESS -> {
                val b = db.business().get() ?: return null
                buildJsonObject {
                    put("trade_name", b.tradeName); put("logo_path", b.logoPath); put("logo_version", b.logoUploadedVersion)
                    put("color_primary", b.colorPrimary); put("color_secondary", b.colorSecondary); put("color_accent", b.colorAccent)
                    put("timezone", b.timezone); put("hours", json.parseToJsonElement(b.hoursJson))
                }
            }
            Entities.STOCK -> {
                val m = db.stock().get(o.entityId) ?: return null
                buildJsonObject {
                    put("id", m.id); put("product_id", m.productId); put("delta", m.delta)
                    put("reason", m.reason); put("note", m.note); put("created_at", iso(m.createdAt))
                }
            }
            else -> return null
        }
        return buildJsonObject { put("entity", o.entity); put("op", "upsert"); put("data", data) }
    }

    // ------------------------------------------------------------------ Descarga

    private suspend fun pullAll(onStage: ((String, Int) -> Unit)?): Int {
        var n = 0
        onStage?.invoke(STAGE_SETTINGS, 0); n += pullSettings()
        onStage?.invoke(STAGE_BUSINESS, 0); n += pullBusiness()
        n += pullPaged(STAGE_PRODUCTS, "pull_products", K_PROD_SINCE, K_PROD_ID, onStage) { el ->
            mergeProduct(json.decodeFromJsonElement(RemoteProduct.serializer(), el))
        }
        n += pullPaged(STAGE_SALES, "pull_sales", K_SALE_SINCE, K_SALE_ID, onStage) { el ->
            mergeSale(json.decodeFromJsonElement(RemoteSale.serializer(), el))
        }
        n += pullPaged(STAGE_STOCK, "pull_stock_movements", K_STOCK_SINCE, K_STOCK_ID, onStage) { el ->
            val r = json.decodeFromJsonElement(RemoteStockMovement.serializer(), el)
            db.stock().insert(StockMovementEntity(r.id, r.productId, r.delta, r.reason, r.note, parseMs(r.createdAt)!!))
            r.updatedAt to r.id
        }
        return n
    }

    /** Paginación por cursor (updated_at, id); el cursor se guarda tras cada página (RF-SYN-17). */
    private suspend fun pullPaged(
        stage: String, fn: String, sinceKey: String, idKey: String,
        onStage: ((String, Int) -> Unit)?, merge: suspend (JsonElement) -> Pair<String, String>,
    ): Int {
        var total = 0
        while (true) {
            val since = db.kv().get(sinceKey); val sinceId = db.kv().get(idKey)
            val rows = api.rpc(fn, buildJsonObject {
                put("p_since", since); put("p_since_id", sinceId); put("p_limit", SyncRules.PULL_PAGE)
            }) as? JsonArray ?: break
            if (rows.isEmpty()) break
            var last: Pair<String, String>? = null
            db.withTransaction {
                for (el in rows) last = merge(el)
                last?.let { (ts, id) ->
                    db.kv().put(KeyValueEntity(sinceKey, ts)); db.kv().put(KeyValueEntity(idKey, id))
                }
            }
            total += rows.size
            onStage?.invoke(stage, total)
            if (rows.size < SyncRules.PULL_PAGE) break
        }
        return total
    }

    /** "Gana el último cambio" del servidor, salvo que haya un cambio local aún sin subir (RF-SYN-09). */
    private suspend fun mergeProduct(r: RemoteProduct): Pair<String, String> {
        if (db.outbox().isPending(Entities.PRODUCT, r.id) == 0) {
            val local = db.products().get(r.id)
            val sameFile = local?.photoLocalPath != null && local.photoVersion == r.photoVersion && r.photoPath != null
            if (!sameFile) images.delete(local?.photoLocalPath)
            db.products().upsert(ProductEntity(
                id = r.id, name = r.name, priceCents = r.priceCents, costCents = r.costCents, kind = r.kind,
                description = r.description,
                photoLocalPath = if (sameFile) local?.photoLocalPath else null,
                photoPath = r.photoPath, photoVersion = r.photoVersion, photoUploadedVersion = r.photoVersion,
                hidden = r.hidden, sortOrder = r.sortOrder, trackStock = r.trackStock, lowStockThreshold = r.lowStockThreshold, durationMinutes = r.durationMinutes,
                createdAt = parseMs(r.createdAt)!!, updatedAt = parseMs(r.updatedAt)!!, deletedAt = parseMs(r.deletedAt),
            ))
        }
        return r.updatedAt to r.id
    }

    private suspend fun mergeSale(r: RemoteSale): Pair<String, String> {
        val local = db.sales().get(r.id)
        val voided = r.voided || (local?.voided == true)
        db.sales().upsert(SaleEntity(
            id = r.id, productId = r.productId, quantity = r.quantity, unitPriceCents = r.unitPriceCents,
            unitCostCents = r.unitCostCents, soldAt = parseMs(r.soldAt)!!, tzOffsetMinutes = r.tzOffsetMinutes,
            voided = voided, voidedAt = local?.voidedAt ?: parseMs(r.voidedAt),
            deviceId = r.deviceId ?: "", createdAt = parseMs(r.createdAt)!!,
        ))
        return r.updatedAt to r.id
    }

    private suspend fun pullSettings(): Int {
        val rows = api.rpc("pull_settings", buildJsonObject { put("p_since", db.kv().get(K_SET_SINCE)) }) as? JsonArray ?: return 0
        val r = rows.firstOrNull()?.let { json.decodeFromJsonElement(RemoteSettings.serializer(), it) } ?: return 0
        db.withTransaction {
            if (db.outbox().isPending(Entities.SETTINGS, Entities.SINGLETON_ID) == 0) {
                val local = db.settings().get() ?: SettingsEntity()
                db.settings().upsert(local.copy(
                    buttonSize = r.buttonSize, cutoffMinutes = r.cutoffMinutes, soundEnabled = r.soundEnabled,
                    vibrationEnabled = r.vibrationEnabled, keepScreenOn = r.keepScreenOn, theme = r.theme,
                    photosWifiOnly = r.photosWifiOnly, pushDailySummary = r.pushDailySummary,
                    pushSubscriptionAlerts = r.pushSubscriptionAlerts, pushAnnouncements = r.pushAnnouncements,
                    pushSummaryMinutes = r.pushSummaryMinutes,
                ))
            }
            db.kv().put(KeyValueEntity(K_SET_SINCE, r.updatedAt))
        }
        return 1
    }

    private suspend fun pullBusiness(): Int {
        val rows = api.rpc("pull_business", buildJsonObject { put("p_since", db.kv().get(K_BIZ_SINCE)) }) as? JsonArray ?: return 0
        val r = rows.firstOrNull()?.let { json.decodeFromJsonElement(RemoteBusiness.serializer(), it) } ?: return 0
        db.withTransaction {
            if (db.outbox().isPending(Entities.BUSINESS, Entities.SINGLETON_ID) == 0) {
                val local = db.business().get() ?: BusinessEntity()
                val sameLogo = local.logoLocalPath != null && local.logoVersion == r.logoVersion && r.logoPath != null
                // Si el fondo cambiado aquí aún no se sube, se conserva el local; si no, se toma el de la nube.
                val bgSynced = (db.kv().get(K_BACKGROUND) ?: "") == (local.colorBackground ?: "")
                if (bgSynced) db.kv().put(KeyValueEntity(K_BACKGROUND, r.colorBackground ?: ""))
                if (!sameLogo) images.delete(local.logoLocalPath)
                db.business().upsert(local.copy(
                    tradeName = r.tradeName, logoPath = r.logoPath, logoVersion = r.logoVersion, logoUploadedVersion = r.logoVersion,
                    logoLocalPath = if (sameLogo) local.logoLocalPath else null,
                    colorPrimary = r.colorPrimary, colorSecondary = r.colorSecondary, colorAccent = r.colorAccent,
                    colorBackground = if (bgSynced) r.colorBackground else local.colorBackground,
                    timezone = r.timezone, hoursJson = (r.hours ?: JsonArray(emptyList())).let { if (it is JsonNull) "[]" else it.toString() },
                ))
            }
            db.kv().put(KeyValueEntity(K_BIZ_SINCE, r.updatedAt))
        }
        return 1
    }

    /** Descarga las fotos que faltan en el teléfono (RF-SYN-14). Un error con una foto no detiene las demás. */
    private suspend fun downloadPhotos() {
        if (wifiOnlyBlocked()) return
        for (p in db.products().pendingPhotoDownloads()) {
            val path = p.photoPath ?: continue
            val bytes = try { api.download("product-photos", path) } catch (e: ApiException) { continue }
            val file = images.saveDownloaded(bytes, p.id, p.photoVersion)
            db.withTransaction {
                val current = db.products().get(p.id)
                if (current != null && current.photoVersion == p.photoVersion && current.photoLocalPath == null)
                    db.products().upsert(current.copy(photoLocalPath = file))
                else images.delete(file)
            }
        }
    }

    /** Logotipo del negocio: un solo archivo <uid>/logo.png en business-logos (RF-NEG-03). */
    private suspend fun uploadLogo() {
        val uid = sessions.current()?.userId ?: return
        val b = db.business().get() ?: return
        val local = b.logoLocalPath ?: return
        if (b.logoUploadedVersion >= b.logoVersion || wifiOnlyBlocked()) return
        val bytes = runCatching { images.read(local) }.getOrNull() ?: return
        val path = "$uid/logo.png"
        api.upload("business-logos", path, bytes, "image/png")
        db.withTransaction {
            val current = db.business().get() ?: return@withTransaction
            if (current.logoVersion == b.logoVersion) {
                db.business().upsert(current.copy(logoPath = path, logoUploadedVersion = b.logoVersion))
                db.outbox().enqueue(Entities.BUSINESS, Entities.SINGLETON_ID)
            }
        }
    }

    private suspend fun downloadLogo() {
        val b = db.business().get() ?: return
        val path = b.logoPath ?: return
        if (b.logoLocalPath != null || wifiOnlyBlocked()) return
        val bytes = try { api.download("business-logos", path) } catch (e: ApiException) { return }
        val file = images.saveLogoBytes(bytes, b.logoVersion)
        db.withTransaction {
            val current = db.business().get()
            if (current != null && current.logoVersion == b.logoVersion && current.logoLocalPath == null)
                db.business().upsert(current.copy(logoLocalPath = file))
            else images.delete(file)
        }
    }

    /** El color de fondo viaja aparte de push_changes (PATCH directo a business_profiles). */
    private suspend fun pushBackground() {
        val uid = sessions.current()?.userId ?: return
        val bg = db.business().get()?.colorBackground ?: ""
        if ((db.kv().get(K_BACKGROUND) ?: "") == bg) return
        api.patch("business_profiles", "user_id=eq.$uid", buildJsonObject { put("color_background", bg.ifEmpty { null }) })
        db.kv().put(KeyValueEntity(K_BACKGROUND, bg))
    }

    /** El idioma de la app cambió (o es la primera vez): el servidor lo usa para las notificaciones. */
    private suspend fun queueLanguageIfChanged() {
        val lang = AppLanguage.resolved()
        if (db.kv().get(K_LANGUAGE) == lang) return
        db.withTransaction {
            db.outbox().enqueue(Entities.SETTINGS, Entities.SINGLETON_ID)
            db.kv().put(KeyValueEntity(K_LANGUAGE, lang))
        }
    }

    /** Preferencia "subir y bajar imágenes solo con Wi-Fi". */
    private suspend fun wifiOnlyBlocked(): Boolean {
        if (db.settings().get()?.photosWifiOnly != true) return false
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return true
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    companion object {
        const val K_LAST_SUCCESS = "sync.last_success"
        const val K_RESTORED = "restore.done"
        private const val K_PROD_SINCE = "pull.products.since"
        private const val K_PROD_ID = "pull.products.id"
        private const val K_SALE_SINCE = "pull.sales.since"
        private const val K_SALE_ID = "pull.sales.id"
        private const val K_STOCK_SINCE = "pull.stock.since"
        private const val K_STOCK_ID = "pull.stock.id"
        private const val K_LANGUAGE = "push.language"
        private const val K_BACKGROUND = "push.background"
        private const val K_SET_SINCE = "pull.settings.since"
        private const val K_BIZ_SINCE = "pull.business.since"
        /** Ya se reintentaron los rechazos en este arranque de la app. */
        @Volatile private var recovered = false
        const val STAGE_SETTINGS = "settings"
        const val STAGE_BUSINESS = "business"
        const val STAGE_PRODUCTS = "products"
        const val STAGE_SALES = "sales"
        const val STAGE_PHOTOS = "photos"
        const val STAGE_STOCK = "stock"
    }
}
