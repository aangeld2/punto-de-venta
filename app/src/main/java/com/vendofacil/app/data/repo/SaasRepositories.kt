package com.vendofacil.app.data.repo

import android.content.Context
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.KeyValueEntity
import com.vendofacil.app.data.remote.AppointmentDto
import com.vendofacil.app.data.remote.BookingSettingsDto
import com.vendofacil.app.data.remote.BusinessCard
import com.vendofacil.app.data.remote.ClientDetailDto
import com.vendofacil.app.data.remote.ClientHomeDto
import com.vendofacil.app.data.remote.ClientRowDto
import com.vendofacil.app.data.remote.MembershipDto
import com.vendofacil.app.data.remote.PlanDto
import com.vendofacil.app.data.remote.PriceDto
import com.vendofacil.app.data.remote.PromotionDto
import com.vendofacil.app.data.remote.SlotDto
import com.vendofacil.app.data.remote.StaffDto
import com.vendofacil.app.data.remote.SupabaseApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.time.LocalDate

/** Avisos push recibidos con la app abierta: las pantallas con datos en vivo se recargan al instante. */
object RefreshBus {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events
    fun emit(kind: String) { _events.tryEmit(kind) }
}

private fun <T> Json.list(el: JsonElement, s: KSerializer<T>): List<T> =
    if (el is JsonArray) decodeFromJsonElement(ListSerializer(s), el) else emptyList()

// ===================================================================================================== Rol

/** Rol de la cuenta: "owner" (dueño de un negocio) o "client" (cliente de uno o varios negocios). */
class RoleRepository(private val api: SupabaseApi, private val db: AppDatabase) {
    fun observe(): Flow<String?> = db.kv().observe(K_ROLE)

    /** Lee el rol del servidor; sin conexión se conserva el guardado. */
    suspend fun refresh(): String? {
        val el = api.rpc("get_my_role")
        val role = (el as? JsonPrimitive)?.contentOrNull
        db.kv().put(KeyValueEntity(K_ROLE, role))
        return role
    }

    suspend fun set(role: String) {
        api.rpc("set_role", buildJsonObject { put("p_role", role) })
        db.kv().put(KeyValueEntity(K_ROLE, role))
    }

    companion object {
        const val K_ROLE = "role"
        const val K_CLIENT_BUSINESS = "client_business"
        const val K_CLIENT_CARD = "client_business_card"
        const val OWNER = "owner"
        const val CLIENT = "client"
    }
}

// ===================================================================================================== Cliente

/** Lo que usa un cliente: directorio, unirse, inicio del negocio, horarios disponibles y reservas. */
class ClientRepository(
    private val context: Context,
    private val api: SupabaseApi,
    private val db: AppDatabase,
    private val json: Json,
) {
    /** Negocio elegido en este teléfono (el cliente puede pertenecer a varios). */
    fun observeSelectedId(): Flow<String?> = db.kv().observe(RoleRepository.K_CLIENT_BUSINESS)

    /** Última tarjeta conocida del negocio elegido: sirve para pintar su marca aun sin conexión. */
    fun observeSelectedCard(): Flow<BusinessCard?> = db.kv().observe(RoleRepository.K_CLIENT_CARD).map { raw ->
        raw?.let { runCatching { json.decodeFromString(BusinessCard.serializer(), it) }.getOrNull() }
    }

    suspend fun select(card: BusinessCard?) {
        db.kv().put(KeyValueEntity(RoleRepository.K_CLIENT_BUSINESS, card?.id))
        db.kv().put(KeyValueEntity(RoleRepository.K_CLIENT_CARD, card?.let { json.encodeToString(BusinessCard.serializer(), it) }))
    }

    suspend fun myBusinesses(): List<BusinessCard> = json.list(api.rpc("my_businesses"), BusinessCard.serializer())

    suspend fun search(query: String): List<BusinessCard> =
        json.list(api.rpc("search_businesses", buildJsonObject { put("p_query", query) }), BusinessCard.serializer())

    suspend fun findByCode(code: String): BusinessCard =
        json.decodeFromJsonElement(BusinessCard.serializer(), api.rpc("find_business_by_code", buildJsonObject { put("p_code", code.trim()) }))

    suspend fun join(businessId: String, code: String?): BusinessCard =
        json.decodeFromJsonElement(BusinessCard.serializer(), api.rpc("join_business", buildJsonObject {
            put("p_business_id", businessId); put("p_code", code?.trim())
        }))

    suspend fun archive(businessId: String) {
        api.rpc("set_business_archived", buildJsonObject { put("p_business_id", businessId); put("p_archived", true) })
    }

    suspend fun home(businessId: String): ClientHomeDto =
        json.decodeFromJsonElement(ClientHomeDto.serializer(), api.rpc("client_home", buildJsonObject { put("p_business_id", businessId) }))

    suspend fun slots(businessId: String, serviceId: String, date: LocalDate, staffId: String?): List<SlotDto> =
        json.list(api.rpc("available_slots", buildJsonObject {
            put("p_business_id", businessId); put("p_service_id", serviceId); put("p_date", date.toString()); put("p_staff_id", staffId)
        }), SlotDto.serializer())

    suspend fun book(businessId: String, serviceId: String, startsAt: String, staffId: String?, note: String?): AppointmentDto =
        json.decodeFromJsonElement(AppointmentDto.serializer(), api.rpc("book_appointment", buildJsonObject {
            put("p_business_id", businessId); put("p_service_id", serviceId); put("p_starts_at", startsAt)
            put("p_staff_id", staffId); put("p_note", note?.takeIf { it.isNotBlank() })
        }))

    suspend fun cancel(appointmentId: String): AppointmentDto =
        json.decodeFromJsonElement(AppointmentDto.serializer(), api.rpc("set_appointment_status", buildJsonObject {
            put("p_id", appointmentId); put("p_status", "cancelled")
        }))

    /** Logotipo del negocio guardado en el teléfono; se vuelve a descargar solo si cambió la versión. */
    suspend fun logoFile(card: BusinessCard): String? {
        val path = card.logoPath ?: return null
        val dir = File(context.filesDir, "client_logos").apply { mkdirs() }
        val file = File(dir, "${card.id}_v${card.logoVersion}.png")
        if (file.exists()) return file.absolutePath
        return runCatching {
            val bytes = api.download("business-logos", path)
            withContext(Dispatchers.IO) {
                dir.listFiles()?.filter { it.name.startsWith(card.id + "_") }?.forEach { it.delete() }
                file.writeBytes(bytes)
            }
            file.absolutePath
        }.getOrNull()
    }
}

// ===================================================================================================== Dueño

/** Lo que el dueño administra en línea: personal, planes, clientes, membresías, agenda y promociones. */
class OwnerRepository(private val api: SupabaseApi, private val json: Json, private val auth: AuthRepository) {
    private fun uid() = auth.userId() ?: error("sin sesión")

    // ---------- Personal
    suspend fun staff(): List<StaffDto> =
        json.list(api.select("staff", "select=id,name,title,service_ids,active,sort_order&order=sort_order,name"), StaffDto.serializer())

    suspend fun saveStaff(id: String?, name: String, title: String?, serviceIds: List<String>?, active: Boolean) {
        api.upsert("staff", buildJsonObject {
            if (id != null) put("id", id)
            put("business_id", uid()); put("name", name.trim()); put("title", title?.trim()?.takeIf { it.isNotEmpty() })
            put("active", active)
            put("service_ids", serviceIds?.takeIf { it.isNotEmpty() }?.let { ids -> buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } } } ?: JsonNull)
        })
    }

    suspend fun deleteStaff(id: String) = api.deleteRows("staff", "id=eq.$id")

    // ---------- Planes
    suspend fun plans(): List<PlanDto> =
        json.list(api.select("membership_plans", "select=*&order=active.desc,name"), PlanDto.serializer())

    suspend fun savePlan(p: PlanDto, isNew: Boolean) {
        api.upsert("membership_plans", buildJsonObject {
            if (!isNew) put("id", p.id)
            put("business_id", uid()); put("name", p.name.trim()); put("description", p.description?.trim()?.takeIf { it.isNotEmpty() })
            put("benefits", p.benefits?.trim()?.takeIf { it.isNotEmpty() }); put("price_cents", p.priceCents)
            put("duration_days", p.durationDays); put("visits_included", p.visitsIncluded); put("active", p.active)
        })
    }

    // ---------- Clientes
    suspend fun clients(query: String?): List<ClientRowDto> =
        json.list(api.rpc("owner_clients", buildJsonObject { put("p_query", query) }), ClientRowDto.serializer())

    suspend fun client(id: String): ClientDetailDto =
        json.decodeFromJsonElement(ClientDetailDto.serializer(), api.rpc("owner_client_detail", buildJsonObject { put("p_client_id", id) }))

    suspend fun saveNotes(clientId: String, notes: String) =
        api.patch("business_clients", "business_id=eq.${uid()}&client_id=eq.$clientId",
            buildJsonObject { put("notes", notes.trim().takeIf { it.isNotEmpty() }) })

    suspend fun assignMembership(clientId: String, planId: String): MembershipDto =
        json.decodeFromJsonElement(MembershipDto.serializer(), api.rpc("assign_membership", buildJsonObject {
            put("p_client_id", clientId); put("p_plan_id", planId)
        }))

    suspend fun cancelMembership(id: String) { api.rpc("cancel_membership", buildJsonObject { put("p_membership_id", id) }) }

    suspend fun recordVisit(clientId: String, service: String?) {
        api.rpc("record_visit", buildJsonObject { put("p_client_id", clientId); put("p_service_name", service) })
    }

    suspend fun adjustPoints(clientId: String, delta: Int, note: String?) {
        api.rpc("adjust_points", buildJsonObject { put("p_client_id", clientId); put("p_delta", delta); put("p_note", note) })
    }

    // ---------- Agenda
    suspend fun agenda(from: LocalDate, to: LocalDate): List<AppointmentDto> =
        json.list(api.rpc("owner_agenda", buildJsonObject { put("p_from", from.toString()); put("p_to", to.toString()) }), AppointmentDto.serializer())

    suspend fun setStatus(id: String, status: String): AppointmentDto =
        json.decodeFromJsonElement(AppointmentDto.serializer(), api.rpc("set_appointment_status", buildJsonObject {
            put("p_id", id); put("p_status", status)
        }))

    suspend fun slots(serviceId: String, date: LocalDate, staffId: String?): List<SlotDto> =
        json.list(api.rpc("available_slots", buildJsonObject {
            put("p_business_id", uid()); put("p_service_id", serviceId); put("p_date", date.toString()); put("p_staff_id", staffId)
        }), SlotDto.serializer())

    suspend fun book(clientId: String, serviceId: String, startsAt: String, staffId: String?, note: String?): AppointmentDto =
        json.decodeFromJsonElement(AppointmentDto.serializer(), api.rpc("owner_book", buildJsonObject {
            put("p_client_id", clientId); put("p_service_id", serviceId); put("p_starts_at", startsAt)
            put("p_staff_id", staffId); put("p_note", note?.takeIf { it.isNotBlank() })
        }))

    // ---------- Promociones
    suspend fun promotions(): List<PromotionDto> =
        json.list(api.select("promotions", "select=id,title,body,created_at,recipients&order=created_at.desc&limit=30"), PromotionDto.serializer())

    /** Devuelve a cuántos clientes se envió. */
    suspend fun sendPromotion(title: String, body: String): Int {
        val r = api.rpc("send_promotion", buildJsonObject { put("p_title", title.trim()); put("p_body", body.trim()) }) as? JsonObject
        return r?.get("recipients")?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
    }

    // ---------- Directorio y reservas
    suspend fun bookingSettings(): BookingSettingsDto {
        val rows = api.select("business_profiles",
            "select=join_code,listed,category,description,address,phone,points_per_visit,booking_enabled,slot_minutes,min_notice_minutes,max_days_ahead&user_id=eq.${uid()}")
        return json.list(rows, BookingSettingsDto.serializer()).firstOrNull() ?: BookingSettingsDto()
    }

    suspend fun saveBookingSettings(s: BookingSettingsDto) {
        api.patch("business_profiles", "user_id=eq.${uid()}", buildJsonObject {
            put("listed", s.listed); put("category", s.category?.trim()?.takeIf { it.isNotEmpty() })
            put("description", s.description?.trim()?.takeIf { it.isNotEmpty() })
            put("address", s.address?.trim()?.takeIf { it.isNotEmpty() }); put("phone", s.phone?.trim()?.takeIf { it.isNotEmpty() })
            put("points_per_visit", s.pointsPerVisit); put("booking_enabled", s.bookingEnabled); put("slot_minutes", s.slotMinutes)
            put("min_notice_minutes", s.minNoticeMinutes); put("max_days_ahead", s.maxDaysAhead)
        })
    }
}

// ===================================================================================================== Stripe

/** Suscripción del dueño con Stripe: la app abre Checkout o el portal en el navegador y luego actualiza el acceso. */
class BillingRepository(private val api: SupabaseApi, private val json: Json, private val access: AccessRepository) {
    suspend fun price(): PriceDto = json.decodeFromJsonElement(PriceDto.serializer(),
        api.function("stripe-billing", buildJsonObject { put("action", "price") }))

    suspend fun checkoutUrl(): String = url("checkout")
    suspend fun portalUrl(): String = url("portal")

    private suspend fun url(action: String): String {
        val r = api.function("stripe-billing", buildJsonObject { put("action", action) })
        return r["url"]?.jsonPrimitive?.contentOrNull ?: error("Stripe no devolvió la dirección de pago")
    }

    /** Lee de nuevo el estado en Stripe (al volver del pago) y guarda el acceso verificado. */
    suspend fun refresh() {
        runCatching { api.function("stripe-billing", buildJsonObject { put("action", "refresh") }) }
        access.refresh()
    }
}
