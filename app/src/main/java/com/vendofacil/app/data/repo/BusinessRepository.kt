package com.vendofacil.app.data.repo

import android.net.Uri
import androidx.room.withTransaction
import com.vendofacil.app.core.DayHours
import com.vendofacil.app.core.Interval
import com.vendofacil.app.data.images.CropRect
import com.vendofacil.app.data.images.ImageStore
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.BusinessEntity
import com.vendofacil.app.data.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable private data class IntervalJson(val open: String, val close: String)
@Serializable private data class DayJson(val day: Int, val closed: Boolean = false, val intervals: List<IntervalJson> = emptyList())

/** Marca del negocio y horario (RF-NEG): se guarda en Room y se sincroniza como la entidad "business" (RF-NEG-19). */
class BusinessRepository(
    private val db: AppDatabase,
    private val images: ImageStore,
    private val sync: SyncScheduler,
    private val json: Json,
) {
    fun observe(): Flow<BusinessEntity> = db.business().observe().map { it ?: BusinessEntity() }

    suspend fun current(): BusinessEntity = db.business().get() ?: BusinessEntity()

    private suspend fun save(transform: (BusinessEntity) -> BusinessEntity) {
        db.withTransaction {
            val before = current()
            val after = transform(before)
            if (after == before) return@withTransaction
            db.business().upsert(after)
            db.outbox().enqueue(Entities.BUSINESS, Entities.SINGLETON_ID)
        }
        sync.requestSoon()
    }

    suspend fun saveBrand(tradeName: String?, primary: String?, secondary: String?, accent: String?, background: String?) {
        save { it.copy(tradeName = tradeName?.trim()?.takeIf { n -> n.isNotEmpty() }, colorPrimary = primary, colorSecondary = secondary,
            colorAccent = accent, colorBackground = background) }
    }

    /** Nuevo logotipo: PNG cuadrado de 512 px; la versión sube para que los demás teléfonos lo descarguen. */
    suspend fun setLogo(source: Uri, crop: CropRect?) {
        val b = current()
        val version = b.logoVersion + 1
        val file = images.saveLogo(source, version, crop)
        save { it.copy(logoLocalPath = file, logoVersion = version) }
        if (b.logoLocalPath != null && b.logoLocalPath != file) images.delete(b.logoLocalPath)
    }

    suspend fun removeLogo() {
        val b = current()
        if (b.logoLocalPath == null && b.logoPath == null) return
        save { it.copy(logoLocalPath = null, logoPath = null, logoVersion = it.logoVersion + 1, logoUploadedVersion = it.logoVersion + 1) }
        images.delete(b.logoLocalPath)
    }

    /** Restablecer la marca (RF-NEG-09): nombre, logotipo y colores por defecto; el horario se conserva. */
    suspend fun resetBrand() {
        removeLogo()
        save { it.copy(tradeName = null, colorPrimary = null, colorSecondary = null, colorAccent = null, colorBackground = null) }
    }

    fun decodeHours(raw: String): List<DayHours> = runCatching {
        json.decodeFromString(ListSerializer(DayJson.serializer()), raw)
            .map { d -> DayHours(d.day, d.closed, d.intervals.map { Interval(it.open, it.close) }) }
    }.getOrDefault(emptyList())

    suspend fun saveHours(week: List<DayHours>, timezone: String) {
        val raw = json.encodeToString(ListSerializer(DayJson.serializer()),
            week.sortedBy { it.day }.map { d -> DayJson(d.day, d.closed, if (d.closed) emptyList() else d.intervals.map { IntervalJson(it.open, it.close) }) })
        save { it.copy(hoursJson = raw, timezone = timezone) }
    }
}
