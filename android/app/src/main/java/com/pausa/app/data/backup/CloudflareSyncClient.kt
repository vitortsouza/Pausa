package com.pausa.app.data.backup

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

sealed class SyncResult {
    data class Success(val token: String? = null, val backupJson: String? = null) : SyncResult()
    data class Error(val message: String) : SyncResult()
}

@Singleton
class CloudflareSyncClient @Inject constructor() {

    suspend fun register(workerUrl: String, email: String, password: String): SyncResult =
        postAuth(workerUrl, "/register", email, password)

    suspend fun login(workerUrl: String, email: String, password: String): SyncResult =
        postAuth(workerUrl, "/login", email, password)

    suspend fun uploadBackup(workerUrl: String, token: String, json: String): SyncResult =
        withContext(Dispatchers.IO) {
            val base = normalizeHttpsUrl(workerUrl) ?: return@withContext SyncResult.Error("URL deve usar https://")
            runCatching {
                val conn = (URL("$base/backup").openConnection() as HttpURLConnection).apply {
                    requestMethod = "PUT"
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    doOutput = true
                }
                conn.outputStream.use { it.write(json.toByteArray()) }
                val code = conn.responseCode
                if (code in 200..299) SyncResult.Success()
                else SyncResult.Error("Erro HTTP $code ao enviar backup")
            }.getOrElse { SyncResult.Error(it.message ?: "Falha de rede") }
        }

    suspend fun downloadBackup(workerUrl: String, token: String): SyncResult =
        withContext(Dispatchers.IO) {
            val base = normalizeHttpsUrl(workerUrl) ?: return@withContext SyncResult.Error("URL deve usar https://")
            runCatching {
                val conn = (URL("$base/backup").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    connectTimeout = 15_000
                    readTimeout = 30_000
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().readText()
                    SyncResult.Success(backupJson = body)
                } else {
                    SyncResult.Error("Erro HTTP $code ao baixar backup")
                }
            }.getOrElse { SyncResult.Error(it.message ?: "Falha de rede") }
        }

    private suspend fun postAuth(
        workerUrl: String,
        path: String,
        email: String,
        password: String,
    ): SyncResult = withContext(Dispatchers.IO) {
        val base = normalizeHttpsUrl(workerUrl) ?: return@withContext SyncResult.Error("URL deve usar https://")
        runCatching {
            val payload = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }.toString()
            val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
            }
            conn.outputStream.use { it.write(payload.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.readText().orEmpty()
            if (code in 200..299) {
                val token = runCatching { JSONObject(body).optString("token").ifBlank { null } }.getOrNull()
                SyncResult.Success(token = token)
            } else {
                SyncResult.Error(body.ifBlank { "Erro HTTP $code" })
            }
        }.getOrElse { SyncResult.Error(it.message ?: "Falha de rede") }
    }

    private fun normalizeHttpsUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("https://")) trimmed else null
    }
}
