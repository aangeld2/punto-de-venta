package com.vendofacil.app.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class Session(
    val accessToken: String,
    val refreshToken: String,
    /** Segundos epoch en que vence el token de acceso. */
    val expiresAt: Long,
    val userId: String,
    val email: String? = null,
)

/** Cifra con una llave AES-GCM que vive en el almacén de llaves de Android y nunca sale del equipo. */
class CryptoBox(private val alias: String) {
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val out = c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decrypt(encoded: String): String? = runCatching {
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        String(c.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    }.getOrNull()
}

/** Sesión del backend guardada cifrada (RF-AUT-07, RNF-SEG). */
class SessionStore(context: Context, private val json: Json) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val crypto = CryptoBox("vendofacil_session")
    private val _session = MutableStateFlow(load())
    val session: StateFlow<Session?> = _session

    private fun load(): Session? = prefs.getString("s", null)
        ?.let { crypto.decrypt(it) }
        ?.let { runCatching { json.decodeFromString(Session.serializer(), it) }.getOrNull() }

    fun current(): Session? = _session.value

    fun save(s: Session) {
        prefs.edit().putString("s", crypto.encrypt(json.encodeToString(Session.serializer(), s))).apply()
        _session.value = s
    }

    fun clear() {
        prefs.edit().clear().apply()
        _session.value = null
    }
}

/** Identificador de instalación: se usa como device_id de las ventas y para las notificaciones. */
class DeviceIds(context: Context) {
    private val prefs = context.getSharedPreferences("device", Context.MODE_PRIVATE)
    val installationId: String = prefs.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString("installation_id", it).apply()
    }
}
