package com.vendofacil.app.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.util.UUID

sealed interface GoogleResult {
    data class Success(val idToken: String, val rawNonce: String) : GoogleResult
    data object Canceled : GoogleResult
    data object NoAccount : GoogleResult
    data class Error(val message: String) : GoogleResult
}

/**
 * Inicio de sesión nativo con Google mediante Credential Manager (RF-AUT-02).
 * Google recibe el hash SHA-256 del nonce y Supabase el nonce original, como exige la verificación del nonce.
 */
class GoogleSignIn(private val webClientId: String) {
    suspend fun signIn(activityContext: Context): GoogleResult {
        if (webClientId.isBlank()) return GoogleResult.Error("Falta googleWebClientId en local.properties")
        val rawNonce = UUID.randomUUID().toString()
        val hashed = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray()).joinToString("") { "%02x".format(it) }
        val option = GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashed).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val cred = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleResult.Success(GoogleIdTokenCredential.createFrom(cred.data).idToken, rawNonce)
            } else GoogleResult.Error("Respuesta inesperada de Google")
        } catch (e: GetCredentialCancellationException) {
            GoogleResult.Canceled
        } catch (e: NoCredentialException) {
            GoogleResult.NoAccount
        } catch (e: GetCredentialException) {
            GoogleResult.Error(e.message ?: "No se pudo iniciar sesión con Google")
        }
    }
}
