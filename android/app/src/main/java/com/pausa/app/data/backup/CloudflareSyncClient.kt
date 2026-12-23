package com.pausa.app.data.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

sealed class SyncResult {
    data class Success(
        val token: String? = null,
        val backupJson: String? = null,
        val updatedAt: Long = 0L,
    ) : SyncResult()

    data class Error(val message: String, val status: Int? = null) : SyncResult()

    /** Session expired or revoked: the caller must clear the stored token. */
    data object Unauthorized : SyncResult()
}

@Singleton
class CloudflareSyncClient @Inject constructor() {

    private data class Response(val code: Int, val body: String, val updatedAt: Long = 0L)

    suspend fun register(workerUrl: String, email: String, password: String): SyncResult =
        postAuth(workerUrl, "/register", email, password)

    suspend fun login(workerUrl: String, email: String, password: String): SyncResult =
        postAuth(workerUrl, "/login", email, password)

    suspend fun uploadBackup(
        workerUrl: String,
        token: String,
        json: String,
        updatedAtMs: Long = 0L,
    ): SyncResult = withContext(Dispatchers.IO) {
        val base = normalizeHttpsUrl(workerUrl) ?: return@withContext SyncResult.Error("URL deve usar https://")
        val result = executeWithRetry(
            method = "PUT",
            url = "$base/backup",
            token = token,
            body = json,
            extraHeaders = mapOf("X-Backup-Updated-At" to updatedAtMs.toString()),
        )
        when {
            result.isFailure -> SyncResult.Error(result.exceptionOrNull()?.message ?: "Falha de rede")
            else -> {
                val res = result.getOrThrow()
                when (res.code) {
                    in 200..299 -> SyncResult.Success()
                    401 -> SyncResult.Unauthorized
                    409 -> SyncResult.Error("A nuvem tem um backup mais novo. Baixe antes de enviar.", 409)
                    else -> SyncResult.Error(errorMessage(res.body, "Erro HTTP ${res.code} ao enviar backup"), res.code)
                }
            }
        }
    }

    suspend fun downloadBackup(workerUrl: String, token: String): SyncResult =
        withContext(Dispatchers.IO) {
            val base = normalizeHttpsUrl(workerUrl) ?: return@withContext SyncResult.Error("URL deve usar https://")
            val result = executeWithRetry(method = "GET", url = "$base/backup", token = token)
            when {
                result.isFailure -> SyncResult.Error(result.exceptionOrNull()?.message ?: "Falha de rede")
                else -> {
                    val res = result.getOrThrow()
                    when (res.code) {
                        in 200..299 -> SyncResult.Success(backupJson = res.body, updatedAt = res.updatedAt)
                        401 -> SyncResult.Unauthorized
                        404 -> SyncResult.Error("Sem backup na nuvem", 404)
                        else -> SyncResult.Error(errorMessage(res.body, "Erro HTTP ${res.code} ao baixar backup"), res.code)
                    }
                }
            }
        }

    suspend fun logout(workerUrl: String, token: String): SyncResult =
        withContext(Dispatchers.IO) {
            val base = normalizeHttpsUrl(workerUrl) ?: return@withContext SyncResult.Error("URL deve usar https://")
            val result = executeWithRetry(method = "POST", url = "$base/logout", token = token)
            when {
                result.isFailure -> SyncResult.Error(result.exceptionOrNull()?.message ?: "Falha de rede")
                else -> {
                    val res = result.getOrThrow()
                    if (res.code in 200..299 || res.code == 401) SyncResult.Success()
                    else SyncResult.Error(errorMessage(res.body, "Erro HTTP ${res.code}"), res.code)
                }
            }
        }

    private suspend fun postAuth(
        workerUrl: String,
        path: String,
        email: String,
        password: String,
    ): SyncResult = withContext(Dispatchers.IO) {
        val base = normalizeHttpsUrl(workerUrl) ?: return@withContext SyncResult.Error("URL deve usar https://")
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }.toString()
        val result = executeWithRetry(method = "POST", url = "$base$path", body = payload)
        when {
            result.isFailure -> SyncResult.Error(result.exceptionOrNull()?.message ?: "Falha de rede")
            else -> {
                val res = result.getOrThrow()
                if (res.code in 200..299) {
                    val token = runCatching { JSONObject(res.body).optString("token").ifBlank { null } }.getOrNull()
                    SyncResult.Success(token = token)
                } else {
                    SyncResult.Error(errorMessage(res.body, "Erro HTTP ${res.code}"), res.code)
                }
            }
        }
    }

    /**
     * Executes an HTTPS request with up to 3 attempts.
     * Retries only transient failures: network errors, HTTP 429 and 5xx.
     * 4xx responses are returned immediately (no retry).
     */
    private suspend fun executeWithRetry(
        method: String,
        url: String,
        token: String? = null,
        body: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Result<Response> {
        var lastError: Throwable? = null
        for (attempt in 0 until MAX_ATTEMPTS) {
            try {
                val res = executeOnce(method, url, token, body, extraHeaders)
                if (res.code == 429 || res.code >= 500) {
                    lastError = IOException("Erro HTTP ${res.code}")
                    if (attempt < MAX_ATTEMPTS - 1) {
                        delay(BACKOFF_MS * (1L shl attempt))
                        continue
                    }
                }
                return Result.success(res)
            } catch (e: IOException) {
                lastError = e
                if (attempt < MAX_ATTEMPTS - 1) delay(BACKOFF_MS * (1L shl attempt))
            }
        }
        return Result.failure(lastError ?: IOException("Falha de rede"))
    }

    private fun executeOnce(
        method: String,
        url: String,
        token: String?,
        body: String?,
        extraHeaders: Map<String, String>,
    ): Response {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            if (body != null) {
                val bytes = body.toByteArray(Charsets.UTF_8)
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val updatedAt = conn.getHeaderField("X-Backup-Updated-At")?.toLongOrNull() ?: 0L
            return Response(code = code, body = text, updatedAt = updatedAt)
        } finally {
            conn.disconnect()
        }
    }

    private fun errorMessage(body: String, fallback: String): String {
        if (body.isBlank()) return fallback
        val parsed = runCatching { JSONObject(body).optString("error") }.getOrNull()
        return parsed?.takeIf { it.isNotBlank() } ?: body.take(200)
    }

    private fun normalizeHttpsUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (!trimmed.startsWith("https://")) return null
        val parsed = runCatching { URL(trimmed) }.getOrNull() ?: return null
        if (parsed.host.isNullOrBlank()) return null
        return trimmed
    }

    companion object {
        private const val MAX_ATTEMPTS = 3
        private const val BACKOFF_MS = 600L
    }
}
