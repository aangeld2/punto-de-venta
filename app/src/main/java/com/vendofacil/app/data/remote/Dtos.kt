package com.vendofacil.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class RemoteProduct(
    val id: String,
    val name: String,
    @SerialName("price_cents") val priceCents: Long,
    @SerialName("cost_cents") val costCents: Long? = null,
    val kind: String = "product",
    val description: String? = null,
    @SerialName("photo_path") val photoPath: String? = null,
    @SerialName("photo_version") val photoVersion: Int = 0,
    val hidden: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null,
    @SerialName("track_stock") val trackStock: Boolean = false,
    @SerialName("low_stock_threshold") val lowStockThreshold: Int? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
)

@Serializable
data class RemoteStockMovement(
    val id: String,
    @SerialName("product_id") val productId: String,
    val delta: Int,
    val reason: String,
    val note: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class RemoteSale(
    val id: String,
    @SerialName("product_id") val productId: String,
    val quantity: Int = 1,
    @SerialName("unit_price_cents") val unitPriceCents: Long,
    @SerialName("unit_cost_cents") val unitCostCents: Long? = null,
    @SerialName("sold_at") val soldAt: String,
    @SerialName("tz_offset_minutes") val tzOffsetMinutes: Int = 0,
    val voided: Boolean = false,
    @SerialName("voided_at") val voidedAt: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class RemoteSettings(
    @SerialName("button_size") val buttonSize: Int = 3,
    @SerialName("cutoff_minutes") val cutoffMinutes: Int = 0,
    @SerialName("sound_enabled") val soundEnabled: Boolean = true,
    @SerialName("vibration_enabled") val vibrationEnabled: Boolean = true,
    @SerialName("keep_screen_on") val keepScreenOn: Boolean = false,
    val theme: String = "system",
    @SerialName("photos_wifi_only") val photosWifiOnly: Boolean = false,
    @SerialName("push_daily_summary") val pushDailySummary: Boolean = false,
    @SerialName("push_subscription_alerts") val pushSubscriptionAlerts: Boolean = true,
    @SerialName("push_announcements") val pushAnnouncements: Boolean = true,
    @SerialName("push_summary_minutes") val pushSummaryMinutes: Int = 1260,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class RemoteBusiness(
    @SerialName("trade_name") val tradeName: String? = null,
    @SerialName("logo_path") val logoPath: String? = null,
    @SerialName("logo_version") val logoVersion: Int = 0,
    @SerialName("color_primary") val colorPrimary: String? = null,
    @SerialName("color_secondary") val colorSecondary: String? = null,
    @SerialName("color_accent") val colorAccent: String? = null,
    @SerialName("color_background") val colorBackground: String? = null,
    val timezone: String = "America/Mexico_City",
    val hours: JsonElement? = null,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class AccessStatusDto(
    val state: String = "none",
    @SerialName("is_entitled") val isEntitled: Boolean = false,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("entitled_until") val entitledUntil: String? = null,
    @SerialName("auto_renewing") val autoRenewing: Boolean = false,
    @SerialName("offline_grace_days") val offlineGraceDays: Int = 7,
    @SerialName("min_app_version_code") val minAppVersionCode: Int = 1,
    val maintenance: Boolean = false,
    @SerialName("server_time") val serverTime: String? = null,
)

@Serializable
data class AccountCounts(
    @SerialName("products_total") val productsTotal: Long = 0,
    @SerialName("products_active") val productsActive: Long = 0,
    @SerialName("sales_total") val salesTotal: Long = 0,
    @SerialName("stock_total") val stockTotal: Long = 0,
)

@Serializable
data class AccountSummary(
    @SerialName("has_data") val hasData: Boolean = false,
    val counts: AccountCounts = AccountCounts(),
)

@Serializable
data class PushResult(
    val index: Int,
    val entity: String? = null,
    val id: String? = null,
    val status: String,
    val code: String? = null,
    val message: String? = null,
)

@Serializable
data class AppConfigDto(
    @SerialName("min_app_version_code") val minAppVersionCode: Int = 1,
    val maintenance: Boolean = false,
    @SerialName("privacy_url") val privacyUrl: String? = null,
    @SerialName("terms_url") val termsUrl: String? = null,
)
