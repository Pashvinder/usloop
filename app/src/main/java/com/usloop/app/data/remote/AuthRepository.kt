package com.usloop.app.data.remote

import com.usloop.app.data.local.AppPreferences
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class AuthRepository(
    private val client: SupabaseClient,
    private val preferences: AppPreferences
) {
    val sessionStatus: Flow<SessionStatus>
        get() = client.auth.sessionStatus

    fun currentUserId(): String? = client.auth.currentUserOrNull()?.id

    fun currentUsername(): String? {
        val metaName = client.auth.currentUserOrNull()?.userMetadata?.get("username")?.toString()
            ?.trim('"')
        return metaName ?: preferences.cachedUsername
    }

    suspend fun signUp(rawUsername: String, password: String): Result<String> {
        val username = rawUsername.trim()
        val validationError = validateCredentials(username, password)
        if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

        return runCatching {
            client.auth.signUpWith(Email) {
                email = "$username@users.usloop.app"
                this.password = password
                data = buildJsonObject {
                    put("username", username)
                }
            }
            preferences.cachedUsername = username
            username
        }.recoverCatching { throwable ->
            throw IllegalStateException(friendlyAuthError(throwable, isSignUp = true))
        }
    }

    suspend fun logIn(rawUsername: String, password: String): Result<String> {
        val username = rawUsername.trim()
        val validationError = validateCredentials(username, password)
        if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

        return runCatching {
            client.auth.signInWith(Email) {
                email = "$username@users.usloop.app"
                this.password = password
            }
            val userId = client.auth.currentUserOrNull()?.id
            val resolvedUsername = if (userId != null) {
                runCatching {
                    client.postgrest["profiles"]
                        .select {
                            filter { eq("id", userId) }
                        }
                        .decodeSingleOrNull<ProfileDto>()
                        ?.username
                }.getOrNull() ?: username
            } else {
                username
            }
            preferences.cachedUsername = resolvedUsername
            resolvedUsername
        }.recoverCatching { throwable ->
            throw IllegalStateException(friendlyAuthError(throwable, isSignUp = false))
        }
    }

    suspend fun logOut() {
        runCatching { client.auth.signOut() }
        preferences.cachedUsername = null
    }

    companion object {
        private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,20}$")

        fun validateCredentials(username: String, password: String): String? {
            if (!USERNAME_REGEX.matches(username)) {
                return "Username must be 3-20 characters using only a-z, 0-9, or _."
            }
            if (password.length < 6) {
                return "Password must be at least 6 characters."
            }
            return null
        }

        private fun friendlyAuthError(t: Throwable, isSignUp: Boolean): String {
            val msg = t.message.orEmpty().lowercase()
            return when {
                "already registered" in msg || "user already" in msg || "duplicate" in msg ->
                    "That username is already taken. Try a different one."
                "invalid login credentials" in msg || "invalid_credentials" in msg ->
                    "Wrong username or password. Check and try again."
                "unable to resolve host" in msg || "timeout" in msg || "connect" in msg || "network" in msg ->
                    "No internet connection. Connect to Wi-Fi or mobile data and try again."
                isSignUp -> "Could not create account. Check your connection and try again."
                else -> "Could not log in. Check your username, password, and connection."
            }
        }
    }
}
