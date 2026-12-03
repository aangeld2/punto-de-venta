package com.vendofacil.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** Negocio visto por un cliente (directorio, "mis negocios" e inicio). */
@Serializable
data class BusinessCard(
    val id: String,
    @SerialName("trade_name") val tradeName: String = "",
    val category: String? = null,
    val description: String? = null,
    val address: String? = null,
    val phone: String? = null,
    @SerialName("logo_path") val logoPath: String? = null,
    @SerialName("logo_version") val logoVersion: Int = 0,
    @SerialName("color_primary") val colorPrimary: String? = null,
    @SerialName("color_secondary") val colorSecondary: String? = null,
    @SerialName("color_accent") val colorAccent: String? = null,
    @SerialName("color_background") val colorBackground: String? = null,
    val timezone: String = "America/Mexico_City",
    val hours: JsonElement? = null,
    @SerialName("booking_enabled") val bookingEnabled: Boolean = true,
    @SerialName("slot_minutes") val slotMinutes: Int = 30,
    @SerialName("points_per_visit") val pointsPerVisit: Int = 10,
    val listed: Boolean = false,
    @SerialName("is_member") val isMember: Boolean = false,
    val points: Int = 0,
    val membership: MembershipDto? = null,
    @SerialName("next_appointment") val nextAppointment: AppointmentDto? = null,
)

@Serializable
data class MembershipDto(
    val id: String,
    @SerialName("plan_name") val planName: String,
    val benefits: String? = null,
    @SerialName("price_cents") val priceCents: Long = 0,
    @SerialName("starts_on") val startsOn: String,
    @SerialName("ends_on") val endsOn: String,
    @SerialName("visits_included") val visitsIncluded: Int? = null,
    @SerialName("visits_used") val visitsUsed: Int = 0,
    val status: String = "active",
)

@Serializable
data class AppointmentDto(
    val id: String,
    @SerialName("business_id") val businessId: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("service_id") val serviceId: String? = null,
    @SerialName("service_name") val serviceName: String,
    @SerialName("price_cents") val priceCents: Long = 0,
    @SerialName("staff_id") val staffId: String? = null,
    @SerialName("staff_name") val staffName: String? = null,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    val status: String,
    val note: String? = null,
    @SerialName("cancelled_by") val cancelledBy: String? = null,
)

@Serializable
data class ServiceDto(
    val id: String,
    val name: String,
    val description: String? = null,
    @SerialName("price_cents") val priceCents: Long = 0,
    @SerialName("duration_minutes") val durationMinutes: Int = 30,
)

@Serializable
data class StaffDto(
    val id: String,
    val name: String,
    val title: String? = null,
    @SerialName("service_ids") val serviceIds: List<String>? = null,
    val active: Boolean = true,
    @SerialName("sort_order") val sortOrder: Int = 0,
)

@Serializable
data class VisitDto(
    val id: String,
    @SerialName("service_name") val serviceName: String? = null,
    val points: Int = 0,
    @SerialName("visited_at") val visitedAt: String,
)

@Serializable
data class LedgerDto(
    val delta: Int,
    val reason: String,
    val note: String? = null,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class PromotionDto(
    val id: String,
    val title: String,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    val recipients: Int = 0,
)

@Serializable
data class ClientHomeDto(
    val business: BusinessCard,
    val points: Int = 0,
    val membership: MembershipDto? = null,
    val memberships: List<MembershipDto> = emptyList(),
    val services: List<ServiceDto> = emptyList(),
    val staff: List<StaffDto> = emptyList(),
    val upcoming: List<AppointmentDto> = emptyList(),
    val past: List<AppointmentDto> = emptyList(),
    val visits: List<VisitDto> = emptyList(),
    val ledger: List<LedgerDto> = emptyList(),
    val promotions: List<PromotionDto> = emptyList(),
)

@Serializable
data class SlotDto(
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String,
    @SerialName("staff_ids") val staffIds: List<String> = emptyList(),
)

@Serializable
data class PlanDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val benefits: String? = null,
    @SerialName("price_cents") val priceCents: Long = 0,
    @SerialName("duration_days") val durationDays: Int = 30,
    @SerialName("visits_included") val visitsIncluded: Int? = null,
    val active: Boolean = true,
)

@Serializable
data class ClientRowDto(
    @SerialName("client_id") val clientId: String,
    val name: String,
    val email: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val points: Int = 0,
    @SerialName("joined_at") val joinedAt: String,
    val notes: String? = null,
    val membership: MembershipDto? = null,
    @SerialName("last_visit_at") val lastVisitAt: String? = null,
    val upcoming: Int = 0,
)

@Serializable
data class ClientDetailDto(
    @SerialName("client_id") val clientId: String,
    val name: String,
    val email: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val points: Int = 0,
    val notes: String? = null,
    @SerialName("joined_at") val joinedAt: String,
    val membership: MembershipDto? = null,
    val memberships: List<MembershipDto> = emptyList(),
    val appointments: List<AppointmentDto> = emptyList(),
    val visits: List<VisitDto> = emptyList(),
    val ledger: List<LedgerDto> = emptyList(),
)

/** Ajustes del directorio y de las reservas (columnas de business_profiles que no viajan en la sincronización). */
@Serializable
data class BookingSettingsDto(
    @SerialName("join_code") val joinCode: String = "",
    val listed: Boolean = false,
    val category: String? = null,
    val description: String? = null,
    val address: String? = null,
    val phone: String? = null,
    @SerialName("points_per_visit") val pointsPerVisit: Int = 10,
    @SerialName("booking_enabled") val bookingEnabled: Boolean = true,
    @SerialName("slot_minutes") val slotMinutes: Int = 30,
    @SerialName("min_notice_minutes") val minNoticeMinutes: Int = 60,
    @SerialName("max_days_ahead") val maxDaysAhead: Int = 30,
)

@Serializable
data class PriceDto(
    val amount: Long? = null,
    val currency: String = "mxn",
    val interval: String = "month",
    @SerialName("interval_count") val intervalCount: Int = 1,
    /** Días gratis antes del primer cobro (solo la primera suscripción de la cuenta). */
    @SerialName("trial_days") val trialDays: Int = 0,
)

/** Aviso recibido (historial): también los que no llegaron al teléfono, por ejemplo con la app desinstalada. */
@Serializable
data class NotificationDto(
    val id: String,
    val kind: String,
    val title: String = "",
    val body: String = "",
    @SerialName("created_at") val createdAt: String,
    val delivered: Boolean = true,
)
