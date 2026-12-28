package com.parth.reverie.core.firebase

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.parth.reverie.R

/**
 * Official Android Credential Manager wrapper for Google Sign-In.
 * Requires the Web OAuth Client ID generated into R.string.default_web_client_id
 * from app/google-services.json, and matching SHA-1/SHA-256 fingerprint registered
 * in Firebase Console for the APK's signing key.
 */
object GoogleCredentialHelper {
    suspend fun requestGoogleIdToken(activityContext: Context): Result<String> {
        val webClientId = runCatching {
            activityContext.getString(R.string.default_web_client_id)
        }.getOrNull().orEmpty()

        if (webClientId.isBlank()) {
            return Result.failure(
                IllegalStateException("Google Sign-In is not configured for this build."),
            )
        }

        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activityContext,
                request = request,
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(googleCred.idToken)
            } else {
                Result.failure(IllegalStateException("Could not read your Google account credentials."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(GoogleSignInCancelledException())
        } catch (_: NoCredentialException) {
            Result.failure(
                IllegalStateException("No Google account is available on this device. Try signing in with email instead."),
            )
        } catch (_: GoogleIdTokenParsingException) {
            Result.failure(IllegalStateException("Google Sign-In returned an invalid credential. Please try again."))
        } catch (e: GetCredentialException) {
            val msg = e.message.orEmpty()
            val friendly = when {
                msg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    msg.contains("10:", ignoreCase = true) ||
                    msg.contains("28444", ignoreCase = true) ->
                    "Google Sign-In could not verify this app build. Add the signing key SHA-1 fingerprint in Firebase Console."
                msg.contains("network", ignoreCase = true) ->
                    "You appear to be offline. Check your connection and try again."
                msg.isNotBlank() -> msg
                else -> "Google Sign-In could not be completed. Please try again."
            }
            Result.failure(IllegalStateException(friendly, e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Google Sign-In failed. Please try again.", e))
        }
    }

    suspend fun clearCredentialState(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}

class GoogleSignInCancelledException : Exception("Google sign-in was cancelled.")
