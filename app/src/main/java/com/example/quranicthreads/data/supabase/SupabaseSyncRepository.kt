package com.example.quranicthreads.data.supabase

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

class SupabaseSyncRepository(
    private val authRepository: SupabaseAuthRepository,
) {
    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000
    }

    suspend fun hasCloudBackup(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val session = authRepository.getValidSession().getOrThrow()
            val encodedUserId = URLEncoder.encode("eq.${session.userId}", "UTF-8")
            val response = request(
                path = "/rest/v1/user_backups?select=user_id&user_id=$encodedUserId&limit=1",
                method = "GET",
                accessToken = session.accessToken,
            )
            response.requireSuccess()
            JSONArray(response.body.ifBlank { "[]" }).length() > 0
        }
    }

    suspend fun uploadBackup(backupJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = authRepository.getValidSession().getOrThrow()
            val body = JSONObject().apply {
                put("user_id", session.userId)
                put("backup_json", backupJson)
                put("backup_version", 1)
                put("device_label", "android")
            }
            request(
                path = "/rest/v1/user_backups?on_conflict=user_id",
                method = "POST",
                accessToken = session.accessToken,
                body = JSONArray().put(body).toString(),
                prefer = "resolution=merge-duplicates,return=minimal",
            ).requireSuccess()
        }
    }

    suspend fun downloadBackup(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val session = authRepository.getValidSession().getOrThrow()
            val encodedUserId = URLEncoder.encode("eq.${session.userId}", "UTF-8")
            val response = request(
                path = "/rest/v1/user_backups?select=backup_json,updated_at&user_id=$encodedUserId&order=updated_at.desc&limit=1",
                method = "GET",
                accessToken = session.accessToken,
            )
            response.requireSuccess()
            val rows = JSONArray(response.body.ifBlank { "[]" })
            if (rows.length() == 0) error("No cloud backup was found for this account yet.")
            rows.getJSONObject(0).optString("backup_json").takeIf { it.isNotBlank() }
                ?: error("Cloud backup data was empty.")
        }
    }

    private fun request(
        path: String,
        method: String,
        accessToken: String,
        body: String? = null,
        prefer: String? = null,
    ): HttpResponse {
        val connection = (URL("${SupabaseConfig.PROJECT_URL}$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            if (!prefer.isNullOrBlank()) {
                setRequestProperty("Prefer", prefer)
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
    ) {
        fun requireSuccess() {
            if (code !in 200..299) {
                val errorJson = runCatching { JSONObject(body) }.getOrNull()
                val message = errorJson?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: errorJson?.optString("msg")?.takeIf { it.isNotBlank() }
                    ?: body.ifBlank { "Supabase sync request failed." }
                error(message)
            }
        }
    }
}
