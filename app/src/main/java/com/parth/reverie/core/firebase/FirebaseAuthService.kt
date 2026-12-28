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
import com.google.firebase.auth.UserProfileChangeRequest
import com.parth.reverie.domain.models.AccountMigrationPlanner
import com.parth.reverie.domain.models.AuthAccountState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class AuthOperationResult(
    val account: AuthAccountState,
    val preservedGuestUid: Boolean = false,
)

interface ReverieAuthService {
    val currentState: AuthAccountState
    fun observeAuthState(): Flow<AuthAccountState>
    suspend fun ensureGuestAnonymousSession(): Result<AuthAccountState>
    suspend fun registerOrLinkWithEmail(
        email: String,
        password: String,
        displayName: String,
    ): Result<AuthOperationResult>
    suspend fun signInWithEmail(email: String, password: String): Result<AuthAccountState>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun signOut()
    suspend fun deleteCurrentAccount(): Result<Unit>
}

/**
 * Production Firebase Authentication service supporting:
 * - Guest-first Firebase Anonymous Authentication
 * - Safe UID-preserving guest-to-account migration via credential linking
 * - Email/password registration, sign-in, password reset, logout, and account deletion
 */
@Singleton
class FirebaseAuthServiceImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : ReverieAuthService {

    override val currentState: AuthAccountState
        get() = firebaseAuth.currentUser.toAuthAccountState()

    override fun observeAuthState(): Flow<AuthAccountState> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser.toAuthAccountState())
        }
        trySend(firebaseAuth.currentUser.toAuthAccountState())
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override suspend fun ensureGuestAnonymousSession(): Result<AuthAccountState> {
        firebaseAuth.currentUser?.let { existing ->
            return Result.success(existing.toAuthAccountState())
        }
        return runCatching {
            val result = firebaseAuth.signInAnonymously().await()
            result.user.toAuthAccountState()
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun registerOrLinkWithEmail(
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

        val currentUser = firebaseAuth.currentUser
        val decision = AccountMigrationPlanner.planUpgradeFrom(currentUser.toAuthAccountState())

        return runCatching {
            val user: FirebaseUser
            val preservedUid: Boolean
            if (decision.shouldLinkAnonymousAccount && currentUser != null) {
                // Guest-to-account migration: preserve exact Firebase UID!
                val credential = EmailAuthProvider.getCredential(cleanEmail, password)
                val linked = currentUser.linkWithCredential(credential).await()
                user = linked.user ?: error("Linked account missing user profile.")
                preservedUid = true
            } else {
                val created = firebaseAuth.createUserWithEmailAndPassword(cleanEmail, password).await()
                user = created.user ?: error("Created account missing user profile.")
                preservedUid = false
            }

            if (cleanName.isNotEmpty()) {
                val profileUpdate = UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanName)
                    .build()
                runCatching { user.updateProfile(profileUpdate).await() }
            }

            AuthOperationResult(
                account = user.toAuthAccountState(),
                preservedGuestUid = preservedUid,
            )
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthAccountState> {
        val cleanEmail = email.trim()
        if (cleanEmail.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter both your email and password."))
        }
        return runCatching {
            val result = firebaseAuth.signInWithEmailAndPassword(cleanEmail, password).await()
            result.user.toAuthAccountState()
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

    override suspend fun signOut() {
        firebaseAuth.signOut()
    }

    override suspend fun deleteCurrentAccount(): Result<Unit> {
        val user = firebaseAuth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in account to delete."))
        return runCatching {
            user.delete().await()
            Unit
        }.recoverCatching { throwable ->
            throw IllegalStateException(mapFriendlyAuthError(throwable), throwable)
        }
    }

    private fun FirebaseUser?.toAuthAccountState(): AuthAccountState =
        if (this == null) {
            AuthAccountState(
                uid = null,
                email = null,
                displayName = null,
                isAnonymous = true,
                isAuthenticated = false,
            )
        } else {
            AuthAccountState(
                uid = uid,
                email = email,
                displayName = displayName,
                isAnonymous = isAnonymous,
                isAuthenticated = true,
            )
        }

    companion object {
        fun mapFriendlyAuthError(throwable: Throwable): String = when (throwable) {
            is FirebaseAuthWeakPasswordException -> "Please choose a stronger password (at least 6 characters)."
            is FirebaseAuthInvalidCredentialsException -> "That email or password doesn't look right. Please check and try again."
            is FirebaseAuthInvalidUserException -> "No account was found with that email address."
            is FirebaseAuthUserCollisionException -> "An account already exists with this email. Sign in instead — your local guest data will stay safe."
            is FirebaseAuthRecentLoginRequiredException -> "For security, please sign out and sign back in before deleting your account."
            is FirebaseNetworkException -> "You appear to be offline. Your local data is safe; try again when connected."
            else -> {
                val msg = throwable.message.orEmpty()
                when {
                    msg.contains("ADMIN_ONLY_OPERATION", ignoreCase = true) ||
                        msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                        "This sign-in method isn't enabled in Firebase Console yet. Enable Anonymous and Email/Password providers in Authentication > Sign-in method."
                    msg.isNotBlank() -> msg
                    else -> "Authentication could not be completed. Please try again."
                }
            }
        }
    }
}
