package com.iyonzkasir.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class BarcodeProductInfo(
    val barcode: String,
    val name: String,
    val brand: String = "",
    val quantity: String = "",
    val suggestedCategory: String = "Sembako",
    val source: String = ""
)

object BarcodeLookupHelper {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val memoryCache = ConcurrentHashMap<String, BarcodeProductInfo>()

    private val offlineQuickMap = mapOf(
        "8998866200011" to BarcodeProductInfo("8998866200011", "Indomie Goreng 85g", "Indomie", "85g", "Mie & Instan", "Lokal"),
        "8998866200301" to BarcodeProductInfo("8998866200301", "Indomie Soto Mie 70g", "Indomie", "70g", "Mie & Instan", "Lokal"),
        "8998866200318" to BarcodeProductInfo("8998866200318", "Indomie Ayam Bawang 69g", "Indomie", "69g", "Mie & Instan", "Lokal"),
        "8998866200325" to BarcodeProductInfo("8998866200325", "Indomie Kari Ayam 72g", "Indomie", "72g", "Mie & Instan", "Lokal"),
        "8996001600269" to BarcodeProductInfo("8996001600269", "Le Minerale 600ml", "Le Minerale", "600ml", "Minuman & Galon", "Lokal"),
        "8992775001012" to BarcodeProductInfo("8992775001012", "Aqua Botol 600ml", "Aqua", "600ml", "Minuman & Galon", "Lokal"),
        "8992775002019" to BarcodeProductInfo("8992775002019", "Aqua Botol 1500ml", "Aqua", "1500ml", "Minuman & Galon", "Lokal"),
        "8996001301135" to BarcodeProductInfo("8996001301135", "Teh Pucuk Harum 350ml", "Teh Pucuk", "350ml", "Minuman & Galon", "Lokal"),
        "8992761136031" to BarcodeProductInfo("8992761136031", "Kapal Api Special Mix 24g", "Kapal Api", "24g", "Kopi, Teh & Susu", "Lokal"),
        "8991002101135" to BarcodeProductInfo("8991002101135", "Bango Kecap Manis 135ml", "Bango", "135ml", "Bumbu & Kecap", "Lokal"),
        "8999999036676" to BarcodeProductInfo("8999999036676", "Sunlight Jeruk Nipis 210ml", "Sunlight", "210ml", "Gas & Rumah Tangga", "Lokal")
    )

    suspend fun lookup(rawBarcode: String): BarcodeProductInfo? = withContext(Dispatchers.IO) {
        val code = rawBarcode.trim().filter { it.isDigit() }
        if (code.length < 8) return@withContext null

        memoryCache[code]?.let { return@withContext it }
        offlineQuickMap[code]?.let {
            memoryCache[code] = it
            return@withContext it
        }

        val found = queryOpenFacts(
            url = "https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,product_name_id,brands,quantity,categories",
            code = code,
            source = "OpenFoodFacts"
        ) ?: queryOpenFacts(
            url = "https://world.openbeautyfacts.org/api/v2/product/$code.json?fields=product_name,product_name_id,brands,quantity,categories",
            code = code,
            source = "OpenBeautyFacts"
        ) ?: queryUpcItemDb(code)

        if (found != null) {
            memoryCache[code] = found
        }
        found
    }

    private fun queryOpenFacts(url: String, code: String, source: String): BarcodeProductInfo? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "iyonzkasir/2.0 (Android POS)")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val root = JSONObject(body)
            if (root.optInt("status", 0) != 1) return@runCatching null
            val p = root.optJSONObject("product") ?: return@runCatching null

            val rawName = p.optString("product_name_id").ifBlank { p.optString("product_name") }.trim()
            val brand = p.optString("brands").split(",").firstOrNull()?.trim().orEmpty()
            val qty = p.optString("quantity").trim()
            val cats = p.optString("categories")

            if (rawName.isBlank() && brand.isBlank()) return@runCatching null
            val fullName = buildProductName(rawName, brand, qty)
            val suggestedCat = if (source == "OpenBeautyFacts") "Gas & Rumah Tangga" else guessCategory("$fullName $cats")

            BarcodeProductInfo(
                barcode = code,
                name = fullName,
                brand = brand,
                quantity = qty,
                suggestedCategory = suggestedCat,
                source = source
            )
        }
    }.getOrNull()

    private fun queryUpcItemDb(code: String): BarcodeProductInfo? = runCatching {
        val req = Request.Builder()
            .url("https://api.upcitemdb.com/prod/trial/lookup?upc=$code")
            .header("User-Agent", "iyonzkasir/2.0")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val root = JSONObject(body)
            val items = root.optJSONArray("items") ?: return@runCatching null
            if (items.length() == 0) return@runCatching null
            val first = items.getJSONObject(0)
            val title = first.optString("title").trim()
            val brand = first.optString("brand").trim()
            val category = first.optString("category")
            if (title.isBlank()) return@runCatching null

            BarcodeProductInfo(
                barcode = code,
                name = title,
                brand = brand,
                suggestedCategory = guessCategory("$title $category"),
                source = "UPCitemdb"
            )
        }
    }.getOrNull()

    private fun buildProductName(rawName: String, brand: String, qty: String): String {
        val base = when {
            rawName.isBlank() -> brand
            brand.isNotBlank() && !rawName.contains(brand, ignoreCase = true) -> "$brand $rawName"
            else -> rawName
        }
        return if (qty.isNotBlank() && !base.contains(qty, ignoreCase = true)) "$base $qty" else base
    }

    private fun guessCategory(raw: String): String {
        val t = raw.lowercase()
        return when {
            listOf("mie", "noodle", "indomie", "sedaap", "bihun", "bihon", "pop mie").any { it in t } -> "Mie & Instan"
            listOf("beras", "rice", "tepung", "flour", "terigu", "tapioka").any { it in t } -> "Beras & Tepung"
            listOf("minyak", "oil", "gula", "sugar", "telur", "egg", "mentega", "margarin").any { it in t } -> "Minyak, Gula & Telur"
            listOf("kecap", "saus", "saos", "sambal", "garam", "bumbu", "kaldu", "royco", "masako", "santan").any { it in t } -> "Bumbu & Kecap"
            listOf("kopi", "coffee", "teh", "tea", "susu", "milk", "milo", "energen").any { it in t } -> "Kopi, Teh & Susu"
            listOf("air", "water", "aqua", "minerale", "minum", "drink", "jus", "juice", "soda", "pucuk", "floridina").any { it in t } -> "Minuman & Galon"
            listOf("sabun", "soap", "deterjen", "detergent", "sampo", "shampoo", "pasta gigi", "odol", "sunlight", "pepsodent").any { it in t } -> "Gas & Rumah Tangga"
            listOf("biskuit", "snack", "keripik", "wafer", "coklat", "permen", "roti", "rokok").any { it in t } -> "Rokok & Jajanan"
            else -> "Beras & Tepung"
        }
    }
}
