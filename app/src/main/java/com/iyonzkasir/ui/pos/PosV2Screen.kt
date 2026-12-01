package com.iyonzkasir.ui.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.hardware.BarcodeScannerDialog

@Composable
fun PosV2Screen(
    app: AppContainer,
    controller: PosV2Controller,
    onOpenCart: () -> Unit
) {
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val activeOutletId = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())
    val products by app.catalogRepo.products.collectAsState(initial = emptyList())
    val bundles by app.catalogRepo.bundles.collectAsState(initial = emptyList())
    val outletStocks by app.stockRepo.observeOutletStocks(activeOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())
    val stockMap = remember(outletStocks) { outletStocks.associateBy { it.productId } }

    val cart by controller.cart.collectAsState()
    val subtotal by controller.subtotal.collectAsState()
    val total = controller.calcTotal(subtotal)

    val qtyByProductId = remember(cart) {
        cart.filter { !it.isBundle && it.product != null }
            .groupBy { it.product!!.id }
            .mapValues { (_, list) -> list.sumOf { it.qty } }
    }

    var showScanner by remember { mutableStateOf(false) }
    var showMetaDialog by remember { mutableStateOf(false) }
    var showBundleTab by remember { mutableStateOf(false) }
    var pickingBundle by remember { mutableStateOf<BundleEntity?>(null) }

    val categories = remember(products) { listOf(null) + products.map { it.categoryName }.distinct() }
    val filteredProds = remember(products, controller.searchQuery, controller.categoryFilter) {
        products.filter {
            (controller.categoryFilter == null || it.categoryName == controller.categoryFilter) &&
                (controller.searchQuery.isBlank() || it.name.contains(controller.searchQuery, true))
        }
    }
    val filteredBundles = remember(bundles, controller.searchQuery) {
        bundles.filter { controller.searchQuery.isBlank() || it.name.contains(controller.searchQuery, true) }
    }

    Box(Modifier.fillMaxSize().background(AppColors.canvas)) {
        Column(Modifier.fillMaxSize()) {
            // ── Top Bar Putih Bersih ──
            Surface(color = AppColors.card) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = AppSp.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSp.sm)
                    ) {
                        OutlinedTextField(
                            value = controller.searchQuery,
                            onValueChange = { controller.searchQuery = it },
                            placeholder = { Text("Cari menu atau barang...", style = MaterialTheme.typography.bodyMedium) },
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
                        Surface(
                            onClick = { showScanner = true },
                            shape = AppRd.card,
                            color = AppColors.brand,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.QrCodeScanner, "Scan Barcode", tint = Color.White)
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
                                IconButton(onClick = { controller.barcodeNotice = null }, modifier = Modifier.size(22.dp)) {
                                    Icon(Icons.Default.Close, null, Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    // ── Baris Tipe Order & Meja ──
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppSp.md, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
                    ) {
                        item {
                            Surface(
                                onClick = { showMetaDialog = true },
                                shape = AppRd.pill,
                                color = if (controller.tableNumber.isNotBlank() || controller.customerName.isNotBlank()) AppColors.brandSoft else AppColors.cardAlt,
                                border = BorderStroke(1.dp, AppColors.border)
                            ) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TableRestaurant, null, Modifier.size(15.dp), tint = AppColors.ink)
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        buildString {
                                            if (controller.tableNumber.isNotBlank()) append("Meja ${controller.tableNumber}")
                                            if (controller.customerName.isNotBlank()) {
                                                if (isNotEmpty()) append(" • ")
                                                append(controller.customerName)
                                            }
                                            if (isEmpty()) append("Meja / Nama")
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AppColors.ink
                                    )
                                }
                            }
                        }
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

                    // ── Kategori ──
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = AppSp.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (bundles.isNotEmpty()) {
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
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                }
            }

            // ── Grid Produk / Paket ──
            BoxWithConstraints(Modifier.weight(1f)) {
                val cols = if (maxWidth >= 600.dp) 3 else 2
                if (!showBundleTab) {
                    if (filteredProds.isEmpty()) {
                        EmptyPlaceholder(Icons.Default.RestaurantMenu, "Menu belum ada", "Tambahkan produk di tab Kelola > Produk & Kategori")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols),
                            contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, top = AppSp.md, bottom = 104.dp),
                            horizontalArrangement = Arrangement.spacedBy(AppSp.md),
                            verticalArrangement = Arrangement.spacedBy(AppSp.md)
                        ) {
                            items(filteredProds, key = { it.id }) { p ->
                                val st = stockMap[p.id]
                                val isAvail = (st?.available ?: p.available) && (!p.trackStock || (st?.stockQty ?: 0) > 0)
                                val inCartQty = qtyByProductId[p.id] ?: 0
                                CleanCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = AppRd.card,
                                    borderColor = if (inCartQty > 0) AppColors.brand else AppColors.border,
                                    borderWidth = if (inCartQty > 0) 1.5.dp else 1.dp,
                                    onClick = if (isAvail) { { controller.addProduct(p, st) } } else null
                                ) {
                                    Box(Modifier.fillMaxWidth().height(108.dp)) {
                                        MenuPhotoBox(p.localPhotoPath, p.remotePhotoUrl, modifier = Modifier.fillMaxSize())
                                        if (!isAvail) {
                                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                                                Text("HABIS", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                            }
                                        } else {
                                            if (inCartQty > 0) {
                                                Surface(
                                                    Modifier.padding(6.dp).align(Alignment.TopStart),
                                                    color = AppColors.brand,
                                                    shape = AppRd.pill
                                                ) {
                                                    Text(
                                                        "${inCartQty}x",
                                                        Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            if (p.trackStock) {
                                                val qty = st?.stockQty ?: 0
                                                Surface(
                                                    Modifier.padding(6.dp).align(Alignment.TopEnd),
                                                    color = if (qty <= (st?.minStock ?: 5)) AppColors.danger else Color.Black.copy(alpha = 0.65f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        "$qty",
                                                        Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Column(Modifier.padding(AppSp.md)) {
                                        Text(
                                            p.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AppColors.ink,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            p.sellPrice.toRupiah(),
                                            style = MaterialTheme.typography.bodyMedium.tabular(),
                                            color = AppColors.brand,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, top = AppSp.md, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(AppSp.md),
                        verticalArrangement = Arrangement.spacedBy(AppSp.md)
                    ) {
                        items(filteredBundles, key = { it.id }) { b ->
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
            }
        }

        // ── Floating Cart Bar ──
        if (cart.isNotEmpty()) {
            val count = cart.sumOf { it.qty }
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
                            "$count item",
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
                    Text("Keranjang", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.ArrowForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    if (showScanner) {
        BarcodeScannerDialog(onResult = { code -> controller.scanBarcode(code, stockMap); showScanner = false }, onDismiss = { showScanner = false })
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

    val extra = picks.entries.sumOf { (gid, oids) ->
        optMap[gid].orEmpty().filter { it.id in oids }.sumOf { it.extraPrice * it.qty }
    }
    val valid = loaded && groups.all { g ->
        val sz = picks[g.id]?.size ?: 0
        if (g.required) sz in g.minPick..g.maxPick else sz <= g.maxPick
    }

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
