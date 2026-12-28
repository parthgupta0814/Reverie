package com.parth.reverie.core.firebase

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.parth.reverie.domain.models.AuthAccountState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class AuthOperationResult(
    val account: AuthAccountState,
    val isNewUser: Boolean = false,
)

/**
 * Thrown before deleting cloud data or when Firebase Auth rejects a sensitive operation
 * because the user's sign-in session is too old.
 */
class RecentLoginRequiredException(
    message: String = "For your security, please verify your identity before deleting your account.",
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

interface ReverieAuthService {
    val currentState: AuthAccountState
    fun observeAuthState(): Flow<AuthAccountState>
    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthOperationResult>
    suspend fun registerWithEmail(
        email: String,
        password: String,
        displayName: String,
    ): Result<AuthOperationResult>
    suspend fun signInWithEmail(email: String, password: String): Result<AuthOperationResult>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun updateDisplayName(displayName: String): Result<Unit>
    fun hasPasswordProvider(): Boolean = false
    fun hasGoogleProvider(): Boolean = false
    fun requiresRecentLoginForSensitiveAction(maxAgeMs: Long = RECENT_LOGIN_MAX_AGE_MS): Boolean = false
    suspend fun reauthenticateWithEmail(password: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Email reauthentication is not available."))
    suspend fun reauthenticateWithGoogleIdToken(idToken: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Google reauthentication is not available."))
    suspend fun signOut()
    suspend fun deleteCurrentAccount(): Result<Unit>

    companion object {
        const val RECENT_LOGIN_MAX_AGE_MS = 4 * 60_000L
    }
}

/**
 * Production Firebase Authentication service requiring real sign-in (Google or Email/Password).
 * Guest Mode has been removed completely; any stale anonymous session is treated as signed out.
 */
@Singleton
class FirebaseAuthServiceImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : ReverieAuthService {

    override val currentState: AuthAccountState
        get() = firebaseAuth.currentUser.toSignedInAccountState()

    override fun observeAuthState(): Flow<AuthAccountState> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            if (user != null && user.isAnonymous) {
                // Cleanly end any legacy anonymous guest session
                auth.signOut()
                trySend(AuthAccountState())
            } else {
                trySend(user.toSignedInAccountState())
            }
        }
        val initial = firebaseAuth.currentUser
        if (initial != null && initial.isAnonymous) {
            firebaseAuth.signOut()
            trySend(AuthAccountState())
        } else {
            trySend(initial.toSignedInAccountState())
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthOperationResult> {
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Google sign-in credential was empty."))
        }
        return runCatching {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = firebaseAuth.signInWithCredential(credential).await()
            val user = result.user ?: error("Google sign-in returned no account.")
            AuthOperationResult(
                account = user.toSignedInAccountState(),
                isNewUser = result.additionalUserInfo?.isNewUser == true,
            )
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun registerWithEmail(
        email: String,
        password: String,
        displayName: String,
    ): Result<AuthOperationResult> {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }

        return runCatching {
            val created = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
            val user = created.user ?: error("Account creation failed.")
            if (cleanName.isNotEmpty()) {
                val profileUpdate = UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                runCatching { user.updateProfile(profileUpdate).await() }
            }
            AuthOperationResult(
                account = user.toSignedInAccountState(),
                isNewUser = true,
            )
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun signInWithEmail(
        email: String,
        password: String,
    ): Result<AuthOperationResult> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter both your email and password."))
        }
        return runCatching {
            val result = firebaseAuth.signInWithEmailAndPassword(cleanEmail, password).await()
            val user = result.user ?: error("Sign-in returned no account.")
            AuthOperationResult(
                account = user.toSignedInAccountState(),
                isNewUser = result.additionalUserInfo?.isNewUser == true,
            )
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Enter your account email address first."))
        }
        return runCatching {
            firebaseAuth.sendPasswordResetEmail(cleanEmail).await()
            Unit
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun updateDisplayName(displayName: String): Result<Unit> {
        val user = firebaseAuth.currentUser ?: return Result.success(Unit)
        return runCatching {
            val update = UserProfileChangeRequest.Builder()
                .setDisplayName(displayName.trim())
                .build()
            user.updateProfile(update).await()
            Unit
        }
    }

    @Volatile
    private var lastReauthenticatedAtMs: Long = 0L

    override fun hasPasswordProvider(): Boolean =
        firebaseAuth.currentUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true

    override fun hasGoogleProvider(): Boolean =
        firebaseAuth.currentUser?.providerData?.any { it.providerId == GoogleAuthProvider.PROVIDER_ID } == true

    override fun requiresRecentLoginForSensitiveAction(maxAgeMs: Long): Boolean {
        val user = firebaseAuth.currentUser ?: return true
        val now = System.currentTimeMillis()
        if (lastReauthenticatedAtMs > 0L && (now - lastReauthenticatedAtMs) <= maxAgeMs) {
            return false
        }
        val lastSignIn = user.metadata?.lastSignInTimestamp ?: 0L
        return lastSignIn <= 0L || (now - lastSignIn) > maxAgeMs
    }

    override suspend fun reauthenticateWithEmail(password: String): Result<Unit> {
        val user = firebaseAuth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in account."))
        val email = user.email
            ?: return Result.failure(IllegalStateException("Your account does not have an email address."))
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your password to confirm."))
        }
        return runCatching {
            val credential = EmailAuthProvider.getCredential(email, password)
            user.reauthenticate(credential).await()
            lastReauthenticatedAtMs = System.currentTimeMillis()
            Unit
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun reauthenticateWithGoogleIdToken(idToken: String): Result<Unit> {
        val user = firebaseAuth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in account."))
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Google sign-in credential was empty."))
        }
        return runCatching {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            user.reauthenticate(credential).await()
            lastReauthenticatedAtMs = System.currentTimeMillis()
            Unit
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun signOut() {
        lastReauthenticatedAtMs = 0L
        firebaseAuth.signOut()
    }

    override suspend fun deleteCurrentAccount(): Result<Unit> {
        val user = firebaseAuth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in account to delete."))
        return runCatching {
            user.delete().await()
            lastReauthenticatedAtMs = 0L
            Unit
        }.recoverCatching { throwable ->
            if (throwable is FirebaseAuthRecentLoginRequiredException) {
                throw RecentLoginRequiredException(cause = throwable)
            }
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    private fun FirebaseUser?.toSignedInAccountState(): AuthAccountState =
        if (this == null || isAnonymous) {
            AuthAccountState(
                uid = null,
                email = null,
                displayName = null,
                isAnonymous = false,
                isAuthenticated = false,
            )
        } else {
            AuthAccountState(
                uid = uid,
                email = email,
                displayName = displayName,
                isAnonymous = false,
                isAuthenticated = true,
            )
        }

    companion object {
        fun mapFriendlyAuthError(throwable: Throwable): String = when (throwable) {
            is FirebaseAuthWeakPasswordException ->
                "Please choose a stronger password (at least 6 characters)."
            is FirebaseAuthInvalidCredentialsException ->
                "That email or password doesn't look right. Please check and try again."
            is FirebaseAuthInvalidUserException ->
                "No account was found with that email address."
            is FirebaseAuthUserCollisionException ->
                "An account already exists with this email. Please sign in instead."
            is FirebaseAuthRecentLoginRequiredException ->
                "For your security, please sign out and sign back in before deleting your account."
            is FirebaseNetworkException ->
                "Unable to connect right now. Check your internet connection and try again."
            else -> {
                val msg = throwable.message.orEmpty()
                when {
                    msg.contains("ADMIN_ONLY_OPERATION", ignoreCase = true) ||
                        msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                        "This sign-in option is temporarily unavailable. Please try another method."
                    msg.contains("network", ignoreCase = true) ->
                        "Unable to connect right now. Check your internet connection and try again."
                    msg.isNotBlank() -> msg
                    else -> "Sign-in could not be completed. Please try again."
                }
            }
        }
    }
}
