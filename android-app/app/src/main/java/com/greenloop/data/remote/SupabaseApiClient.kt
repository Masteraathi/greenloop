package com.greenloop.data.remote

import com.greenloop.BuildConfig
import com.greenloop.security.SecurityGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class AuthSessionBundle(
    val accessToken: String,
    val refreshToken: String,
    val userId: String
)

@Singleton
class SupabaseApiClient @Inject constructor(
    private val http: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            !BuildConfig.SUPABASE_URL.contains("your-project-ref") &&
            BuildConfig.SUPABASE_ANON_KEY.isNotBlank() &&
            !BuildConfig.SUPABASE_ANON_KEY.contains("your-supabase-anon-key")

    private fun extractError(body: String, code: Int): String {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["msg"]?.jsonPrimitive?.content
                ?: obj["error_description"]?.jsonPrimitive?.content
                ?: obj["error"]?.jsonPrimitive?.content
                ?: obj["message"]?.jsonPrimitive?.content
                ?: "Request failed ($code)"
        }.getOrElse { "Request failed ($code)" }
    }

    suspend fun signInWithPassword(email: String, password: String): Result<AuthSessionBundle> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }.toString()
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=password")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractError(body, resp.code))
                    val obj = json.parseToJsonElement(body).jsonObject
                    val token = obj["access_token"]?.jsonPrimitive?.content ?: error("Missing token")
                    val refresh = obj["refresh_token"]?.jsonPrimitive?.content.orEmpty()
                    val userId = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.content ?: ""
                    AuthSessionBundle(token, refresh, userId)
                }
            }
        }

    suspend fun refreshSession(refreshToken: String): Result<AuthSessionBundle> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (refreshToken.isBlank()) error("Missing refresh token")
                val payload = buildJsonObject {
                    put("refresh_token", refreshToken)
                }.toString()
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("AUTH_${resp.code}: ${extractError(body, resp.code)}")
                    val obj = json.parseToJsonElement(body).jsonObject
                    val token = obj["access_token"]?.jsonPrimitive?.content ?: error("Missing token")
                    val nextRefresh = obj["refresh_token"]?.jsonPrimitive?.content ?: refreshToken
                    val userId = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.content ?: ""
                    AuthSessionBundle(token, nextRefresh, userId)
                }
            }
        }

    suspend fun signUpInstant(email: String, password: String): Result<AuthSessionBundle> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    put("email", email)
                    put("password", password)
                }.toString()
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/functions/v1/signup")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractError(body, resp.code))
                }
                signInWithPassword(email, password).getOrThrow()
            }
        }

    suspend fun callRpc(functionName: String, token: String, params: JsonObject): Result<JsonElement> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeFn = SecurityGuard.requireSafeRpc(functionName)
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/rest/v1/rpc/$safeFn")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .post(params.toString().toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractError(body, resp.code))
                    json.parseToJsonElement(if (body.isBlank()) "{}" else body)
                }
            }
        }

    suspend fun getTable(table: String, query: String, token: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTable = SecurityGuard.requireSafeTable(table)
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/rest/v1/$safeTable?$query")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Query $table failed (${resp.code}): $body")
                    body
                }
            }
        }

    suspend fun postTable(
        table: String,
        token: String,
        bodyJson: String,
        prefer: String = "return=representation"
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTable = SecurityGuard.requireSafeTable(table)
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/rest/v1/$safeTable")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("Prefer", prefer)
                    .post(bodyJson.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractError(body, resp.code))
                    body
                }
            }
        }

    suspend fun upsertTable(table: String, onConflict: String, token: String, bodyJson: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTable = SecurityGuard.requireSafeTable(table)
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/rest/v1/$safeTable?on_conflict=$onConflict")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("Prefer", "resolution=merge-duplicates,return=representation")
                    .post(bodyJson.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractError(body, resp.code))
                    body
                }
            }
        }

    suspend fun deleteTable(table: String, query: String, token: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTable = SecurityGuard.requireSafeTable(table)
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/rest/v1/$safeTable?$query")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .delete()
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractError(body, resp.code))
                    Unit
                }
            }
        }

    suspend fun patchTable(table: String, query: String, token: String, bodyJson: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTable = SecurityGuard.requireSafeTable(table)
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/rest/v1/$safeTable?$query")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("Prefer", "return=representation")
                    .patch(bodyJson.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractError(body, resp.code))
                    body
                }
            }
        }

    suspend fun invokeEdgeFunction(functionName: String, token: String, bodyJson: String = "{}"): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/functions/v1/$functionName")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .post(bodyJson.toRequestBody(jsonMedia))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Edge Function $functionName failed (${resp.code}): $body")
                    body
                }
            }
        }

    suspend fun uploadProofFile(bucket: String, objectPath: String, file: File, token: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/storage/v1/object/$bucket/$objectPath")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("x-upsert", "true")
                    .post(file.asRequestBody("image/jpeg".toMediaType()))
                    .build()
                http.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Storage upload failed (${resp.code}): $body")
                    objectPath
                }
            }
        }
}
