package com.truetank.app.data.remote

import com.google.gson.Gson
import com.truetank.app.data.remote.dto.MaintenanceRemoteDto
import com.truetank.app.data.remote.dto.RefuelLogRemoteDto
import com.truetank.app.data.remote.dto.StationPriceRemoteDto
import com.truetank.app.data.remote.dto.SubmitVerificationRpcDto
import com.truetank.app.data.remote.dto.UserRemoteDto
import com.truetank.app.data.remote.dto.VehicleRemoteDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SupabaseRestClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val gson: Gson
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun upsertUser(dto: UserRemoteDto, bearer: String? = null): Result<Unit> =
        postUpsert("users", listOf(dto), bearer)

    suspend fun upsertVehicles(dtos: List<VehicleRemoteDto>, bearer: String? = null): Result<Unit> =
        postUpsert("vehicles", dtos, bearer)

    suspend fun upsertRefuelLogs(dtos: List<RefuelLogRemoteDto>, bearer: String? = null): Result<Unit> =
        postUpsert("refuel_logs", dtos, bearer)

    suspend fun upsertStationPrices(dtos: List<StationPriceRemoteDto>, bearer: String? = null): Result<Unit> =
        postUpsert("station_prices", dtos, bearer)

    suspend fun upsertMaintenance(dtos: List<MaintenanceRemoteDto>, bearer: String? = null): Result<Unit> =
        postUpsert("maintenance_expenses", dtos, bearer)

    suspend fun submitCocoVerificationRpc(
        rpcPayload: SubmitVerificationRpcDto,
        bearer: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase not configured"))
        }
        runCatching {
            val url = "${SupabaseConfig.url}/rest/v1/rpc/submit_coco_verification"
            val body = gson.toJson(rpcPayload).toRequestBody(jsonMediaType)
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${bearer ?: SupabaseConfig.anonKey}")
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build()
            okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("RPC submit_coco_verification failed (${resp.code}): ${resp.body?.string()}")
                }
            }
        }
    }

    private suspend fun <T> postUpsert(
        table: String,
        items: List<T>,
        bearer: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext Result.success(Unit)
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase not configured"))
        }
        runCatching {
            val url = "${SupabaseConfig.url}/rest/v1/$table"
            val body = gson.toJson(items).toRequestBody(jsonMediaType)
            val request = Request.Builder()
                .url(url)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer ${bearer ?: SupabaseConfig.anonKey}")
                .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build()
            okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Supabase upsert $table failed (${resp.code}): ${resp.body?.string()}")
                }
            }
        }
    }
}

