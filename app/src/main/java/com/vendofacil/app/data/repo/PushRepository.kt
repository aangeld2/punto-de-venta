package com.vendofacil.app.data.repo

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.vendofacil.app.BuildConfig
import com.vendofacil.app.data.remote.NotificationDto
import com.vendofacil.app.data.remote.SupabaseApi
import com.vendofacil.app.data.session.DeviceIds
import com.vendofacil.app.locale.AppLanguage
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Registro del teléfono para notificaciones push (RF-NOT-03/04/05). */
class PushRepository(private val context: Context, private val api: SupabaseApi, private val device: DeviceIds, private val json: Json) {

    /** Avisos de los últimos 90 días, del más nuevo al más viejo. */
    suspend fun history(limit: Int = 100): List<NotificationDto> {
        val rows = api.rpc("my_notifications", buildJsonObject { put("p_limit", limit) })
        return if (rows is JsonArray) json.decodeFromJsonElement(ListSerializer(NotificationDto.serializer()), rows) else emptyList()
    }

    /** En Android 13+ hace falta el permiso; antes, las notificaciones están permitidas por defecto. */
    fun hasPermission(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Al iniciar sesión, al abrir la app y cuando FCM renueva el token. Sin permiso no se registra. */
    suspend fun register(token: String? = null) {
        if (!hasPermission()) return
        val t = token ?: FirebaseMessaging.getInstance().token.await()
        api.rpc("register_push_device", buildJsonObject {
            put("p_device_id", device.installationId); put("p_fcm_token", t)
            put("p_app_version_code", BuildConfig.VERSION_CODE); put("p_locale", AppLanguage.resolved())
        })
    }

    /** Al cerrar sesión o eliminar la cuenta: este teléfono deja de recibir avisos. */
    suspend fun unregister() {
        runCatching { api.rpc("unregister_push_device", buildJsonObject { put("p_device_id", device.installationId) }) }
        runCatching { FirebaseMessaging.getInstance().deleteToken().await() }
    }
}
