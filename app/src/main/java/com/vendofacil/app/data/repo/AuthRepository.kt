package com.vendofacil.app.data.repo

import com.vendofacil.app.data.images.ImageStore
import com.vendofacil.app.data.local.AppDatabase
import com.vendofacil.app.data.local.ProfileEntity
import com.vendofacil.app.data.remote.AccountSummary
import com.vendofacil.app.data.remote.SupabaseApi
import com.vendofacil.app.data.session.Session
import com.vendofacil.app.data.session.SessionStore
import com.vendofacil.app.data.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Versión de los textos legales que el usuario acepta al entrar (RF-AUT-06). Súbala al cambiarlos. */
const val LEGAL_VERSION = "1.0"

/** Sesión, cuenta y borrado de datos (RF-AUT, RF-CTA). */
class AuthRepository(
    private val api: SupabaseApi,
    private val sessions: SessionStore,
    private val db: AppDatabase,
    private val images: ImageStore,
    private val sync: SyncScheduler,
    private val json: Json,
    private val push: PushRepository,
) {
    val session: StateFlow<Session?> = sessions.session
    fun isSignedIn() = sessions.current() != null
    fun userId(): String? = sessions.current()?.userId

    /** Inicio con Google (RF-AUT-02..05): crea o actualiza el perfil y dice si la cuenta ya tiene datos. */
    suspend fun signIn(idToken: String, rawNonce: String): AccountSummary {
        val (session, user) = api.signInWithGoogle(idToken, rawNonce)
        val meta = user["user_metadata"]?.jsonObject
        fun m(vararg keys: String) = keys.firstNotNullOfOrNull { meta?.get(it)?.jsonPrimitive?.contentOrNull }
        db.profile().upsert(ProfileEntity(
            userId = session.userId, email = session.email,
            displayName = m("full_name", "name"), avatarUrl = m("avatar_url", "picture"),
        ))
        val summary = api.rpc("register_profile", buildJsonObject {
            put("p_terms_version", LEGAL_VERSION); put("p_privacy_version", LEGAL_VERSION)
        })
        sync.ensurePeriodic()
        runCatching { push.register() }
        return json.decodeFromJsonElement(AccountSummary.serializer(), summary)
    }

    /** ¿La cuenta ya tiene datos en la nube? Decide entre restaurar o empezar de cero (RF-AUT-05). */
    suspend fun accountSummary(): AccountSummary =
        json.decodeFromJsonElement(AccountSummary.serializer(), api.rpc("get_account_summary"))

    suspend fun pendingChanges(): Int = db.outbox().count()

    /** Cierre de sesión (RF-AUT-11..13): borra del teléfono los datos, las fotos, los tokens y los trabajos. */
    suspend fun signOut() {
        push.unregister()
        api.signOut()
        wipeLocal()
    }

    /** El servidor dijo que la sesión ya no vale (RF-AUT-15). */
    suspend fun onSessionRevoked() = wipeLocal()

    /** Eliminación de la cuenta (RF-CTA-02/03/05): requiere conexión; el servidor borra todo en cascada. */
    suspend fun deleteAccount() {
        push.unregister()
        api.function("delete-account", buildJsonObject { put("confirm", "ELIMINAR") })
        wipeLocal()
    }

    private suspend fun wipeLocal() {
        sync.cancelAll()
        withContext(Dispatchers.IO) { db.clearAllTables() }
        images.clearAll()
        sessions.clear()
    }
}
