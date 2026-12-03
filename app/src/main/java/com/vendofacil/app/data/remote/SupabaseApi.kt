package com.vendofacil.app.data.remote

import com.vendofacil.app.data.session.Session
import com.vendofacil.app.data.session.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

/** Error HTTP del servidor con su código (p. ej. "account_mismatch", "product_limit_reached"). */
class ApiException(val status: Int, val code: String?, message: String) : Exception(message)

/** La sesión ya no es válida (revocada o cuenta eliminada): hay que volver a iniciar sesión (RF-AUT-15). */
class SessionExpiredException : Exception("La sesión expiró")

/** Sin conexión o el servidor no respondió. */
class NetworkException(cause: Throwable) : Exception("Sin conexión", cause)

/**
 * Cliente mínimo del backend en Supabase: Auth (inicio con Google y renovación), RPC de PostgREST,
 * Storage y Edge Functions. Contrato completo en docs/API.md del repositorio del backend.
 */
class SupabaseApi(
    private val http: OkHttpClient,
    private val baseUrl: String,
    private val apiKey: String,
    private val sessions: SessionStore,
    private val json: Json,
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val refreshLock = Mutex()

    // ------------------------------------------------------------------ Auth

    /** Intercambia el token de Google por una sesión (RF-AUT-03). [rawNonce] es el nonce SIN hash. */
    suspend fun signInWithGoogle(idToken: String, rawNonce: String): Pair<Session, JsonObject> {
        val body = buildJsonObject {
            put("provider", "google"); put("id_token", idToken); put("nonce", rawNonce)
        }
        val res = call(Request.Builder().url("$baseUrl/auth/v1/token?grant_type=id_token")
            .header("apikey", apiKey).post(body.toString().toRequestBody(jsonType)).build())
        val obj = parseObject(res)
        val session = toSession(obj)
        sessions.save(session)
        return session to (obj["user"]?.jsonObject ?: JsonObject(emptyMap()))
    }

    private fun toSession(obj: JsonObject): Session {
        val user = obj["user"]!!.jsonObject
        val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600
        val expiresAt = obj["expires_at"]?.jsonPrimitive?.longOrNull ?: (System.currentTimeMillis() / 1000 + expiresIn)
        return Session(
            accessToken = obj["access_token"]!!.jsonPrimitive.content,
            refreshToken = obj["refresh_token"]!!.jsonPrimitive.content,
            expiresAt = expiresAt,
            userId = user["id"]!!.jsonPrimitive.content,
            email = user["email"]?.jsonPrimitive?.contentOrNull,
        )
    }

    /** Token de acceso vigente; lo renueva si vence en menos de un minuto (RF-AUT-07, RF-SYN-22). */
    private suspend fun accessToken(force: Boolean = false): String {
        refreshLock.lock()
        try {
            return refreshLocked(force)
        } finally {
            refreshLock.unlock()
        }
    }

    private suspend fun refreshLocked(force: Boolean): String {
        val s = sessions.current() ?: throw SessionExpiredException()
        if (!force && s.expiresAt - 60 > System.currentTimeMillis() / 1000) return s.accessToken
        val body = buildJsonObject { put("refresh_token", s.refreshToken) }
        val res = try {
            call(Request.Builder().url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .header("apikey", apiKey).post(body.toString().toRequestBody(jsonType)).build())
        } catch (e: ApiException) {
            if (e.status in 400..499) throw SessionExpiredException() else throw e
        }
        val renewed = toSession(parseObject(res))
        sessions.save(renewed)
        return renewed.accessToken
    }

    suspend fun signOut() {
        runCatching { authed { token -> Request.Builder().url("$baseUrl/auth/v1/logout").bearer(token).post(ByteArray(0).toRequestBody()).build() } }
    }

    // ------------------------------------------------------------------ PostgREST

    suspend fun rpc(fn: String, args: JsonObject = JsonObject(emptyMap()), publicCall: Boolean = false): JsonElement {
        val build = { token: String? ->
            Request.Builder().url("$baseUrl/rest/v1/rpc/$fn").header("apikey", apiKey)
                .apply { if (token != null) bearer(token) }
                .post(args.toString().toRequestBody(jsonType)).build()
        }
        val text = if (publicCall) call(build(null)) else authed { build(it) }
        return if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
    }

    /** Actualiza columnas de una tabla propia (PostgREST, protegido por RLS). [filter] p. ej. "user_id=eq.<uid>". */
    suspend fun patch(table: String, filter: String, body: JsonObject) {
        authed { token ->
            Request.Builder().url("$baseUrl/rest/v1/$table?$filter").header("apikey", apiKey).bearer(token)
                .header("Prefer", "return=minimal")
                .patch(body.toString().toRequestBody(jsonType)).build()
        }
    }

    /** Lee filas propias (PostgREST, RLS). [query] p. ej. "select=*&order=name". */
    suspend fun select(table: String, query: String): JsonElement {
        val text = authed { token ->
            Request.Builder().url("$baseUrl/rest/v1/$table?$query").header("apikey", apiKey).bearer(token).get().build()
        }
        return if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
    }

    /** Inserta o actualiza (upsert por clave primaria) y devuelve las filas guardadas. */
    suspend fun upsert(table: String, body: JsonElement): JsonElement {
        val text = authed { token ->
            Request.Builder().url("$baseUrl/rest/v1/$table").header("apikey", apiKey).bearer(token)
                .header("Prefer", "return=representation,resolution=merge-duplicates")
                .post(body.toString().toRequestBody(jsonType)).build()
        }
        return if (text.isBlank()) JsonNull else json.parseToJsonElement(text)
    }

    suspend fun deleteRows(table: String, filter: String) {
        authed { token ->
            Request.Builder().url("$baseUrl/rest/v1/$table?$filter").header("apikey", apiKey).bearer(token)
                .header("Prefer", "return=minimal").delete().build()
        }
    }

    // ------------------------------------------------------------------ Storage

    suspend fun upload(bucket: String, path: String, bytes: ByteArray, contentType: String) {
        authed { token ->
            Request.Builder().url("$baseUrl/storage/v1/object/$bucket/$path").bearer(token)
                .header("x-upsert", "true").header("cache-control", "3600")
                .post(bytes.toRequestBody(contentType.toMediaType())).build()
        }
    }

    suspend fun download(bucket: String, path: String): ByteArray = withContext(Dispatchers.IO) {
        var token = accessToken()
        repeat(2) { attempt ->
            val req = Request.Builder().url("$baseUrl/storage/v1/object/authenticated/$bucket/$path").bearer(token).get().build()
            val res = execute(req)
            res.use {
                if (it.isSuccessful) return@withContext it.body!!.bytes()
                if (it.code == 401 && attempt == 0) { token = accessToken(force = true); return@use }
                throw ApiException(it.code, null, "No se pudo descargar la imagen (${it.code})")
            }
        }
        throw SessionExpiredException()
    }

    suspend fun removeObjects(bucket: String, paths: List<String>) {
        if (paths.isEmpty()) return
        val body = buildJsonObject { putJsonArray("prefixes") { paths.forEach { add(it) } } }
        authed { token ->
            Request.Builder().url("$baseUrl/storage/v1/object/$bucket").bearer(token)
                .delete(body.toString().toRequestBody(jsonType)).build()
        }
    }

    // ------------------------------------------------------------------ Edge Functions

    suspend fun function(name: String, body: JsonObject): JsonObject = parseObjectText(authed { token ->
        Request.Builder().url("$baseUrl/functions/v1/$name").header("apikey", apiKey).bearer(token)
            .post(body.toString().toRequestBody(jsonType)).build()
    })

    // ------------------------------------------------------------------ Infraestructura

    private fun Request.Builder.bearer(token: String) = header("Authorization", "Bearer $token")

    /** Ejecuta con sesión; ante un 401 renueva el token una vez y reintenta. */
    private suspend fun authed(build: (String) -> Request): String {
        return try {
            call(build(accessToken()))
        } catch (e: ApiException) {
            if (e.status != 401) throw e
            call(build(accessToken(force = true)))
        }
    }

    private suspend fun execute(req: Request): Response = withContext(Dispatchers.IO) {
        try { http.newCall(req).execute() } catch (e: IOException) { throw NetworkException(e) }
    }

    /** Devuelve el cuerpo como texto o lanza [ApiException] con el código de error del servidor. */
    private suspend fun call(req: Request): String {
        val res = execute(req)
        val text = try { withContext(Dispatchers.IO) { res.body?.string().orEmpty() } } finally { res.close() }
        if (res.isSuccessful) return text
        val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
        // PostgREST: {code, message}; Auth: {error_code, msg}; funciones: {error, message}
        val code = obj?.let {
            (it["error"] ?: it["error_code"])?.jsonPrimitive?.contentOrNull
                ?: it["message"]?.jsonPrimitive?.contentOrNull?.takeIf { m -> Regex("^[a-z_]+$").matches(m) }
                ?: it["code"]?.jsonPrimitive?.contentOrNull
        }
        val message = obj?.let { (it["message"] ?: it["msg"] ?: it["error_description"])?.jsonPrimitive?.contentOrNull }
        throw ApiException(res.code, code, message ?: "Error ${res.code}")
    }

    private fun parseObject(text: String): JsonObject = json.parseToJsonElement(text).jsonObject
    private fun parseObjectText(text: String): JsonObject =
        if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text).jsonObject
}
