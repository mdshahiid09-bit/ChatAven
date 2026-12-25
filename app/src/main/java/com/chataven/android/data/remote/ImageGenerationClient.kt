package com.chataven.android.data.remote

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.chataven.android.data.local.EncryptedTokenStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageGenerationClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val tokenStore: EncryptedTokenStore
) {
    suspend fun generateImage(prompt: String): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = tokenStore.imageApiKey
                ?: throw IllegalStateException("Add your Gemini/Imagen API key in Settings to generate real images.")
            val body = JSONObject().apply {
                put("instances", org.json.JSONArray().put(JSONObject().put("prompt", prompt)))
                put("parameters", JSONObject().put("sampleCount", 1))
            }
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/imagen-3.0-generate-002:predict?key=$apiKey")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException("Image generation failed (${resp.code}).")
                val preds = JSONObject(raw).optJSONArray("predictions")
                    ?: throw IllegalStateException("No image returned by backend.")
                val b64 = preds.getJSONObject(0).getString("bytesBase64Encoded")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                val cacheDir = File(context.cacheDir, "generated_images").apply { mkdirs() }
                val outFile = File(cacheDir, "chataven_${System.currentTimeMillis()}.png")
                outFile.writeBytes(bytes)
                Uri.fromFile(outFile)
            }
        }
    }

    suspend fun saveToGallery(sourceUri: Uri): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "ChatAven_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ChatAven")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val destUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore entry.")
            resolver.openInputStream(sourceUri)?.use { input ->
                resolver.openOutputStream(destUri)?.use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not read generated image.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(destUri, values, null, null)
            }
            destUri
        }
    }
}
