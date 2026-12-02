package com.iyonzkasir.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.iyonzkasir.core.newUuid
import com.iyonzkasir.data.local.SembakoPresetData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

data class DraftImportedItem(
    val id: String = newUuid(),
    val selected: Boolean = true,
    val name: String = "",
    val categoryName: String = "Umum",
    val costPrice: Long = 0L,
    val sellPrice: Long = 0L,
    val qty: Int = 1,
    val trackStock: Boolean = true,
    val sellPriceFromSource: Boolean = false
)

object NoteImportHelper {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private val modelOrder = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-2.5-flash-lite"
    )

    fun roundUp500(price: Long): Long {
        if (price <= 0L) return 0L
        return ((price + 499L) / 500L) * 500L
    }

    fun calcSellFromMargin(cost: Long, marginPercent: Int, round500: Boolean): Long {
        if (cost <= 0L) return 0L
        val raw = cost + (cost * marginPercent.coerceAtLeast(0)) / 100L
        return if (round500) roundUp500(raw) else raw
    }

    suspend fun parseFromImageUri(
        context: Context,
        apiKey: String,
        uri: Uri,
        marginPercent: Int,
        round500: Boolean
    ): Result<List<DraftImportedItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val key = apiKey.trim()
            if (key.isBlank()) error("Isi Gemini API Key dulu di Kelola > Tema & Backup")
            val b64 = encodeUriToJpegBase64(context, uri) ?: error("Gagal membaca foto nota")
            callGeminiAndParse(key, promptText(null), b64, marginPercent, round500)
        }
    }

    suspend fun parseFromFile(
        apiKey: String,
        file: File,
        marginPercent: Int,
        round500: Boolean
    ): Result<List<DraftImportedItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val key = apiKey.trim()
            if (key.isBlank()) error("Isi Gemini API Key dulu di Kelola > Tema & Backup")
            val b64 = encodeFileToJpegBase64(file) ?: error("Gagal membaca hasil foto kamera")
            callGeminiAndParse(key, promptText(null), b64, marginPercent, round500)
        }
    }

    suspend fun parseFromText(
        apiKey: String,
        rawText: String,
        marginPercent: Int,
        round500: Boolean
    ): Result<List<DraftImportedItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val text = rawText.trim()
            if (text.isBlank()) error("Teks daftar barang masih kosong")
            val key = apiKey.trim()
            if (key.isBlank()) {
                val offline = parseOfflineSimpleLines(text, marginPercent, round500)
                if (offline.isNotEmpty()) return@runCatching offline
                error("Format teks kompleks butuh Gemini API Key (isi di Kelola > Tema & Backup), atau tulis per baris: 'Indomie Goreng 3500'")
            }
            callGeminiAndParse(key, promptText(text), null, marginPercent, round500)
        }
    }

    private fun promptText(userText: String?): String {
        val cats = SembakoPresetData.categories.joinToString(", ") { it.name }
        return buildString {
            appendLine("Kamu asisten input barang untuk aplikasi kasir warung sembako Indonesia.")
            appendLine("Ekstrak daftar barang dari ${if (userText == null) "foto nota belanja supplier atau daftar harga tulisan tangan" else "teks/dikte suara berikut"}.")
            appendLine("Kembalikan HANYA JSON array berisi objek dengan key:")
            appendLine("- name (string, nama produk jelas dalam Bahasa Indonesia)")
            appendLine("- category (string, pilih paling cocok dari: $cats, atau 'Umum')")
            appendLine("- qty (integer jumlah unit/pcs yang dibeli, default 1)")
            appendLine("- cost_price (integer harga beli/modal SATUAN dalam Rupiah tanpa titik/koma; jika di nota hanya tertulis harga total baris, bagi dengan qty; isi 0 jika bukan nota belanja/tidak disebut)")
            appendLine("- sell_price (integer harga jual SATUAN dalam Rupiah jika secara eksplisit disebut harga jualnya; isi 0 jika yang ada hanya harga beli/modal supplier)")
            appendLine("Abaikan subtotal, pajak, diskon total, ongkir, nama toko supplier, atau kembalian.")
            if (userText != null) {
                appendLine("\nTeks/Dikte:\n$userText")
            }
        }
    }

    private fun callGeminiAndParse(
        apiKey: String,
        prompt: String,
        imageBase64: String?,
        marginPercent: Int,
        round500: Boolean
    ): List<DraftImportedItem> {
        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
            if (!imageBase64.isNullOrBlank()) {
                put(JSONObject().put("inline_data", JSONObject().apply {
                    put("mime_type", "image/jpeg")
                    put("data", imageBase64)
                }))
            }
        }
        val bodyObj = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.1)
                put("responseMimeType", "application/json")
            })
        }
        val mediaType = "application/json; charset=utf-8".toMediaType()
        var lastErr = "Gagal menghubungi Gemini AI"

        for (model in modelOrder) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            val req = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .post(bodyObj.toString().toRequestBody(mediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val respStr = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val root = JSONObject(respStr)
                    val textOut = root.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        .orEmpty()
                    val parsed = parseAiJson(textOut, marginPercent, round500)
                    if (parsed.isEmpty()) error("Tidak ada item barang yang terbaca. Coba foto/teks lebih jelas.")
                    return parsed
                } else {
                    val errMsg = runCatching { JSONObject(respStr).optJSONObject("error")?.optString("message") }.getOrNull()
                    if (resp.code in listOf(400, 401, 403)) {
                        error("API Key Gemini bermasalah (${resp.code}): ${errMsg ?: "Periksa API Key Anda"}")
                    }
                    lastErr = "HTTP ${resp.code}: ${errMsg ?: resp.message}"
                }
            }
        }
        error(lastErr)
    }

    private fun parseAiJson(raw: String, marginPercent: Int, round500: Boolean): List<DraftImportedItem> {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val arr = when {
            cleaned.startsWith("[") -> JSONArray(cleaned)
            cleaned.startsWith("{") -> {
                val obj = JSONObject(cleaned)
                obj.optJSONArray("items") ?: obj.optJSONArray("products") ?: JSONArray()
            }
            else -> {
                val start = cleaned.indexOf('[')
                val end = cleaned.lastIndexOf(']')
                if (start in 0 until end) JSONArray(cleaned.substring(start, end + 1)) else JSONArray()
            }
        }

        val list = mutableListOf<DraftImportedItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isBlank()) continue
            val cat = o.optString("category", "Umum").trim().ifBlank { "Umum" }
            val qty = o.optInt("qty", 1).coerceAtLeast(1)
            val cost = o.optLong("cost_price", 0L).coerceAtLeast(0L)
            val explicitSell = o.optLong("sell_price", 0L).coerceAtLeast(0L)
            val sell = if (explicitSell > 0L) {
                if (round500) roundUp500(explicitSell) else explicitSell
            } else {
                calcSellFromMargin(cost, marginPercent, round500)
            }
            list += DraftImportedItem(
                name = name,
                categoryName = cat,
                costPrice = cost,
                sellPrice = sell,
                qty = qty,
                sellPriceFromSource = explicitSell > 0L
            )
        }
        return list
    }

    private fun parseOfflineSimpleLines(raw: String, marginPercent: Int, round500: Boolean): List<DraftImportedItem> {
        val lines = raw.split('\n', ',', ';').map { it.trim() }.filter { it.isNotBlank() }
        val result = mutableListOf<DraftImportedItem>()
        val numRegex = Regex("""\b(\d{3,8})\b""")
        val qtyRegex = Regex("""^(\d{1,3})\s*[xX×]\s*""")

        for (line in lines) {
            var work = line
            var qty = 1
            qtyRegex.find(work)?.let { m ->
                qty = m.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
                work = work.removeRange(m.range).trim()
            }
            val nums = numRegex.findAll(work.replace(".", "")).mapNotNull { it.groupValues[1].toLongOrNull() }.toList()
            if (nums.isEmpty()) continue
            val cleanName = numRegex.replace(work.replace(".", ""), "").replace(Regex("""\s+"""), " ").trim(' ', '-', ':')
            if (cleanName.isBlank()) continue

            val (cost, sell, explicitSell) = if (nums.size >= 2) {
                Triple(nums[0], if (round500) roundUp500(nums[1]) else nums[1], true)
            } else {
                val single = nums[0]
                if (work.contains("modal", ignoreCase = true) || work.contains("beli", ignoreCase = true)) {
                    Triple(single, calcSellFromMargin(single, marginPercent, round500), false)
                } else {
                    Triple(0L, if (round500) roundUp500(single) else single, true)
                }
            }
            result += DraftImportedItem(
                name = cleanName,
                categoryName = "Umum",
                costPrice = cost,
                sellPrice = sell,
                qty = qty,
                sellPriceFromSource = explicitSell
            )
        }
        return result
    }

    private fun encodeUriToJpegBase64(context: Context, uri: Uri): String? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / sample > 1280 || opts.outHeight / sample > 1280) sample *= 2
        opts.inSampleSize = sample
        opts.inJustDecodeBounds = false
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        return bitmapToBase64(bmp)
    }

    private fun encodeFileToJpegBase64(file: File): String? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        var sample = 1
        while (opts.outWidth / sample > 1280 || opts.outHeight / sample > 1280) sample *= 2
        opts.inSampleSize = sample
        opts.inJustDecodeBounds = false
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        return bitmapToBase64(bmp)
    }

    private fun bitmapToBase64(bmp: Bitmap): String {
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        bmp.recycle()
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }
}
