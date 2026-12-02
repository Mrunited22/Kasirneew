package com.iyonzkasir.ui.manage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.ui.pos.MenuPhotoBox
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogManageV2Screen(
    app: AppContainer,
    initialTab: Int = 0,
    onOpenNoteImport: () -> Unit = {},
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val products by app.catalogRepo.products.collectAsState(initial = emptyList())
    val categories by app.catalogRepo.categories.collectAsState(initial = emptyList())
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val cfg = BusinessConfigState.current

    var selectedOutletId by remember { mutableStateOf("") }
    LaunchedEffect(outlets) {
        if (selectedOutletId.isBlank() && outlets.isNotEmpty()) {
            selectedOutletId = SessionManager.activeTransactionOutletId(outlets.first().id)
        }
    }
    val activeOutletId = selectedOutletId.ifBlank { SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty()) }
    val stocks by app.stockRepo.observeOutletStocks(activeOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())
    val stockMap = remember(stocks) { stocks.associateBy { it.productId } }

    var tab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var search by remember { mutableStateOf("") }
    var editingProd by remember { mutableStateOf<ProductEntity?>(null) }
    var showProdDlg by remember { mutableStateOf(false) }
    var editingCat by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCatDlg by remember { mutableStateOf(false) }
    var showPresetDlg by remember { mutableStateOf(false) }
    var stockTarget by remember { mutableStateOf<ProductEntity?>(null) }

    val canEditMenu = SessionManager.can(AppAccess.MENU_MGMT)
    val canDelete = SessionManager.can(AppAccess.DELETE_DATA)

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Produk, Kategori & Stok", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } },
                    actions = {
                        if (tab == 0 && canEditMenu) {
                            if (cfg.enableAiImport) {
                                TextButton(onClick = onOpenNoteImport, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Icon(Icons.Default.DocumentScanner, null, Modifier.size(17.dp), tint = AppColors.brand)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Nota AI", color = AppColors.brand, fontWeight = FontWeight.Bold)
                                }
                            }
                            TextButton(onClick = { showPresetDlg = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Icon(Icons.Default.Storefront, null, Modifier.size(17.dp), tint = AppColors.ink)
                                Spacer(Modifier.width(4.dp))
                                Text("Sembako", color = AppColors.ink, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                )
                Surface(color = AppColors.card) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = AppSp.sm),
                        horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
                    ) {
                        CleanFilterPill("Produk (${products.size})", tab == 0, { tab = 0 })
                        CleanFilterPill("Kategori (${categories.size})", tab == 1, { tab = 1 })
                        CleanFilterPill("Stok Cabang", tab == 2, { tab = 2 })
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        },
        floatingActionButton = {
            if ((tab == 0 || tab == 1) && canEditMenu) {
                FloatingActionButton(
                    onClick = {
                        if (tab == 0) { editingProd = null; showProdDlg = true }
                        else { editingCat = null; showCatDlg = true }
                    },
                    containerColor = AppColors.brand,
                    contentColor = Color.White
                ) { Icon(Icons.Default.Add, null) }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (tab == 2 && outlets.size > 1 && (SessionManager.isOwner() || SessionManager.currentUser?.outletId == "ALL")) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AppSp.md, vertical = AppSp.sm),
                    horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
                ) {
                    items(outlets, key = { it.id }) { o ->
                        CleanFilterPill(label = o.name, selected = activeOutletId == o.id, onClick = { selectedOutletId = o.id })
                    }
                }
            }
            if (tab != 1) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Cari produk...") },
                    leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = AppColors.inkMuted) },
                    trailingIcon = {
                        if (search.isNotEmpty()) IconButton(onClick = { search = "" }) { Icon(Icons.Default.Close, null, Modifier.size(18.dp)) }
                    },
                    singleLine = true,
                    shape = AppRd.card,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = AppColors.card,
                        focusedContainerColor = AppColors.card,
                        unfocusedBorderColor = AppColors.border,
                        focusedBorderColor = AppColors.brand
                    ),
                    modifier = Modifier.fillMaxWidth().padding(AppSp.md)
                )
            }
            when (tab) {
                0 -> {
                    val list = products.filter { search.isBlank() || it.name.contains(search, true) || it.barcode.contains(search, true) }
                    if (list.isEmpty()) {
                        Column(
                            Modifier.fillMaxSize().padding(AppSp.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            EmptyPlaceholder(
                                icon = Icons.Default.RestaurantMenu,
                                title = "Belum ada produk",
                                subtitle = "Tambah manual (+), scan nota dengan Kamera AI, atau isi cepat Template Sembako",
                                actionLabel = if (canEditMenu && cfg.enableAiImport) "Scan Nota / Daftar Harga AI" else if (canEditMenu) "Isi Template Sembako" else null,
                                onAction = if (canEditMenu && cfg.enableAiImport) onOpenNoteImport else if (canEditMenu) { { showPresetDlg = true } } else null,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (canEditMenu && cfg.enableAiImport) {
                                OutlinedButton(
                                    onClick = { showPresetDlg = true },
                                    border = BorderStroke(1.dp, AppColors.border),
                                    shape = AppRd.card
                                ) { Text("Atau Isi Template Sembako", color = AppColors.ink) }
                            }
                        }
                    } else LazyColumn(contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        items(list, key = { it.id }) { p ->
                            CleanCard(Modifier.fillMaxWidth(), onClick = if (canEditMenu) { { editingProd = p; showProdDlg = true } } else null) {
                                Row(Modifier.padding(AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                                    MenuPhotoBox(p.localPhotoPath, p.remotePhotoUrl, modifier = Modifier.size(52.dp).clip(AppRd.card))
                                    Spacer(Modifier.width(AppSp.md))
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, fontWeight = FontWeight.Bold, color = AppColors.ink)
                                        val unitLabel = if (cfg.enableUnits && p.unit.isNotBlank()) " /${p.unit}" else ""
                                        Text("${p.categoryName} • ${p.sellPrice.toRupiah()}$unitLabel", style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.brand)
                                        if (cfg.enableWholesalePrice && p.wholesaleMinQty > 0 && p.wholesalePrice > 0L) {
                                            Text("Grosir ≥${p.wholesaleMinQty}: ${p.wholesalePrice.toRupiah()}", style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.success)
                                        }
                                        if (p.trackStock) {
                                            val stQty = stockMap[p.id]?.stockQty ?: 0.0
                                            Text("Stok cabang ini: ${stQty.formatQty()} ${p.unit}", style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.inkMuted)
                                        }
                                    }
                                    Switch(checked = p.available, onCheckedChange = { v -> scope.launch { app.catalogRepo.setProductAvailable(p.id, v); app.triggerSyncInBackground() } })
                                    if (canDelete) IconButton(onClick = { scope.launch { app.catalogRepo.deleteProduct(p); app.triggerSyncInBackground() } }) {
                                        Icon(Icons.Default.Delete, null, tint = AppColors.danger)
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> LazyColumn(contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, top = AppSp.md, bottom = 90.dp), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    items(categories, key = { it.id }) { c ->
                        CleanCard(Modifier.fillMaxWidth(), onClick = if (canEditMenu) { { editingCat = c; showCatDlg = true } } else null) {
                            Row(Modifier.padding(AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(c.colorHex.toColorSafe()))
                                Spacer(Modifier.width(AppSp.md))
                                Text(c.name, fontWeight = FontWeight.Bold, color = AppColors.ink, modifier = Modifier.weight(1f))
                                if (canDelete) IconButton(onClick = { scope.launch { app.catalogRepo.deleteCategory(c); app.triggerSyncInBackground() } }) {
                                    Icon(Icons.Default.Delete, null, tint = AppColors.danger)
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val tracked = products.filter { it.trackStock && (search.isBlank() || it.name.contains(search, true)) }
                    if (tracked.isEmpty()) EmptyPlaceholder(Icons.Default.Inventory, "Belum ada produk dilacak stoknya", "Aktifkan 'Lacak Stok' saat edit produk")
                    else LazyColumn(contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, bottom = AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        items(tracked, key = { it.id }) { p ->
                            val st = stockMap[p.id]
                            val qty = st?.stockQty ?: 0.0
                            val min = st?.minStock ?: 5.0
                            val isLow = qty <= min
                            CleanCard(Modifier.fillMaxWidth(), onClick = { stockTarget = p }) {
                                Row(Modifier.padding(AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, fontWeight = FontWeight.Bold, color = AppColors.ink)
                                        Text(
                                            if (isLow) "Stok menipis (min ${min.formatQty()})" else "Stok aman",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isLow) AppColors.danger else AppColors.success
                                        )
                                    }
                                    Text("${qty.formatQty()} ${p.unit}", style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = if (isLow) AppColors.danger else AppColors.brand)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProdDlg) ProductEditorDlg(app, editingProd, categories, onDismiss = { showProdDlg = false })
    if (showCatDlg) CategoryEditorDlg(app, editingCat, onDismiss = { showCatDlg = false })
    if (showPresetDlg) SembakoPresetDialog(app, categories, products, onDismiss = { showPresetDlg = false })
    stockTarget?.let { prod -> StockAdjustDlg(app, activeOutletId, prod, stockMap[prod.id], onDismiss = { stockTarget = null }) }
}
