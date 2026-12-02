package com.iyonzkasir.ui.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.data.remote.BarcodeLookupHelper
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.hardware.BarcodeScannerDialog
import kotlinx.coroutines.launch

@Composable
fun PosV2Screen(
    app: AppContainer,
    controller: PosV2Controller,
    onOpenCart: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val cfg = BusinessConfigState.current
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val activeOutletId = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())
    val products by app.catalogRepo.products.collectAsState(initial = emptyList())
    val dbCategories by app.catalogRepo.categories.collectAsState(initial = emptyList())
    val bundles by app.catalogRepo.bundles.collectAsState(initial = emptyList())
    val outletStocks by app.stockRepo.observeOutletStocks(activeOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())
    val stockMap = remember(outletStocks) { outletStocks.associateBy { it.productId } }
    val tables by app.teamRepo.observeTables(activeOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())
    val openBills by app.orderRepo.observeOpenBills(activeOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())

    val cart by controller.cart.collectAsState()
    val subtotal by controller.subtotal.collectAsState()
    val total = controller.calcTotal(subtotal)

    val qtyByProductId = remember(cart) {
        cart.filter { !it.isBundle && it.product != null }
            .groupBy { it.product!!.id }
            .mapValues { (_, list) -> list.sumOf { it.qty } }
    }

    var viewStyle by remember(cfg.defaultPosView) { mutableStateOf(cfg.posViewEnum()) }
    LaunchedEffect(cfg.enableTables) {
        if (!cfg.enableTables && viewStyle == PosViewStyle.TABLE) viewStyle = cfg.posViewEnum()
    }

    var showScanner by remember { mutableStateOf(false) }
    var showMetaDialog by remember { mutableStateOf(false) }
    var showCustomAmount by remember { mutableStateOf(false) }
    var showAddTable by remember { mutableStateOf(false) }
    var showBundleTab by remember { mutableStateOf(false) }
    var pickingBundle by remember { mutableStateOf<BundleEntity?>(null) }
    var quickAddCode by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(controller.unknownBarcode) {
        val code = controller.unknownBarcode
        if (!code.isNullOrBlank()) quickAddCode = code
    }

    val categories = remember(products) { listOf(null) + products.map { it.categoryName }.distinct() }
    val filteredProds = remember(products, controller.searchQuery, controller.categoryFilter) {
        products.filter {
            (controller.categoryFilter == null || it.categoryName == controller.categoryFilter) &&
                (controller.searchQuery.isBlank() || it.name.contains(controller.searchQuery, true) || it.barcode.contains(controller.searchQuery, true))
        }
    }
    val filteredBundles = remember(bundles, controller.searchQuery) {
        bundles.filter { controller.searchQuery.isBlank() || it.name.contains(controller.searchQuery, true) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(AppColors.canvas)) {
        val isTablet = maxWidth >= 680.dp

        Row(Modifier.fillMaxSize()) {
            // ── KIRI / UTAMA: Katalog Moka/Majoo Style ──
            Box(Modifier.weight(if (isTablet) 0.62f else 1f).fillMaxHeight()) {
                Column(Modifier.fillMaxSize()) {
                    Surface(color = AppColors.card) {
                        Column {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = AppSp.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
                            ) {
                                OutlinedTextField(
                                    value = controller.searchQuery,
                                    onValueChange = { controller.searchQuery = it },
                                    placeholder = { Text("Cari barang / menu...", style = MaterialTheme.typography.bodySmall) },
                                    leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = AppColors.inkMuted) },
                                    trailingIcon = {
                                        if (controller.searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { controller.searchQuery = "" }) {
                                                Icon(Icons.Default.Close, "Hapus", Modifier.size(18.dp), tint = AppColors.inkMuted)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = AppRd.card,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedContainerColor = AppColors.cardAlt,
                                        focusedContainerColor = AppColors.card,
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedBorderColor = AppColors.brand
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                // Switch Grid / List
                                Surface(
                                    onClick = {
                                        viewStyle = if (viewStyle == PosViewStyle.LIST) PosViewStyle.GRID else PosViewStyle.LIST
                                    },
                                    shape = AppRd.card,
                                    color = AppColors.cardAlt,
                                    border = BorderStroke(1.dp, AppColors.border),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            if (viewStyle == PosViewStyle.LIST) Icons.Default.GridView else Icons.Default.ViewList,
                                            "Ganti Tampilan",
                                            tint = AppColors.ink
                                        )
                                    }
                                }
                                if (cfg.enableCustomAmount) {
                                    Surface(
                                        onClick = { showCustomAmount = true },
                                        shape = AppRd.card,
                                        color = AppColors.cardAlt,
                                        border = BorderStroke(1.dp, AppColors.border),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("+Rp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AppColors.brand)
                                        }
                                    }
                                }
                                if (cfg.enableBarcodePos) {
                                    Surface(
                                        onClick = { showScanner = true },
                                        shape = AppRd.card,
                                        color = AppColors.brand,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.QrCodeScanner, "Scan", tint = Color.White)
                                        }
                                    }
                                }
                            }

                            controller.barcodeNotice?.let { msg ->
                                Surface(
                                    color = AppColors.brandSoft,
                                    border = BorderStroke(1.dp, AppColors.brand.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = AppSp.xs),
                                    shape = RoundedCornerShape(AppRd.sm)
                                ) {
                                    Row(Modifier.padding(horizontal = AppSp.md, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = AppColors.ink, modifier = Modifier.weight(1f))
                                        controller.unknownBarcode?.let { code ->
                                            TextButton(
                                                onClick = { quickAddCode = code },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                modifier = Modifier.height(30.dp)
                                            ) { Text("Tambah Cepat", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AppColors.brand) }
                                        }
                                        IconButton(onClick = { controller.barcodeNotice = null; controller.unknownBarcode = null }, modifier = Modifier.size(24.dp)) {
                                            Icon(Icons.Default.Close, null, Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }

                            if (cfg.enableTables || cfg.enableOrderTypes) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = AppSp.md, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
                                ) {
                                    if (cfg.enableTables) {
                                        item {
                                            val activeTbl = viewStyle == PosViewStyle.TABLE
                                            Surface(
                                                onClick = {
                                                    viewStyle = if (activeTbl) cfg.posViewEnum() else PosViewStyle.TABLE
                                                },
                                                shape = AppRd.pill,
                                                color = if (activeTbl || controller.tableNumber.isNotBlank()) AppColors.brandSoft else AppColors.cardAlt,
                                                border = BorderStroke(1.dp, if (activeTbl) AppColors.brand else AppColors.border)
                                            ) {
                                                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.TableRestaurant, null, Modifier.size(15.dp), tint = if (activeTbl) AppColors.brand else AppColors.ink)
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        if (activeTbl) "Kembali ke Menu"
                                                        else if (controller.tableNumber.isNotBlank()) "Meja ${controller.tableNumber}"
                                                        else "Daftar Meja",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (activeTbl) AppColors.brandDark else AppColors.ink
                                                    )
                                                }
                                            }
                                        }
                                        item {
                                            Surface(
                                                onClick = { showMetaDialog = true },
                                                shape = AppRd.pill,
                                                color = if (controller.customerName.isNotBlank()) AppColors.brandSoft else AppColors.card,
                                                border = BorderStroke(1.dp, AppColors.border)
                                            ) {
                                                Text(
                                                    controller.customerName.ifBlank { "Nama Tamu" },
                                                    Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = AppColors.ink
                                                )
                                            }
                                        }
                                    }
                                    if (cfg.enableOrderTypes) {
                                        items(OrderType.entries) { t ->
                                            val sel = controller.orderType == t.id
                                            Surface(
                                                onClick = { controller.orderType = t.id },
                                                shape = AppRd.pill,
                                                color = if (sel) AppColors.brandSoft else AppColors.card,
                                                border = BorderStroke(1.dp, if (sel) AppColors.brand.copy(alpha = 0.45f) else AppColors.border)
                                            ) {
                                                Text(
                                                    t.label,
                                                    Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (sel) AppColors.brandDark else AppColors.inkMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (viewStyle != PosViewStyle.TABLE) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = AppSp.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (cfg.enableBundles && bundles.isNotEmpty()) {
                                        CleanFilterPill(label = "Menu", selected = !showBundleTab, onClick = { showBundleTab = false })
                                        Spacer(Modifier.width(AppSp.xs))
                                        CleanFilterPill(label = "Paket (${bundles.size})", selected = showBundleTab, onClick = { showBundleTab = true })
                                        Spacer(Modifier.width(AppSp.sm))
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs), modifier = Modifier.weight(1f)) {
                                        items(categories) { cat ->
                                            CleanFilterPill(
                                                label = cat ?: "Semua",
                                                selected = !showBundleTab && cat == controller.categoryFilter,
                                                onClick = { showBundleTab = false; controller.categoryFilter = cat }
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                        }
                    }

                    // ── AREA KONTEN POS ──
                    Box(Modifier.weight(1f)) {
                        when {
                            viewStyle == PosViewStyle.TABLE && cfg.enableTables -> {
                                TableGridPane(
                                    tables = tables,
                                    openBills = openBills,
                                    onSelectEmptyTable = { tblName ->
                                        controller.tableNumber = tblName
                                        viewStyle = cfg.posViewEnum()
                                    },
                                    onSelectOpenBill = { billId ->
                                        controller.loadOpenBill(billId)
                                        viewStyle = cfg.posViewEnum()
                                    },
                                    onSeedTables = {
                                        scope.launch {
                                            app.teamRepo.seedDefaultTablesIfEmpty(SessionManager.businessId, activeOutletId, 6)
                                        }
                                    },
                                    onAddTable = { showAddTable = true }
                                )
                            }
                            showBundleTab -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(if (isTablet) 3 else 2),
                                    contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, top = AppSp.md, bottom = 104.dp),
                                    horizontalArrangement = Arrangement.spacedBy(AppSp.md),
                                    verticalArrangement = Arrangement.spacedBy(AppSp.md)
                                ) {
                                    items(filteredBundles, key = { it.id }, contentType = { "bundle" }) { b ->
                                        CleanCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = AppRd.card,
                                            onClick = if (b.available) { { pickingBundle = b } } else null
                                        ) {
                                            Box(Modifier.fillMaxWidth().height(104.dp)) {
                                                MenuPhotoBox(b.localPhotoPath, b.remotePhotoUrl, "🎁", Modifier.fillMaxSize())
                                                if (!b.available) {
                                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                                                        Text("HABIS", color = Color.White, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            Column(Modifier.padding(AppSp.md)) {
                                                Text(b.name, fontWeight = FontWeight.SemiBold, color = AppColors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Spacer(Modifier.height(4.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(b.bundlePrice.toRupiah(), style = MaterialTheme.typography.bodyMedium.tabular(), color = AppColors.brand, fontWeight = FontWeight.Bold)
                                                    if (b.originalPrice > b.bundlePrice) {
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(b.originalPrice.toRupiah(), style = MaterialTheme.typography.labelSmall.tabular(), textDecoration = TextDecoration.LineThrough, color = AppColors.inkMuted)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            filteredProds.isEmpty() -> {
                                EmptyPlaceholder(Icons.Default.RestaurantMenu, "Menu belum ada", "Tambahkan produk di tab Kelola > Produk & Kategori")
                            }
                            viewStyle == PosViewStyle.LIST -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, top = AppSp.sm, bottom = 104.dp),
                                    verticalArrangement = Arrangement.spacedBy(AppSp.xs)
                                ) {
                                    items(filteredProds, key = { it.id }, contentType = { "prod_list" }) { p ->
                                        val st = stockMap[p.id]
                                        val isAvail = p.available && (st?.available ?: true) && (!p.trackStock || (st?.stockQty ?: 0.0) > 0.0)
                                        val inCartQty = qtyByProductId[p.id] ?: 0.0
                                        PosListRow(
                                            product = p,
                                            stock = st,
                                            isAvail = isAvail,
                                            inCartQty = inCartQty,
                                            showUnits = cfg.enableUnits,
                                            showWholesale = cfg.enableWholesalePrice,
                                            onAdd = { controller.addProduct(p, st) },
                                            onDec = { controller.decrease("P:${p.id}|") }
                                        )
                                    }
                                }
                            }
                            else -> {
                                val cols = if (isTablet) 3 else 2
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(cols),
                                    contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, top = AppSp.md, bottom = 104.dp),
                                    horizontalArrangement = Arrangement.spacedBy(AppSp.md),
                                    verticalArrangement = Arrangement.spacedBy(AppSp.md)
                                ) {
                                    items(filteredProds, key = { it.id }, contentType = { "prod_grid" }) { p ->
                                        val st = stockMap[p.id]
                                        val isAvail = p.available && (st?.available ?: true) && (!p.trackStock || (st?.stockQty ?: 0.0) > 0.0)
                                        val inCartQty = qtyByProductId[p.id] ?: 0.0
                                        PosGridCard(
                                            product = p,
                                            stock = st,
                                            isAvail = isAvail,
                                            inCartQty = inCartQty,
                                            showUnits = cfg.enableUnits,
                                            onClick = { controller.addProduct(p, st) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Cart Bar (khusus HP / bukan Split Screen)
                if (!isTablet && cart.isNotEmpty()) {
                    val countStr = cart.sumOf { it.qty }.formatQty()
                    Surface(
                        onClick = onOpenCart,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(AppSp.lg),
                        color = AppColors.brand,
                        shape = AppRd.cardLg,
                        shadowElevation = 4.dp
                    ) {
                        Row(Modifier.padding(horizontal = AppSp.lg, vertical = AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = Color.White.copy(alpha = 0.22f), shape = RoundedCornerShape(AppRd.sm)) {
                                Text(
                                    "$countStr item",
                                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Spacer(Modifier.width(AppSp.md))
                            Text(
                                total.toRupiah(),
                                style = MaterialTheme.typography.titleMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Bayar / Detail", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Default.ArrowForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // ── KANAN (KHUSUS TABLET): Panel Keranjang Split Screen ──
            if (isTablet) {
                VerticalDivider(thickness = 1.dp, color = AppColors.border)
                Surface(Modifier.weight(0.38f).fillMaxHeight(), color = AppColors.card) {
                    Column(Modifier.fillMaxSize().padding(AppSp.md)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Keranjang", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AppColors.ink)
                                val subInfo = buildString {
                                    if (cfg.enableTables && controller.tableNumber.isNotBlank()) append("Meja ${controller.tableNumber} • ")
                                    if (cfg.enableOrderTypes) append(OrderType.fromId(controller.orderType).label)
                                }.trim(' ', '•')
                                if (subInfo.isNotBlank()) Text(subInfo, style = MaterialTheme.typography.labelSmall, color = AppColors.brand)
                            }
                            if (cart.isNotEmpty()) {
                                TextButton(onClick = { controller.resetOrder() }) {
                                    Text("Reset", color = AppColors.danger, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = AppSp.sm), thickness = 1.dp, color = AppColors.border)
                        if (cart.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("Ketuk produk di kiri untuk menambahkan", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                            }
                        } else {
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                                items(cart, key = { it.key }) { item ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = AppColors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${item.unitPrice.toRupiah()} × ${item.qty.formatQty()}", style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.inkMuted)
                                        }
                                        IconButton(onClick = { controller.decrease(item.key) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.RemoveCircleOutline, null, Modifier.size(18.dp), tint = AppColors.inkMuted)
                                        }
                                        Text(item.lineTotal.toRupiah(), style = MaterialTheme.typography.bodySmall.tabular(), fontWeight = FontWeight.Bold, color = AppColors.ink)
                                    }
                                }
                            }
                            HorizontalDivider(Modifier.padding(vertical = AppSp.sm), thickness = 1.dp, color = AppColors.border)
                            Row {
                                Text("Total", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = AppColors.ink)
                                Text(total.toRupiah(), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                            }
                            Spacer(Modifier.height(AppSp.sm))
                            Button(
                                onClick = onOpenCart,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = AppRd.card,
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                            ) {
                                Text("Proses & Bayar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(onResult = { code -> controller.scanBarcode(code, stockMap); showScanner = false }, onDismiss = { showScanner = false })
    }
    if (showCustomAmount) {
        var cName by remember { mutableStateOf("Item Tambahan") }
        var cPrice by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomAmount = false },
            containerColor = AppColors.card,
            title = { Text("Input Nominal Bebas", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    OutlinedTextField(cName, { cName = it }, label = { Text("Nama Barang / Jasa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(cPrice, { cPrice = it.filter { c -> c.isDigit() }.take(9) }, label = { Text("Harga (Rp) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                val p = cPrice.toLongOrNull() ?: 0L
                TextButton(enabled = p > 0L, onClick = {
                    controller.addCustomAmount(cName, p)
                    showCustomAmount = false
                }) { Text("Tambahkan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCustomAmount = false }) { Text("Batal") } }
        )
    }
    if (showAddTable) {
        var tName by remember { mutableStateOf("") }
        var tArea by remember { mutableStateOf("Utama") }
        AlertDialog(
            onDismissRequest = { showAddTable = false },
            containerColor = AppColors.card,
            title = { Text("Tambah Meja Baru", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    OutlinedTextField(tName, { tName = it.take(16) }, label = { Text("Nomor / Nama Meja *") }, placeholder = { Text("cth: 7 atau VIP 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(tArea, { tArea = it.take(20) }, label = { Text("Area (Indoor / Outdoor)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = tName.isNotBlank(), onClick = {
                    scope.launch {
                        app.teamRepo.saveTable(StoreTableEntity(
                            businessId = SessionManager.businessId,
                            outletId = activeOutletId,
                            name = tName.trim(),
                            area = tArea.trim().ifBlank { "Utama" },
                            sortOrder = tables.size + 1
                        ))
                        app.triggerSyncInBackground()
                        showAddTable = false
                    }
                }) { Text("Simpan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddTable = false }) { Text("Batal") } }
        )
    }
    quickAddCode?.let { code ->
        QuickAddBarcodeDialog(
            app = app,
            barcode = code,
            activeOutletId = activeOutletId,
            categories = dbCategories,
            onSavedAndAddToCart = { prod, stock ->
                controller.unknownBarcode = null
                controller.barcodeNotice = "✓ ${prod.name} tersimpan & masuk keranjang"
                controller.addProduct(prod, stock)
                quickAddCode = null
            },
            onDismiss = { quickAddCode = null }
        )
    }
    if (showMetaDialog) {
        var tMeja by remember { mutableStateOf(controller.tableNumber) }
        var tNama by remember { mutableStateOf(controller.customerName) }
        AlertDialog(
            onDismissRequest = { showMetaDialog = false },
            containerColor = AppColors.card,
            title = { Text("Meja & Pelanggan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    OutlinedTextField(tMeja, { tMeja = it.take(10) }, label = { Text("No. Meja (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(tNama, { tNama = it }, label = { Text("Nama Pelanggan (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { controller.tableNumber = tMeja.trim(); controller.customerName = tNama.trim(); showMetaDialog = false }) { Text("Simpan", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showMetaDialog = false }) { Text("Batal") } }
        )
    }
    pickingBundle?.let { b ->
        BundlePickDialog(app, b, products, onDismiss = { pickingBundle = null }) { picks ->
            controller.addBundle(b, picks); pickingBundle = null
        }
    }
}

@Composable
private fun PosGridCard(
    product: ProductEntity,
    stock: OutletStockEntity?,
    isAvail: Boolean,
    inCartQty: Double,
    showUnits: Boolean,
    onClick: () -> Unit
) {
    CleanCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AppRd.card,
        borderColor = if (inCartQty > 0.0) AppColors.brand else AppColors.border,
        borderWidth = if (inCartQty > 0.0) 1.5.dp else 1.dp,
        onClick = if (isAvail) onClick else null
    ) {
        Box(Modifier.fillMaxWidth().height(104.dp)) {
            MenuPhotoBox(product.localPhotoPath, product.remotePhotoUrl, modifier = Modifier.fillMaxSize())
            if (!isAvail) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    Text("HABIS", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
            } else {
                if (inCartQty > 0.0) {
                    Surface(Modifier.padding(6.dp).align(Alignment.TopStart), color = AppColors.brand, shape = AppRd.pill) {
                        Text(
                            "${inCartQty.formatQty()}x",
                            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (product.trackStock) {
                    val qty = stock?.stockQty ?: 0.0
                    Surface(
                        Modifier.padding(6.dp).align(Alignment.TopEnd),
                        color = if (qty <= (stock?.minStock ?: 5.0)) AppColors.danger else Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(qty.formatQty(), Modifier.padding(horizontal = 6.dp, vertical = 2.dp), color = Color.White, style = MaterialTheme.typography.labelSmall.tabular(), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Column(Modifier.padding(AppSp.md)) {
            Text(product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = AppColors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            val unitSuffix = if (showUnits && product.unit.isNotBlank()) "/${product.unit}" else ""
            Text("${product.sellPrice.toRupiah()}$unitSuffix", style = MaterialTheme.typography.bodyMedium.tabular(), color = AppColors.brand, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PosListRow(
    product: ProductEntity,
    stock: OutletStockEntity?,
    isAvail: Boolean,
    inCartQty: Double,
    showUnits: Boolean,
    showWholesale: Boolean,
    onAdd: () -> Unit,
    onDec: () -> Unit
) {
    CleanCard(
        modifier = Modifier.fillMaxWidth(),
        shape = AppRd.card,
        borderColor = if (inCartQty > 0.0) AppColors.brand else AppColors.border,
        borderWidth = if (inCartQty > 0.0) 1.5.dp else 1.dp,
        onClick = if (isAvail) onAdd else null
    ) {
        Row(Modifier.padding(horizontal = AppSp.md, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (isAvail) AppColors.ink else AppColors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val unitSuffix = if (showUnits && product.unit.isNotBlank()) " /${product.unit}" else ""
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${product.sellPrice.toRupiah()}$unitSuffix", style = MaterialTheme.typography.bodySmall.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                    if (product.trackStock) {
                        val qty = stock?.stockQty ?: 0.0
                        val low = qty <= (stock?.minStock ?: 5.0)
                        Text("  • Stok: ${qty.formatQty()}", style = MaterialTheme.typography.labelSmall.tabular(), color = if (low) AppColors.danger else AppColors.inkMuted)
                    }
                }
                if (showWholesale && product.wholesaleMinQty > 0 && product.wholesalePrice > 0L) {
                    Text("Grosir ≥${product.wholesaleMinQty}: ${product.wholesalePrice.toRupiah()}", style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.success)
                }
            }
            Spacer(Modifier.width(AppSp.sm))
            if (!isAvail) {
                Surface(color = AppColors.cardAlt, shape = RoundedCornerShape(AppRd.xs)) {
                    Text("HABIS", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.danger)
                }
            } else if (inCartQty > 0.0) {
                Surface(shape = AppRd.pill, color = AppColors.brandSoft, border = BorderStroke(1.dp, AppColors.brand.copy(alpha = 0.4f))) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDec, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Remove, null, Modifier.size(16.dp), tint = AppColors.brandDark)
                        }
                        Text(inCartQty.formatQty(), style = MaterialTheme.typography.bodySmall.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brandDark, modifier = Modifier.padding(horizontal = 4.dp))
                        IconButton(onClick = onAdd, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Add, null, Modifier.size(16.dp), tint = AppColors.brandDark)
                        }
                    }
                }
            } else {
                Surface(onClick = onAdd, shape = RoundedCornerShape(10.dp), color = AppColors.brand, modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TableGridPane(
    tables: List<StoreTableEntity>,
    openBills: List<OrderEntity>,
    onSelectEmptyTable: (String) -> Unit,
    onSelectOpenBill: (String) -> Unit,
    onSeedTables: () -> Unit,
    onAddTable: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(AppSp.md), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PILIH MEJA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted, modifier = Modifier.weight(1f))
            TextButton(onClick = onAddTable) {
                Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah Meja", fontWeight = FontWeight.Bold)
            }
        }
        if (tables.isEmpty()) {
            EmptyPlaceholder(
                icon = Icons.Default.TableRestaurant,
                title = "Belum ada daftar meja",
                subtitle = "Buat 6 meja default sekaligus atau tambah manual",
                actionLabel = "Buat 6 Meja Default",
                onAction = onSeedTables
            )
        } else {
            val billByTable = remember(openBills) {
                openBills.filter { it.tableNumber.isNotBlank() }.associateBy { it.tableNumber.trim().lowercase() }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(AppSp.sm),
                verticalArrangement = Arrangement.spacedBy(AppSp.sm),
                contentPadding = PaddingValues(bottom = 90.dp)
            ) {
                items(tables, key = { it.id }) { tbl ->
                    val shortName = tbl.name.removePrefix("Meja ").trim()
                    val matchedBill = billByTable[tbl.name.trim().lowercase()] ?: billByTable[shortName.lowercase()]
                    val occupied = matchedBill != null
                    CleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppRd.card,
                        containerColor = if (occupied) AppColors.brandSoft else AppColors.card,
                        borderColor = if (occupied) AppColors.brand else AppColors.border,
                        onClick = {
                            if (matchedBill != null) onSelectOpenBill(matchedBill.id)
                            else onSelectEmptyTable(shortName.ifBlank { tbl.name })
                        }
                    ) {
                        Column(Modifier.padding(AppSp.md), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.TableRestaurant, null, tint = if (occupied) AppColors.brand else AppColors.inkMuted)
                            Spacer(Modifier.height(4.dp))
                            Text(tbl.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = AppColors.ink, maxLines = 1)
                            Text(
                                if (matchedBill != null) matchedBill.total.toRupiah() else "Kosong",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = if (occupied) FontWeight.Bold else FontWeight.Normal,
                                color = if (occupied) AppColors.brandDark else AppColors.inkMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddBarcodeDialog(
    app: AppContainer,
    barcode: String,
    activeOutletId: String,
    categories: List<CategoryEntity>,
    onSavedAndAddToCart: (ProductEntity, OutletStockEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val canSeeCost = SessionManager.can(AppAccess.VIEW_PROFIT_HPP)
    var lookingUp by remember { mutableStateOf(true) }
    var lookupHint by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var priceTxt by remember { mutableStateOf("") }
    var costTxt by remember { mutableStateOf("") }
    var catName by remember { mutableStateOf(categories.firstOrNull()?.name ?: "Umum") }
    var trackStock by remember { mutableStateOf(true) }
    var initStockTxt by remember { mutableStateOf("10") }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(barcode) {
        lookingUp = true
        val info = BarcodeLookupHelper.lookup(barcode)
        lookingUp = false
        if (info != null) {
            if (name.isBlank()) name = info.name
            if (info.suggestedCategory.isNotBlank()) catName = info.suggestedCategory
            lookupHint = "Ditemukan (${info.source}): ${info.name}"
        } else lookupHint = "Belum ada di database online, isi manual"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AddShoppingCart, null, tint = AppColors.brand)
                Spacer(Modifier.width(AppSp.sm))
                Text("Tambah Cepat Barang", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                Surface(color = AppColors.cardAlt, shape = AppRd.card, border = BorderStroke(1.dp, AppColors.border)) {
                    Row(Modifier.fillMaxWidth().padding(AppSp.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text("Barcode: $barcode", style = MaterialTheme.typography.labelMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.ink, modifier = Modifier.weight(1f))
                        if (lookingUp) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AppColors.brand)
                    }
                }
                lookupHint?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = AppColors.brand, fontWeight = FontWeight.Medium) }
                OutlinedTextField(name, { name = it; err = null }, label = { Text("Nama Barang *") }, singleLine = true, shape = AppRd.card, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(priceTxt, { priceTxt = it.filter { c -> c.isDigit() }.take(9); err = null },
                    label = { Text("Harga Jual (Rp) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = AppRd.card, modifier = Modifier.fillMaxWidth())
                if (canSeeCost) {
                    OutlinedTextField(costTxt, { costTxt = it.filter { c -> c.isDigit() }.take(9) },
                        label = { Text("Harga Modal (opsional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = AppRd.card, modifier = Modifier.fillMaxWidth())
                }
                val catOptions = remember(categories, catName) {
                    (categories.map { it.name } + listOf(catName, "Umum")).distinct().filter { it.isNotBlank() }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    items(catOptions) { c -> CleanFilterPill(label = c, selected = catName == c, onClick = { catName = c }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Lacak Stok", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = AppColors.ink)
                    Switch(checked = trackStock, onCheckedChange = { trackStock = it })
                }
                if (trackStock) {
                    OutlinedTextField(initStockTxt, { initStockTxt = it.filter { c -> c.isDigit() || c == '.' }.take(7) },
                        label = { Text("Stok Awal") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = AppRd.card, modifier = Modifier.fillMaxWidth())
                }
                err?.let { Text(it, color = AppColors.danger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val price = priceTxt.toLongOrNull() ?: 0L
                if (name.isBlank() || price <= 0L) { err = "Nama barang & harga jual wajib diisi"; return@TextButton }
                scope.launch {
                    val matchedCat = categories.firstOrNull { it.name.equals(catName, ignoreCase = true) }
                    val finalCatId = matchedCat?.id ?: newUuid()
                    if (matchedCat == null && catName.isNotBlank() && catName != "Umum") {
                        app.catalogRepo.saveCategory(CategoryEntity(id = finalCatId, businessId = SessionManager.businessId, name = catName))
                    }
                    val prodId = newUuid()
                    val prod = ProductEntity(
                        id = prodId, businessId = SessionManager.businessId, name = name.trim(),
                        categoryId = if (catName == "Umum") "" else finalCatId, categoryName = catName.ifBlank { "Umum" },
                        sellPrice = price, costPrice = costTxt.toLongOrNull() ?: 0L, barcode = barcode.trim(), trackStock = trackStock
                    )
                    app.catalogRepo.saveProduct(prod)
                    var stockObj: OutletStockEntity? = null
                    if (trackStock && activeOutletId.isNotBlank()) {
                        val qty = (initStockTxt.toDoubleOrNull() ?: 1.0).coerceAtLeast(1.0)
                        app.stockRepo.adjustStock(SessionManager.businessId, activeOutletId, prod, qty, 5.0, "Tambah cepat POS", StockMoveType.IN)
                        stockObj = OutletStockEntity(id = OutletStockEntity.key(activeOutletId, prod.id), businessId = SessionManager.businessId, outletId = activeOutletId, productId = prod.id, available = true, stockQty = qty)
                    }
                    app.triggerSyncInBackground()
                    onSavedAndAddToCart(prod, stockObj)
                }
            }) { Text("Simpan & Masuk Keranjang", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun BundlePickDialog(
    app: AppContainer,
    bundle: BundleEntity,
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<CartPick>) -> Unit
) {
    var groups by remember { mutableStateOf<List<BundleGroupEntity>>(emptyList()) }
    var optMap by remember { mutableStateOf<Map<String, List<BundleOptionEntity>>>(emptyMap()) }
    var picks by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    val prodMap = remember(products) { products.associateBy { it.id } }

    LaunchedEffect(bundle.id) {
        val (_, gs, om) = app.catalogRepo.loadBundleFull(bundle.id)
        groups = gs; optMap = om
        val init = mutableMapOf<String, Set<String>>()
        gs.forEach { g ->
            val opts = om[g.id].orEmpty()
            val defs = opts.filter { it.isDefaultPick }.map { it.id }.toSet()
            init[g.id] = if (defs.isNotEmpty()) defs else if (g.minPick > 0) opts.take(g.minPick).map { it.id }.toSet() else emptySet()
        }
        picks = init; loaded = true
    }

    val extra = picks.entries.sumOf { (gid, oids) -> optMap[gid].orEmpty().filter { it.id in oids }.sumOf { it.extraPrice * it.qty } }
    val valid = loaded && groups.all { g -> val sz = picks[g.id]?.size ?: 0; if (g.required) sz in g.minPick..g.maxPick else sz <= g.maxPick }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = { Text("${bundle.name} • ${(bundle.bundlePrice + extra).toRupiah()}", fontWeight = FontWeight.Bold) },
        text = {
            if (!loaded) Box(Modifier.fillMaxWidth().padding(AppSp.xl), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                groups.forEach { g ->
                    Text("${g.name} (${if (g.required) "Wajib ${g.minPick}-${g.maxPick}" else "Opsional maks ${g.maxPick}"})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    val cur = picks[g.id].orEmpty()
                    optMap[g.id].orEmpty().forEach { o ->
                        val checked = o.id in cur
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                val next = if (g.maxPick == 1) setOf(o.id) else if (checked) cur - o.id else if (cur.size < g.maxPick) cur + o.id else cur
                                picks = picks + (g.id to next)
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(prodMap[o.productId]?.name ?: o.productName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            if (o.extraPrice > 0L) Text("+${o.extraPrice.toRupiah()}", color = AppColors.success, style = MaterialTheme.typography.labelSmall.tabular(), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val res = mutableListOf<CartPick>()
                groups.forEach { g ->
                    val chosen = picks[g.id].orEmpty()
                    optMap[g.id].orEmpty().filter { it.id in chosen }.forEach { o ->
                        val p = prodMap[o.productId]
                        res += CartPick(o.id, g.id, g.name, o.productId, p?.name ?: o.productName, p?.costPrice ?: 0L, o.qty, o.extraPrice)
                    }
                }
                onConfirm(res)
            }) { Text("Tambahkan", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
