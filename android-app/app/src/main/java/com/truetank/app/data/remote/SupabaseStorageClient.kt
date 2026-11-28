package com.truetank.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Uploads compressed physical COCO signboard photos ONLY to Supabase Storage `coco-signboards`.
 * Strictly never uploads payment screenshots or local refuel receipt images.
 */
@Singleton
class SupabaseStorageClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    suspend fun uploadSignboardPhoto(
        stationId: String,
        verificationId: String,
        localUriString: String,
        authBearerToken: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("Supabase not configured"))
        }

        runCatching {
            val bytes = compressSignboardJpeg(localUriString)
            val objectPath = "$stationId/$verificationId.jpg"
            val endpoint = "${SupabaseConfig.url}/storage/v1/object/coco-signboards/$objectPath"
            val token = authBearerToken ?: SupabaseConfig.anonKey

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("apikey", SupabaseConfig.anonKey)
                .addHeader("Authorization", "Bearer $token")
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody("image/jpeg".toMediaType()))
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Storage upload failed (${response.code}): ${response.body?.string()}")
                }
            }
            "${SupabaseConfig.url}/storage/v1/object/public/coco-signboards/$objectPath"
        }
    }

    private fun compressSignboardJpeg(uriString: String): ByteArray {
        val uri = Uri.parse(uriString)
        val inputStream = if (uri.scheme == "file" || uri.scheme == null) {
            java.io.File(uri.path ?: uriString).inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
                ?: error("Unable to open signboard image: $uriString")
        }

        val original = inputStream.use { BitmapFactory.decodeStream(it) }
            ?: error("Unable to decode signboard image")

        val maxDim = 1024f
        val scale = minOf(1f, maxDim / maxOf(original.width, original.height))
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                original,
                (original.width * scale).toInt(),
                (original.height * scale).toInt(),
                true
            )
        } else {
            original
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        if (scaled != original) scaled.recycle()
        original.recycle()
        return out.toByteArray()
    }
}

