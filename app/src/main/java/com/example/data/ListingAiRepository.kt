package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.model.ListingResult
import com.example.model.ProductCondition
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "ListingAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION_PX = 1280

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

interface ListingAiRepository {
    suspend fun analyzeProductImage(context: Context, imageUri: Uri): ListingResult
}

class FirebaseListingAiRepository : ListingAiRepository {

    private val listingSchema = Schema.obj(
        properties = mapOf(
            "detectedProduct" to Schema.string(
                description = "Fotoğrafta görülen ürünün kısa ve net adı (örn. Sony WH-1000XM5 Kulaklık)."
            ),
            "title" to Schema.string(
                description = "Sahibinden veya Dolap için dikkat çekici, temiz, marka ve özellik vurgulu Türkçe ilan başlığı (en fazla 68 karakter, tamamen büyük harf spamı yok)."
            ),
            "description" to Schema.string(
                description = "Sahibinden tarzı samimi, güven veren, doğal Türkçe ilan açıklaması. Paragraflar halinde yaz; ürünün fotoğrafta görülen temizliği/durumu hakkında dürüst bilgi ver ve samimi bir kapanış cümlesi ekle."
            ),
            "condition" to Schema.enumeration(
                values = listOf("Sıfır Gibi", "Az Kullanılmış", "Yıpranmış"),
                description = "Fotoğraftaki görsel kondisyona göre ürün durumu."
            ),
            "conditionReason" to Schema.string(
                description = "Bu durum tahmininin fotoğrafa dayalı kısa ve net gerekçesi (1-2 cümle)."
            ),
            "priceMinTl" to Schema.integer(
                description = "Türkiye ikinci el piyasasına göre gerçekçi alt fiyat tahmini (sadece tam sayı TL)."
            ),
            "priceMaxTl" to Schema.integer(
                description = "Türkiye ikinci el piyasasına göre gerçekçi üst fiyat tahmini (sadece tam sayı TL)."
            ),
            "priceNote" to Schema.string(
                description = "Türkiye ikinci el piyasası için 1 cümlelik fiyatlandırma veya satış ipucu."
            ),
        )
    )

    private val listingSystemInstruction = content {
        text(
            "Sen Türkiye'nin en deneyimli ikinci el ilan danışmanısın (Sahibinden, Dolap, Letgo uzmanı). " +
                "Kullanıcının gönderdiği ürün fotoğrafını dikkatlice incele ve tamamen doğal, samimi, güven veren Türkçe ile satışa hazır ilan çıkar. " +
                "Fiyat tahminlerini Türkiye'deki güncel ikinci el piyasa koşullarına göre gerçekçi TL aralığı olarak ver. " +
                "Asla uydurma teknik kusur ekleme ama fotoğrafta belirgin çizik, eskime veya sıfır ayarında temizlik varsa bunu dürüstçe yansıt."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = listingSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = listingSystemInstruction,
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = listingSystemInstruction,
        )
    }

    override suspend fun analyzeProductImage(context: Context, imageUri: Uri): ListingResult {
        val bitmap = decodeScaledBitmap(context, imageUri)
            ?: throw IllegalStateException("Fotoğraf okunamadı.")

        val prompt = content {
            image(bitmap)
            text(
                "Bu ürün fotoğrafını analiz et. Dikkat çekici ilan başlığı, Sahibinden tarzı samimi ilan açıklaması, " +
                    "ürünün durumu (Sıfır Gibi / Az Kullanılmış / Yıpranmış) ve Türkiye ikinci el piyasasına göre TL fiyat aralığı üret."
            )
        }

        val jsonString = runWithAppCheckRefresh {
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Yapay zeka boş yanıt döndürdü.")
        }

        return parseListingJson(jsonString)
    }

    private fun parseListingJson(jsonString: String): ListingResult {
        val json = JSONObject(jsonString)
        val detectedProduct = json.optString("detectedProduct").ifBlank { "İkinci El Ürün" }
        val title = json.getString("title").trim()
        val description = json.getString("description").trim()
        val conditionRaw = json.getString("condition")
        val conditionReason = json.optString("conditionReason").trim()
        val priceMin = json.optInt("priceMinTl", 500).coerceAtLeast(1)
        val priceMax = json.optInt("priceMaxTl", priceMin + 250).coerceAtLeast(priceMin)
        val priceNote = json.optString("priceNote").trim()

        return ListingResult(
            detectedProduct = detectedProduct,
            title = title,
            description = description,
            condition = ProductCondition.fromRaw(conditionRaw),
            conditionReason = conditionReason,
            priceMinTl = priceMin,
            priceMaxTl = priceMax,
            priceNote = priceNote,
        )
    }

    private fun isAppCheckFailure(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        return "app check" in message || "appcheck" in message
    }

    private suspend fun forceRefreshAppCheckToken(): Boolean =
        suspendCancellableCoroutine { continuation ->
            try {
                FirebaseAppCheck.getInstance()
                    .getAppCheckToken(true)
                    .addOnSuccessListener { token ->
                        if (continuation.isActive) {
                            continuation.resume(token.token.isNotBlank())
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Failed to force-refresh App Check token", e)
                        if (continuation.isActive) {
                            continuation.resume(false)
                        }
                    }
            } catch (e: Exception) {
                Log.w(TAG, "Error requesting App Check token refresh", e)
                if (continuation.isActive) {
                    continuation.resume(false)
                }
            }
        }

    private suspend fun <T> runWithAppCheckRefresh(
        block: suspend () -> T
    ): T {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAppCheckFailure(e)) {
                throw e
            }
            Log.w(TAG, "App Check failure encountered; force-refreshing token and retrying once", e)
            val refreshed = forceRefreshAppCheckToken()
            if (!refreshed) {
                throw e
            }
            block()
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private suspend fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val width = info.size.width
                        val height = info.size.height
                        val longest = max(width, height)
                        if (longest > MAX_IMAGE_DIMENSION_PX) {
                            val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / longest.toFloat()
                            decoder.setTargetSize(
                                (width * scale).roundToInt().coerceAtLeast(1),
                                (height * scale).roundToInt().coerceAtLeast(1)
                            )
                        }
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, boundsOptions)
                    }
                    val maxDim = max(boundsOptions.outWidth, boundsOptions.outHeight)
                    var sampleSize = 1
                    while (maxDim / sampleSize > MAX_IMAGE_DIMENSION_PX * 2) {
                        sampleSize *= 2
                    }
                    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOptions)
                    } ?: return@withContext null

                    val longest = max(decoded.width, decoded.height)
                    if (longest > MAX_IMAGE_DIMENSION_PX) {
                        val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / longest.toFloat()
                        val scaled = Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * scale).roundToInt().coerceAtLeast(1),
                            (decoded.height * scale).roundToInt().coerceAtLeast(1),
                            true
                        )
                        if (scaled !== decoded) decoded.recycle()
                        scaled
                    } else {
                        decoded
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode bitmap from URI: $uri", e)
                null
            }
        }
}
