package com.example.quranicthreads.data.supabase

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class SupabaseAuthRepository(
    private val sessionStore: SupabaseSessionStore,
) {
    companion object {
        private const val REAUTHENTICATION_MESSAGE =
            "Your cloud session is no longer valid on this device. Please sign in again to resume syncing."
        private const val PASSWORD_RESET_REDIRECT_URL = "quranicthreads://auth"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000
    }

    private val refreshMutex = Mutex()

    val session: Flow<SupabaseSession?> = sessionStore.session

    suspend fun signUp(
        email: String,
        password: String,
    ): Result<SupabaseSession?> = withContext(Dispatchers.IO) {
        runCatching {
            val response = requestJson(
                path = "/auth/v1/signup",
                method = "POST",
                body = JSONObject().apply {
                    put("email", email.trim())
                    put("password", password)
                },
            )
            val session = response.optJSONObject("session")
            val accessToken = session?.optString("access_token").orEmpty().ifBlank { response.optString("access_token") }
            val refreshToken = session?.optString("refresh_token").orEmpty().ifBlank { response.optString("refresh_token") }
            if (accessToken.isBlank() || refreshToken.isBlank()) {
                return@runCatching null
            }
            parseSession(response).also { sessionStore.save(it) }
        }
    }

    suspend fun signIn(email: String, password: String): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        runCatching {
            val response = requestJson(
                path = "/auth/v1/token?grant_type=password",
                method = "POST",
                body = JSONObject().apply {
                    put("email", email.trim())
                    put("password", password)
                },
            )
            parseSession(response).also { sessionStore.save(it) }
        }
    }

    suspend fun requestPasswordReset(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requestJson(
                path = "/auth/v1/recover",
                method = "POST",
                body = JSONObject().apply {
                    put("email", email.trim())
                    put("redirect_to", PASSWORD_RESET_REDIRECT_URL)
                },
            )
            Unit
        }
    }

    suspend fun completePasswordRecovery(callbackUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val params = parseCallbackParams(callbackUrl)
            val accessToken = params["access_token"].orEmpty()
            val refreshToken = params["refresh_token"].orEmpty()
            val type = params["type"].orEmpty()
            if (!type.equals("recovery", ignoreCase = true)) {
                error("This password reset link is not valid for recovery.")
            }
            if (accessToken.isBlank() || refreshToken.isBlank()) {
                error("The password reset link is missing the required session tokens.")
            }

            val userResponse = requestJson(
                path = "/auth/v1/user",
                method = "GET",
                accessToken = accessToken,
            )
            val userId = userResponse.optString("id")
            val email = userResponse.optString("email")
            if (userId.isBlank() || email.isBlank()) {
                error("Supabase did not return a valid recovery user.")
            }

            sessionStore.save(
                SupabaseSession(
                    userId = userId,
                    email = email,
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                ),
            )
        }
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = getValidSession().getOrThrow()
            requestJson(
                path = "/auth/v1/user",
                method = "PUT",
                body = JSONObject().apply {
                    put("password", newPassword)
                },
                accessToken = session.accessToken,
            )
            Unit
        }
    }

    suspend fun signOut(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = sessionStore.session.first()
            if (session != null) {
                runCatching {
                    requestJson(
                        path = "/auth/v1/logout",
                        method = "POST",
                        accessToken = session.accessToken,
                    )
                }.onFailure { error ->
                    if (!error.requiresReauthentication()) {
                        throw error
                    }
                }
            }
            sessionStore.clear()
        }
    }

    suspend fun getValidSession(): Result<SupabaseSession> = withContext(Dispatchers.IO) {
        runCatching {
            val currentSession = sessionStore.session.first() ?: error("You are not signed in.")
            val validation = request(
                path = "/auth/v1/user",
                method = "GET",
                accessToken = currentSession.accessToken,
            )
            when (validation.code) {
                in 200..299 -> currentSession
                401 -> refreshSessionOrRequireSignIn(currentSession.refreshToken)
                403 -> {
                    if (validation.requiresSessionRefresh()) {
                        refreshSessionOrRequireSignIn(currentSession.refreshToken)
                    } else {
                        throw validation.toSupabaseError("Could not validate your session.")
                    }
                }
                else -> throw validation.toSupabaseError("Could not validate your session.")
            }
        }
    }

    private suspend fun refreshSessionOrRequireSignIn(refreshToken: String): SupabaseSession {
        return refreshMutex.withLock {
            val latestSession = sessionStore.session.first()
            if (latestSession != null && latestSession.refreshToken != refreshToken) {
                return latestSession
            }

            try {
                val response = requestJson(
                    path = "/auth/v1/token?grant_type=refresh_token",
                    method = "POST",
                    body = JSONObject().apply {
                        put("refresh_token", refreshToken)
                    },
                )
                parseSession(response).also { sessionStore.save(it) }
            } catch (error: Throwable) {
                if (error.requiresReauthentication()) {
                    sessionStore.clear()
                    throw IllegalStateException(REAUTHENTICATION_MESSAGE)
                }
                throw error
            }
        }
    }

    private fun parseSession(json: JSONObject): SupabaseSession {
        val session = json.optJSONObject("session")
        val accessToken = session?.optString("access_token").orEmpty().ifBlank { json.optString("access_token") }
        val refreshToken = session?.optString("refresh_token").orEmpty().ifBlank { json.optString("refresh_token") }
        val user = session?.optJSONObject("user") ?: json.optJSONObject("user")
        val userId = user?.optString("id").orEmpty()
        val email = user?.optString("email").orEmpty()
        if (accessToken.isBlank() || refreshToken.isBlank() || userId.isBlank() || email.isBlank()) {
            error("Supabase did not return a valid session.")
        }
        return SupabaseSession(
            userId = userId,
            email = email,
            accessToken = accessToken,
            refreshToken = refreshToken,
        )
    }

    private fun requestJson(
        path: String,
        method: String,
        body: JSONObject? = null,
        accessToken: String? = null,
    ): JSONObject {
        val response = request(path, method, body?.toString(), accessToken)
        if (response.code !in 200..299) {
            throw response.toSupabaseError("Supabase request failed.")
        }
        return JSONObject(response.body.ifBlank { "{}" })
    }

    private fun request(
        path: String,
        method: String,
        body: String? = null,
        accessToken: String? = null,
    ): HttpResponse {
        val connection = (URL("${SupabaseConfig.PROJECT_URL}$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            if (!accessToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            doInput = true
            if (body != null) {
                doOutput = true
                outputStream.bufferedWriter().use { it.write(body) }
            }
        }
        val responseCode = connection.responseCode
        val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
        val responseBody = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        connection.disconnect()
        return HttpResponse(responseCode, responseBody)
    }

    private data class HttpResponse(
        val code: Int,
        val body: String,
    )

    private class SupabaseApiException(
        val statusCode: Int,
        val errorCode: String?,
        override val message: String,
    ) : IllegalStateException(message)

    private fun HttpResponse.toSupabaseError(defaultMessage: String): SupabaseApiException {
        val errorJson = runCatching { JSONObject(body) }.getOrNull()
        val message = errorJson?.optString("msg")
            ?.takeIf { it.isNotBlank() }
            ?: errorJson?.optString("message")?.takeIf { it.isNotBlank() }
            ?: body.ifBlank { defaultMessage }
        val errorCode = errorJson?.optString("error_code")?.takeIf { it.isNotBlank() }
        return SupabaseApiException(
            statusCode = code,
            errorCode = errorCode,
            message = message,
        )
    }

    private fun HttpResponse.requiresSessionRefresh(): Boolean {
        val error = toSupabaseError("Could not validate your session.")
        return error.statusCode in listOf(401, 403) && (
            error.errorCode.equals("bad_jwt", ignoreCase = true) ||
                error.errorCode.equals("session_not_found", ignoreCase = true) ||
                error.message.contains("expired", ignoreCase = true) ||
                error.message.contains("session", ignoreCase = true)
            )
    }

    private fun Throwable.requiresReauthentication(): Boolean {
        if (this !is SupabaseApiException) return false
        if (statusCode !in listOf(401, 403)) return false
        return errorCode.equals("session_not_found", ignoreCase = true) ||
            errorCode.equals("bad_jwt", ignoreCase = true) ||
            errorCode.equals("refresh_token_not_found", ignoreCase = true) ||
            errorCode.equals("refresh_token_already_used", ignoreCase = true) ||
            message.contains("session", ignoreCase = true) ||
            message.contains("refresh token", ignoreCase = true) ||
            message.contains("jwt", ignoreCase = true)
    }

    private fun parseCallbackParams(url: String): Map<String, String> {
        val values = linkedMapOf<String, String>()
        val questionIndex = url.indexOf('?')
        if (questionIndex >= 0) {
            addParams(url.substring(questionIndex + 1).substringBefore('#'), values)
        }
        val fragmentIndex = url.indexOf('#')
        if (fragmentIndex >= 0) {
            addParams(url.substring(fragmentIndex + 1), values)
        }
        return values
    }

    private fun addParams(raw: String, destination: MutableMap<String, String>) {
        if (raw.isBlank()) return
        raw.split('&')
            .mapNotNull { part ->
                val pieces = part.split('=', limit = 2)
                val key = pieces.firstOrNull()?.trim().orEmpty()
                if (key.isBlank()) return@mapNotNull null
                val value = pieces.getOrNull(1).orEmpty()
                key to java.net.URLDecoder.decode(value, Charsets.UTF_8.name())
            }
            .forEach { (key, value) ->
                destination[key] = value
            }
    }
}
