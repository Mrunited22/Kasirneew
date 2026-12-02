package com.iyonzkasir.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class BusinessMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val emoji: String
) {
    CULINARY_RESTO(
        id = "culinary_resto",
        label = "Kuliner — Resto / Kafe",
        shortLabel = "Resto / Kafe",
        subtitle = "Meja, Open Bill, Dapur, Tipe Order",
        emoji = "🍽️"
    ),
    CULINARY_CART(
        id = "culinary_cart",
        label = "Kuliner — Gerobakan / Stand",
        shortLabel = "Gerobakan",
        subtitle = "Take-away cepat, Nomor antrian, Tanpa meja",
        emoji = "🛒"
    ),
    GROCERY(
        id = "grocery",
        label = "Warung Sembako & Kelontong",
        shortLabel = "Sembako",
        subtitle = "Scan barcode, List cepat, Stok, Grosir & Kasbon",
        emoji = "🏪"
    ),
    RETAIL(
        id = "retail",
        label = "Toko Retail / Baju / Bangunan",
        shortLabel = "Toko Retail",
        subtitle = "Stok, Satuan, Harga grosir, Diskon & Member",
        emoji = "👕"
    ),
    SERVICE(
        id = "service",
        label = "Jasa / Laundry / Servis",
        shortLabel = "Jasa / Laundry",
        subtitle = "Board status proses, Qty desimal, Bayar nanti",
        emoji = "🧺"
    ),
    CUSTOM(
        id = "custom",
        label = "Atur Sendiri (Custom)",
        shortLabel = "Custom",
        subtitle = "Bebas pilih fitur sesuai kebutuhan usaha",
        emoji = "⚙️"
    );

    val isCulinary: Boolean
        get() = this == CULINARY_RESTO || this == CULINARY_CART

    companion object {
        fun fromId(id: String): BusinessMode =
            entries.firstOrNull { it.id == id } ?: CULINARY_RESTO
    }
}

enum class ProcessBoardLabel(
    val id: String,
    val tabLabel: String,
    val waitingLabel: String,
    val progressLabel: String,
    val readyLabel: String,
    val servedLabel: String,
    val actionStart: String,
    val actionReady: String,
    val actionDone: String
) {
    KITCHEN(
        id = "KITCHEN",
        tabLabel = "Dapur",
        waitingLabel = "Baru Masuk",
        progressLabel = "Dimasak",
        readyLabel = "Siap Antar",
        servedLabel = "Selesai",
        actionStart = "Mulai Masak",
        actionReady = "Tandai Siap",
        actionDone = "Selesai Diantar"
    ),
    LAUNDRY(
        id = "LAUNDRY",
        tabLabel = "Proses Cucian",
        waitingLabel = "Masuk",
        progressLabel = "Dicuci / Setrika",
        readyLabel = "Siap Diambil",
        servedLabel = "Diambil",
        actionStart = "Mulai Proses",
        actionReady = "Siap Diambil",
        actionDone = "Sudah Diambil"
    ),
    SERVICE(
        id = "SERVICE",
        tabLabel = "Proses Kerja",
        waitingLabel = "Antri",
        progressLabel = "Dikerjakan",
        readyLabel = "Selesai Cek",
        servedLabel = "Diserahkan",
        actionStart = "Mulai Kerjakan",
        actionReady = "Tandai Selesai",
        actionDone = "Sudah Diambil"
    );

    companion object {
        fun fromId(id: String): ProcessBoardLabel =
            entries.firstOrNull { it.id == id } ?: KITCHEN
    }
}

enum class PosViewStyle(val id: String, val label: String) {
    GRID("GRID", "Grid Foto"),
    LIST("LIST", "List Padat"),
    TABLE("TABLE", "Daftar Meja");

    companion object {
        fun fromId(id: String): PosViewStyle =
            entries.firstOrNull { it.id == id } ?: GRID
    }
}

enum class HomeQuickAction(val id: String, val label: String) {
    TABLES("tables", "Meja"),
    PROCESS("process", "Dapur / Proses"),
    EXPENSE("expense", "Belanja"),
    WEB_QR("web_qr", "Web QR"),
    KASBON("kasbon", "Kasbon"),
    STOCK("stock", "Stok"),
    SHIFT("shift", "Shift"),
    NOTE_AI("note_ai", "Nota AI"),
    SCAN("scan", "Scan"),
    REPORT("report", "Laporan");

    companion object {
        fun fromId(id: String): HomeQuickAction? = entries.firstOrNull { it.id == id }
    }
}

data class BusinessConfig(
    val mode: String = BusinessMode.CULINARY_RESTO.id,
    val setupCompleted: Boolean = true,

    // Operasional
    val enableProcessBoard: Boolean = true,
    val processLabelMode: String = ProcessBoardLabel.KITCHEN.id,
    val enableTables: Boolean = true,
    val enableOrderTypes: Boolean = true,
    val enableOpenBill: Boolean = true,
    val enableQueueNumber: Boolean = false,
    val enableKitchenTicket: Boolean = false,
    val enableShift: Boolean = true,

    // Kasir, Produk & Harga
    val defaultPosView: String = PosViewStyle.GRID.id,
    val enableBarcodePos: Boolean = true,
    val enableBundles: Boolean = true,
    val enableUnits: Boolean = false,
    val enableDecimalQty: Boolean = false,
    val enableWholesalePrice: Boolean = false,
    val enableCustomAmount: Boolean = false,
    val enableTax: Boolean = true,
    val enableDiscountVoucher: Boolean = true,
    val enableMembersPoints: Boolean = true,
    val enableKasbon: Boolean = true,
    val enableAiImport: Boolean = true,

    // Custom Beranda
    val showHomeOmzet: Boolean = true,
    val showHomeOpsStatus: Boolean = true,
    val showHomeTopItems: Boolean = true,
    val showHomeLowStock: Boolean = false,
    val showHomeKasbonAlert: Boolean = false,
    val showHomeBranchPerf: Boolean = true,
    val homeQuickActions: List<String> = listOf("tables", "process", "expense", "web_qr"),

    val updatedAt: Long = 0L
) {
    fun modeEnum(): BusinessMode = BusinessMode.fromId(mode)
    fun processLabels(): ProcessBoardLabel = ProcessBoardLabel.fromId(processLabelMode)
    fun posViewEnum(): PosViewStyle = PosViewStyle.fromId(defaultPosView)

    fun isAccessRelevant(access: AppAccess): Boolean = when (access) {
        AppAccess.KITCHEN -> enableProcessBoard
        AppAccess.KASBON -> enableMembersPoints || enableKasbon
        AppAccess.SHIFT -> enableShift
        AppAccess.GIVE_DISCOUNT -> enableDiscountVoucher
        else -> true
    }

    fun toJsonString(): String = JSONObject().apply {
        put("mode", mode)
        put("setupCompleted", setupCompleted)
        put("enableProcessBoard", enableProcessBoard)
        put("processLabelMode", processLabelMode)
        put("enableTables", enableTables)
        put("enableOrderTypes", enableOrderTypes)
        put("enableOpenBill", enableOpenBill)
        put("enableQueueNumber", enableQueueNumber)
        put("enableKitchenTicket", enableKitchenTicket)
        put("enableShift", enableShift)
        put("defaultPosView", defaultPosView)
        put("enableBarcodePos", enableBarcodePos)
        put("enableBundles", enableBundles)
        put("enableUnits", enableUnits)
        put("enableDecimalQty", enableDecimalQty)
        put("enableWholesalePrice", enableWholesalePrice)
        put("enableCustomAmount", enableCustomAmount)
        put("enableTax", enableTax)
        put("enableDiscountVoucher", enableDiscountVoucher)
        put("enableMembersPoints", enableMembersPoints)
        put("enableKasbon", enableKasbon)
        put("enableAiImport", enableAiImport)
        put("showHomeOmzet", showHomeOmzet)
        put("showHomeOpsStatus", showHomeOpsStatus)
        put("showHomeTopItems", showHomeTopItems)
        put("showHomeLowStock", showHomeLowStock)
        put("showHomeKasbonAlert", showHomeKasbonAlert)
        put("showHomeBranchPerf", showHomeBranchPerf)
        put("homeQuickActions", JSONArray(homeQuickActions))
        put("updatedAt", updatedAt)
    }.toString()

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "mode" to mode,
        "setupCompleted" to setupCompleted,
        "enableProcessBoard" to enableProcessBoard,
        "processLabelMode" to processLabelMode,
        "enableTables" to enableTables,
        "enableOrderTypes" to enableOrderTypes,
        "enableOpenBill" to enableOpenBill,
        "enableQueueNumber" to enableQueueNumber,
        "enableKitchenTicket" to enableKitchenTicket,
        "enableShift" to enableShift,
        "defaultPosView" to defaultPosView,
        "enableBarcodePos" to enableBarcodePos,
        "enableBundles" to enableBundles,
        "enableUnits" to enableUnits,
        "enableDecimalQty" to enableDecimalQty,
        "enableWholesalePrice" to enableWholesalePrice,
        "enableCustomAmount" to enableCustomAmount,
        "enableTax" to enableTax,
        "enableDiscountVoucher" to enableDiscountVoucher,
        "enableMembersPoints" to enableMembersPoints,
        "enableKasbon" to enableKasbon,
        "enableAiImport" to enableAiImport,
        "showHomeOmzet" to showHomeOmzet,
        "showHomeOpsStatus" to showHomeOpsStatus,
        "showHomeTopItems" to showHomeTopItems,
        "showHomeLowStock" to showHomeLowStock,
        "showHomeKasbonAlert" to showHomeKasbonAlert,
        "showHomeBranchPerf" to showHomeBranchPerf,
        "homeQuickActions" to homeQuickActions,
        "updatedAt" to updatedAt
    )

    companion object {
        fun fromJsonString(raw: String): BusinessConfig {
            if (raw.isBlank()) return BusinessConfig()
            return runCatching {
                val o = JSONObject(raw)
                val qaArr = o.optJSONArray("homeQuickActions")
                val qa = if (qaArr != null) {
                    (0 until qaArr.length()).mapNotNull { i -> qaArr.optString(i).takeIf { it.isNotBlank() } }
                } else {
                    listOf("tables", "process", "expense", "web_qr")
                }
                BusinessConfig(
                    mode = o.optString("mode", BusinessMode.CULINARY_RESTO.id),
                    setupCompleted = o.optBoolean("setupCompleted", true),
                    enableProcessBoard = o.optBoolean("enableProcessBoard", true),
                    processLabelMode = o.optString("processLabelMode", ProcessBoardLabel.KITCHEN.id),
                    enableTables = o.optBoolean("enableTables", true),
                    enableOrderTypes = o.optBoolean("enableOrderTypes", true),
                    enableOpenBill = o.optBoolean("enableOpenBill", true),
                    enableQueueNumber = o.optBoolean("enableQueueNumber", false),
                    enableKitchenTicket = o.optBoolean("enableKitchenTicket", false),
                    enableShift = o.optBoolean("enableShift", true),
                    defaultPosView = o.optString("defaultPosView", PosViewStyle.GRID.id),
                    enableBarcodePos = o.optBoolean("enableBarcodePos", true),
                    enableBundles = o.optBoolean("enableBundles", true),
                    enableUnits = o.optBoolean("enableUnits", false),
                    enableDecimalQty = o.optBoolean("enableDecimalQty", false),
                    enableWholesalePrice = o.optBoolean("enableWholesalePrice", false),
                    enableCustomAmount = o.optBoolean("enableCustomAmount", false),
                    enableTax = o.optBoolean("enableTax", true),
                    enableDiscountVoucher = o.optBoolean("enableDiscountVoucher", true),
                    enableMembersPoints = o.optBoolean("enableMembersPoints", true),
                    enableKasbon = o.optBoolean("enableKasbon", true),
                    enableAiImport = o.optBoolean("enableAiImport", true),
                    showHomeOmzet = o.optBoolean("showHomeOmzet", true),
                    showHomeOpsStatus = o.optBoolean("showHomeOpsStatus", true),
                    showHomeTopItems = o.optBoolean("showHomeTopItems", true),
                    showHomeLowStock = o.optBoolean("showHomeLowStock", false),
                    showHomeKasbonAlert = o.optBoolean("showHomeKasbonAlert", false),
                    showHomeBranchPerf = o.optBoolean("showHomeBranchPerf", true),
                    homeQuickActions = qa,
                    updatedAt = o.optLong("updatedAt", 0L)
                )
            }.getOrDefault(BusinessConfig())
        }

        fun fromFirestoreMap(m: Map<String, Any?>?): BusinessConfig? {
            if (m == null || m.isEmpty()) return null
            fun b(key: String, def: Boolean) = m[key] as? Boolean ?: def
            fun s(key: String, def: String) = (m[key] as? String)?.takeIf { it.isNotBlank() } ?: def
            @Suppress("UNCHECKED_CAST")
            val qa = (m["homeQuickActions"] as? List<String>)?.filter { it.isNotBlank() }
                ?: listOf("tables", "process", "expense", "web_qr")
            return BusinessConfig(
                mode = s("mode", BusinessMode.CULINARY_RESTO.id),
                setupCompleted = b("setupCompleted", true),
                enableProcessBoard = b("enableProcessBoard", true),
                processLabelMode = s("processLabelMode", ProcessBoardLabel.KITCHEN.id),
                enableTables = b("enableTables", true),
                enableOrderTypes = b("enableOrderTypes", true),
                enableOpenBill = b("enableOpenBill", true),
                enableQueueNumber = b("enableQueueNumber", false),
                enableKitchenTicket = b("enableKitchenTicket", false),
                enableShift = b("enableShift", true),
                defaultPosView = s("defaultPosView", PosViewStyle.GRID.id),
                enableBarcodePos = b("enableBarcodePos", true),
                enableBundles = b("enableBundles", true),
                enableUnits = b("enableUnits", false),
                enableDecimalQty = b("enableDecimalQty", false),
                enableWholesalePrice = b("enableWholesalePrice", false),
                enableCustomAmount = b("enableCustomAmount", false),
                enableTax = b("enableTax", true),
                enableDiscountVoucher = b("enableDiscountVoucher", true),
                enableMembersPoints = b("enableMembersPoints", true),
                enableKasbon = b("enableKasbon", true),
                enableAiImport = b("enableAiImport", true),
                showHomeOmzet = b("showHomeOmzet", true),
                showHomeOpsStatus = b("showHomeOpsStatus", true),
                showHomeTopItems = b("showHomeTopItems", true),
                showHomeLowStock = b("showHomeLowStock", false),
                showHomeKasbonAlert = b("showHomeKasbonAlert", false),
                showHomeBranchPerf = b("showHomeBranchPerf", true),
                homeQuickActions = qa,
                updatedAt = (m["updatedAt"] as? Number)?.toLong() ?: 0L
            )
        }
    }
}

object BusinessConfigPresets {
    fun forMode(mode: BusinessMode, setupCompleted: Boolean = true): BusinessConfig {
        val now = System.currentTimeMillis()
        return when (mode) {
            BusinessMode.CULINARY_RESTO -> BusinessConfig(
                mode = mode.id, setupCompleted = setupCompleted,
                enableProcessBoard = true, processLabelMode = ProcessBoardLabel.KITCHEN.id,
                enableTables = true, enableOrderTypes = true, enableOpenBill = true,
                enableQueueNumber = true, enableKitchenTicket = true, enableShift = true,
                defaultPosView = PosViewStyle.GRID.id, enableBarcodePos = false,
                enableBundles = true, enableUnits = false, enableDecimalQty = false,
                enableWholesalePrice = false, enableCustomAmount = true,
                enableTax = true, enableDiscountVoucher = true, enableMembersPoints = true,
                enableKasbon = true, enableAiImport = true,
                showHomeOmzet = true, showHomeOpsStatus = true, showHomeTopItems = true,
                showHomeLowStock = false, showHomeKasbonAlert = false, showHomeBranchPerf = true,
                homeQuickActions = listOf("tables", "process", "expense", "web_qr"),
                updatedAt = now
            )

            BusinessMode.CULINARY_CART -> BusinessConfig(
                mode = mode.id, setupCompleted = setupCompleted,
                enableProcessBoard = false, processLabelMode = ProcessBoardLabel.KITCHEN.id,
                enableTables = false, enableOrderTypes = false, enableOpenBill = false,
                enableQueueNumber = true, enableKitchenTicket = false, enableShift = true,
                defaultPosView = PosViewStyle.GRID.id, enableBarcodePos = false,
                enableBundles = true, enableUnits = false, enableDecimalQty = false,
                enableWholesalePrice = false, enableCustomAmount = true,
                enableTax = false, enableDiscountVoucher = true, enableMembersPoints = true,
                enableKasbon = false, enableAiImport = true,
                showHomeOmzet = true, showHomeOpsStatus = false, showHomeTopItems = true,
                showHomeLowStock = false, showHomeKasbonAlert = false, showHomeBranchPerf = true,
                homeQuickActions = listOf("expense", "shift", "web_qr", "report"),
                updatedAt = now
            )

            BusinessMode.GROCERY -> BusinessConfig(
                mode = mode.id, setupCompleted = setupCompleted,
                enableProcessBoard = false, processLabelMode = ProcessBoardLabel.KITCHEN.id,
                enableTables = false, enableOrderTypes = false, enableOpenBill = true,
                enableQueueNumber = false, enableKitchenTicket = false, enableShift = true,
                defaultPosView = PosViewStyle.LIST.id, enableBarcodePos = true,
                enableBundles = true, enableUnits = true, enableDecimalQty = true,
                enableWholesalePrice = true, enableCustomAmount = true,
                enableTax = false, enableDiscountVoucher = true, enableMembersPoints = true,
                enableKasbon = true, enableAiImport = true,
                showHomeOmzet = true, showHomeOpsStatus = false, showHomeTopItems = false,
                showHomeLowStock = true, showHomeKasbonAlert = true, showHomeBranchPerf = true,
                homeQuickActions = listOf("scan", "note_ai", "stock", "kasbon"),
                updatedAt = now
            )

            BusinessMode.RETAIL -> BusinessConfig(
                mode = mode.id, setupCompleted = setupCompleted,
                enableProcessBoard = false, processLabelMode = ProcessBoardLabel.SERVICE.id,
                enableTables = false, enableOrderTypes = false, enableOpenBill = true,
                enableQueueNumber = false, enableKitchenTicket = false, enableShift = true,
                defaultPosView = PosViewStyle.GRID.id, enableBarcodePos = true,
                enableBundles = true, enableUnits = true, enableDecimalQty = true,
                enableWholesalePrice = true, enableCustomAmount = true,
                enableTax = false, enableDiscountVoucher = true, enableMembersPoints = true,
                enableKasbon = true, enableAiImport = true,
                showHomeOmzet = true, showHomeOpsStatus = false, showHomeTopItems = true,
                showHomeLowStock = true, showHomeKasbonAlert = true, showHomeBranchPerf = true,
                homeQuickActions = listOf("scan", "stock", "kasbon", "web_qr"),
                updatedAt = now
            )

            BusinessMode.SERVICE -> BusinessConfig(
                mode = mode.id, setupCompleted = setupCompleted,
                enableProcessBoard = true, processLabelMode = ProcessBoardLabel.LAUNDRY.id,
                enableTables = false, enableOrderTypes = false, enableOpenBill = true,
                enableQueueNumber = true, enableKitchenTicket = false, enableShift = true,
                defaultPosView = PosViewStyle.LIST.id, enableBarcodePos = false,
                enableBundles = true, enableUnits = true, enableDecimalQty = true,
                enableWholesalePrice = false, enableCustomAmount = true,
                enableTax = false, enableDiscountVoucher = true, enableMembersPoints = true,
                enableKasbon = true, enableAiImport = true,
                showHomeOmzet = true, showHomeOpsStatus = true, showHomeTopItems = false,
                showHomeLowStock = false, showHomeKasbonAlert = true, showHomeBranchPerf = true,
                homeQuickActions = listOf("process", "kasbon", "expense", "web_qr"),
                updatedAt = now
            )

            BusinessMode.CUSTOM -> BusinessConfig(
                mode = mode.id, setupCompleted = setupCompleted,
                enableProcessBoard = true, processLabelMode = ProcessBoardLabel.KITCHEN.id,
                enableTables = true, enableOrderTypes = true, enableOpenBill = true,
                enableQueueNumber = true, enableKitchenTicket = false, enableShift = true,
                defaultPosView = PosViewStyle.GRID.id, enableBarcodePos = true,
                enableBundles = true, enableUnits = true, enableDecimalQty = true,
                enableWholesalePrice = true, enableCustomAmount = true,
                enableTax = true, enableDiscountVoucher = true, enableMembersPoints = true,
                enableKasbon = true, enableAiImport = true,
                showHomeOmzet = true, showHomeOpsStatus = true, showHomeTopItems = true,
                showHomeLowStock = true, showHomeKasbonAlert = true, showHomeBranchPerf = true,
                homeQuickActions = listOf("process", "expense", "stock", "kasbon"),
                updatedAt = now
            )
        }
    }
}

object BusinessConfigState {
    var current by mutableStateOf(BusinessConfig())
        private set

    fun update(config: BusinessConfig) {
        current = config
    }
}

fun Double.formatQty(): String {
    val roundedInt = kotlin.math.round(this).toLong()
    return if (kotlin.math.abs(this - roundedInt) < 0.0001) {
        roundedInt.toString()
    } else {
        String.format(Locale.US, "%.2f", this).trimEnd('0').trimEnd('.')
    }
}
