package com.iyonzkasir.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch

private data class ResolvedQuickTile(
    val action: HomeQuickAction,
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val badge: String? = null,
    val onClick: () -> Unit
)

@Composable
fun HomeV2Screen(
    app: AppContainer,
    onOpenPos: () -> Unit,
    onOpenKitchen: () -> Unit,
    onOpenOpenBills: () -> Unit = {},
    onOpenExpense: () -> Unit,
    onOpenKasbon: () -> Unit,
    onOpenWebOrders: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenStock: () -> Unit = {},
    onOpenShift: () -> Unit = {},
    onOpenNoteImport: () -> Unit = {},
    onSwitchUser: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by SessionManager.userState
    val cfg = BusinessConfigState.current
    val viewingOutlet by SessionManager.viewingOutletIdState
    val isSyncing by app.isSyncing.collectAsState()

    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val activeFilterOutlet = remember(viewingOutlet, user) {
        val uOutlet = user?.outletId.orEmpty()
        if (uOutlet.isNotBlank() && uOutlet != "ALL") uOutlet else viewingOutlet.ifBlank { "ALL" }
    }
    val txOutletId = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())
    val activeOutletName = remember(outlets, activeFilterOutlet) {
        if (activeFilterOutlet == "ALL" && outlets.size > 1) "Semua Cabang"
        else outlets.firstOrNull { it.id == activeFilterOutlet }?.name ?: outlets.firstOrNull()?.name ?: "Toko Utama"
    }

    val startToday = remember { startOfTodayMillis() }
    val endToday = remember { endOfTodayMillis() }
    val summary by app.orderRepo.observeSummary(activeFilterOutlet, startToday, endToday).collectAsState(initial = OrderSummaryRow())
    val todayExpense by app.expenseRepo.observeSumInRange(activeFilterOutlet, startToday, endToday).collectAsState(initial = 0L)
    val outletPerf by app.orderRepo.observeOutletPerf(startToday, endToday).collectAsState(initial = emptyList())
    val pendingWeb by app.orderRepo.observePendingWebCount(activeFilterOutlet).collectAsState(initial = 0)
    val openBills by app.orderRepo.observeOpenBills(activeFilterOutlet).collectAsState(initial = emptyList())
    val processQueue by app.orderRepo.observeKitchenQueue(activeFilterOutlet).collectAsState(initial = emptyList())
    val activeShift by app.shiftRepo.observeActive(txOutletId).collectAsState(initial = null)
    val tables by app.teamRepo.observeTables(txOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())
    val products by app.catalogRepo.products.collectAsState(initial = emptyList())
    val outletStocks by app.stockRepo.observeOutletStocks(txOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())
    val debtors by app.crmRepo.debtors.collectAsState(initial = emptyList())
    val totalDebt by app.crmRepo.totalDebt.collectAsState(initial = 0L)

    var topItems by remember { mutableStateOf<List<TopProductRow>>(emptyList()) }
    LaunchedEffect(activeFilterOutlet, summary.txCount) {
        topItems = app.orderRepo.topProducts(activeFilterOutlet, startToday, endToday, 5)
    }

    val lowStockList = remember(products, outletStocks) {
        val stockMap = outletStocks.associateBy { it.productId }
        products.filter { it.trackStock && it.available }.mapNotNull { p ->
            val st = stockMap[p.id]
            val qty = st?.stockQty ?: 0.0
            val min = st?.minStock ?: 5.0
            if (qty <= min) Triple(p, qty, min) else null
        }
    }

    val canSeeProfit = SessionManager.can(AppAccess.VIEW_PROFIT_HPP)
    val netProfit = summary.grossProfit - todayExpense
    val processLabels = cfg.processLabels()

    var homeTab by remember { mutableIntStateOf(0) }
    var showCustomize by remember { mutableStateOf(false) }

    val availableTiles = remember(cfg, user, openBills.size, processQueue.size, pendingWeb, lowStockList.size) {
        buildList {
            if (cfg.enableTables && SessionManager.can(AppAccess.POS)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.TABLES, "Meja", Icons.Default.TableRestaurant,
                        SquircleColors.blue, openBills.count { it.tableNumber.isNotBlank() }.takeIf { it > 0 }?.toString(),
                        onOpenOpenBills
                    )
                )
            }
            if (cfg.enableProcessBoard && SessionManager.can(AppAccess.KITCHEN)) {
                val pIcon = if (cfg.processLabelMode == ProcessBoardLabel.LAUNDRY.id) Icons.Default.LocalLaundryService else Icons.Default.SoupKitchen
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.PROCESS, processLabels.tabLabel, pIcon,
                        SquircleColors.coral, processQueue.size.takeIf { it > 0 }?.toString(),
                        onOpenKitchen
                    )
                )
            }
            if (SessionManager.can(AppAccess.EXPENSE)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.EXPENSE, "Belanja", Icons.Default.Payments,
                        SquircleColors.emerald, null, onOpenExpense
                    )
                )
            }
            if (SessionManager.can(AppAccess.WEB_ORDERS)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.WEB_QR, "Web QR", Icons.Default.QrCode2,
                        SquircleColors.indigo, pendingWeb.takeIf { it > 0 }?.toString(), onOpenWebOrders
                    )
                )
            }
            if ((cfg.enableKasbon || cfg.enableMembersPoints) && SessionManager.can(AppAccess.KASBON)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.KASBON, "Kasbon", Icons.Default.AccountBalanceWallet,
                        SquircleColors.gold, null, onOpenKasbon
                    )
                )
            }
            if (SessionManager.can(AppAccess.STOCK)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.STOCK, "Stok", Icons.Default.Inventory,
                        SquircleColors.teal, lowStockList.size.takeIf { it > 0 }?.toString(), onOpenStock
                    )
                )
            }
            if (cfg.enableShift && SessionManager.can(AppAccess.SHIFT)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.SHIFT, "Shift", Icons.Default.Schedule,
                        SquircleColors.plum, null, onOpenShift
                    )
                )
            }
            if (cfg.enableAiImport && SessionManager.can(AppAccess.MENU_MGMT)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.NOTE_AI, "Nota AI", Icons.Default.DocumentScanner,
                        SquircleColors.amber, null, onOpenNoteImport
                    )
                )
            }
            if (cfg.enableBarcodePos && SessionManager.can(AppAccess.POS)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.SCAN, "Kasir Scan", Icons.Default.QrCodeScanner,
                        SquircleColors.blue, null, onOpenPos
                    )
                )
            }
            if (SessionManager.can(AppAccess.REPORT)) {
                add(
                    ResolvedQuickTile(
                        HomeQuickAction.REPORT, "Laporan", Icons.Default.BarChart,
                        SquircleColors.indigo, null, onOpenReport
                    )
                )
            }
        }
    }

    val pinnedTiles = remember(availableTiles, cfg.homeQuickActions) {
        val byId = availableTiles.associateBy { it.action.id }
        val chosen = cfg.homeQuickActions.mapNotNull { byId[it] }
        if (chosen.isNotEmpty()) chosen.take(6) else availableTiles.take(6)
    }

    val showAnalyticsTab = cfg.showHomeTopItems || (cfg.showHomeBranchPerf && outlets.size > 1)
    LaunchedEffect(showAnalyticsTab) {
        if (!showAnalyticsTab) homeTab = 0
    }

    Box(Modifier.fillMaxSize().background(AppColors.canvas)) {
        // Latar header atas bertekstur halus (Pusaka-style)
        TexturedHeaderBackground(
            mode = cfg.modeEnum(),
            modifier = Modifier.height(210.dp).align(Alignment.TopCenter)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            // ── Header Pill Profil + Tombol Bulat Kanan ──
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = AppSp.lg, end = AppSp.lg, top = AppSp.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSp.sm)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = AppRd.pill,
                        color = AppColors.card,
                        border = BorderStroke(1.dp, AppColors.border),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                color = AppColors.brandSoft
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Person, null, tint = AppColors.brand, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.width(AppSp.sm))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    user?.name ?: "Pengguna",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AppColors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${user?.jobTitle ?: "Kasir"} • $activeOutletName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HeaderCircleBtn(
                        icon = Icons.Default.DashboardCustomize,
                        desc = "Atur Beranda",
                        tint = AppColors.brand,
                        onClick = { showCustomize = true }
                    )
                    Surface(
                        onClick = { scope.launch { app.syncNow() } },
                        enabled = !isSyncing,
                        shape = CircleShape,
                        color = AppColors.card,
                        border = BorderStroke(1.dp, AppColors.border),
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSyncing) CircularProgressIndicator(Modifier.size(16.dp), color = AppColors.brand, strokeWidth = 2.dp)
                            else Icon(Icons.Default.CloudSync, "Sync", tint = AppColors.ink, modifier = Modifier.size(19.dp))
                        }
                    }
                    HeaderCircleBtn(
                        icon = Icons.Default.SwitchAccount,
                        desc = "Ganti Akun",
                        tint = AppColors.ink,
                        onClick = onSwitchUser
                    )
                }
            }

            // ── Filter Cabang (Multi-Outlet) ──
            if ((user?.outletId == "ALL" || user?.isOwner == true) && outlets.size > 1) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppSp.lg),
                        horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
                    ) {
                        item {
                            CleanFilterPill(
                                label = "Semua (${outlets.size})",
                                selected = activeFilterOutlet == "ALL",
                                onClick = { SessionManager.setViewingOutlet(ctx, "ALL") }
                            )
                        }
                        items(outlets, key = { it.id }) { o ->
                            CleanFilterPill(
                                label = o.name,
                                selected = activeFilterOutlet == o.id,
                                onClick = { SessionManager.setViewingOutlet(ctx, o.id) }
                            )
                        }
                    }
                }
            }

            // ── Banner Order Web Masuk ──
            if (pendingWeb > 0 && SessionManager.can(AppAccess.WEB_ORDERS)) {
                item {
                    CleanCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                        containerColor = AppColors.brandSoft,
                        borderColor = AppColors.brand.copy(alpha = 0.45f),
                        shadowElevation = 2.dp,
                        onClick = onOpenWebOrders
                    ) {
                        Row(Modifier.padding(AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, null, tint = AppColors.brand, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(AppSp.sm))
                            Text(
                                "$pendingWeb pesanan online baru menunggu konfirmasi",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.brandDark,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ChevronRight, null, tint = AppColors.brand)
                        }
                    }
                }
            }

            // ── Hero Card Omzet Bertekstur ──
            if (cfg.showHomeOmzet) {
                item {
                    TexturedHeroCard(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                        accentColor = AppColors.brand
                    ) {
                        Column(Modifier.padding(AppSp.lg)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = AppColors.brandSoft,
                                    shape = AppRd.pill
                                ) {
                                    Text(
                                        "${cfg.modeEnum().emoji} ${cfg.modeEnum().shortLabel}",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.brandDark
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                if (SessionManager.can(AppAccess.REPORT)) {
                                    Text(
                                        "Laporan ›",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AppColors.brand,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable(onClick = onOpenReport)
                                    )
                                }
                            }
                            Spacer(Modifier.height(AppSp.md))
                            Text(
                                "OMZET HARI INI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.inkMuted
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                summary.totalSales.toRupiah(),
                                style = MaterialTheme.typography.headlineMedium.tabular(),
                                fontWeight = FontWeight.ExtraBold,
                                color = AppColors.ink
                            )
                            Spacer(Modifier.height(AppSp.md))
                            HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                            Spacer(Modifier.height(AppSp.md))
                            Row(Modifier.fillMaxWidth()) {
                                HomeMetricCell("Transaksi", "${summary.txCount}x", AppColors.ink, Modifier.weight(1f))
                                if (canSeeProfit) {
                                    HomeMetricCell("Belanja", todayExpense.toRupiah(), AppColors.danger, Modifier.weight(1f))
                                    HomeMetricCell(
                                        "Untung Bersih",
                                        netProfit.toRupiah(),
                                        if (netProfit >= 0L) AppColors.success else AppColors.danger,
                                        Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Strip Salam & CTA Cepat (Pusaka-style) ──
            item {
                TexturedStripCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                    accentColor = AppColors.brand
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Hi, ${user?.name ?: "Kasir"}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val canShift = cfg.enableShift && SessionManager.can(AppAccess.SHIFT)
                        val shiftText = when {
                            !canShift -> "Siap melayani transaksi"
                            activeShift == null -> "Shift belum dibuka • Buka Shift ›"
                            activeShift!!.staffId != (user?.id ?: "") -> "Shift ${activeShift!!.staffName} masih aktif • Serah Terima ›"
                            else -> "Shift aktif sejak ${activeShift!!.openedAt.formatTime()}"
                        }
                        val shiftColor = if (canShift && (activeShift == null || activeShift!!.staffId != (user?.id ?: ""))) AppColors.brand else AppColors.inkMuted
                        Text(
                            shiftText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (shiftColor == AppColors.brand) FontWeight.SemiBold else FontWeight.Normal,
                            color = shiftColor,
                            modifier = if (canShift) Modifier.clickable(onClick = onOpenShift) else Modifier
                        )
                    }
                    if (SessionManager.can(AppAccess.POS)) {
                        Button(
                            onClick = onOpenPos,
                            shape = AppRd.pill,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.PointOfSale, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kasir", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // ── Segmented Pill Switcher ──
            if (showAnalyticsTab) {
                item {
                    SegmentedPillTabs(
                        items = listOf(
                            "Menu & Kondisi" to Icons.Default.Apps,
                            "Terlaris & Cabang" to Icons.Default.TrendingUp
                        ),
                        selectedIndex = homeTab,
                        onSelect = { homeTab = it },
                        modifier = Modifier.padding(horizontal = AppSp.lg)
                    )
                }
            }

            if (homeTab == 0) {
                // ── Kartu Status Operasional (Meja & Board Proses) ──
                val showTablesCard = cfg.showHomeOpsStatus && cfg.enableTables && SessionManager.can(AppAccess.POS)
                val showProcessCard = cfg.showHomeOpsStatus && cfg.enableProcessBoard && SessionManager.can(AppAccess.KITCHEN)
                if (showTablesCard || showProcessCard) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                            horizontalArrangement = Arrangement.spacedBy(AppSp.md)
                        ) {
                            if (showTablesCard) {
                                val occupied = openBills.count { it.tableNumber.isNotBlank() }
                                val totalTbl = tables.size.coerceAtLeast(occupied)
                                val openBillSum = openBills.sumOf { it.total }
                                CleanCard(
                                    modifier = Modifier.weight(1f),
                                    shape = AppRd.cardLg,
                                    shadowElevation = 1.dp,
                                    onClick = onOpenOpenBills
                                ) {
                                    Column(Modifier.padding(AppSp.md)) {
                                        Text("MEJA / BILL", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SquircleColors.blue)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            if (totalTbl > 0) "$occupied/$totalTbl Meja Terisi" else "${openBills.size} Open Bill",
                                            style = MaterialTheme.typography.titleSmall.tabular(),
                                            fontWeight = FontWeight.Bold,
                                            color = AppColors.ink
                                        )
                                        Text(
                                            openBillSum.toRupiah(),
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            color = AppColors.inkMuted
                                        )
                                    }
                                }
                            }
                            if (showProcessCard) {
                                val readyCnt = processQueue.count { it.kitchenStatus == KitchenStatus.READY.id }
                                val waitCnt = processQueue.size - readyCnt
                                CleanCard(
                                    modifier = Modifier.weight(1f),
                                    shape = AppRd.cardLg,
                                    shadowElevation = 1.dp,
                                    onClick = onOpenKitchen
                                ) {
                                    Column(Modifier.padding(AppSp.md)) {
                                        Text(processLabels.tabLabel.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = SquircleColors.coral)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "$waitCnt ${processLabels.progressLabel}",
                                            style = MaterialTheme.typography.titleSmall.tabular(),
                                            fontWeight = FontWeight.Bold,
                                            color = AppColors.ink
                                        )
                                        Text(
                                            "$readyCnt ${processLabels.readyLabel}",
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            color = if (readyCnt > 0) AppColors.success else AppColors.inkMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Grid Ikon Squircle 3 Kolom (Pusaka-style) ──
                if (pinnedTiles.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg, vertical = AppSp.xs),
                            verticalArrangement = Arrangement.spacedBy(AppSp.lg)
                        ) {
                            pinnedTiles.chunked(3).forEach { rowTiles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AppSp.md)
                                ) {
                                    rowTiles.forEach { t ->
                                        SquircleMenuTile(
                                            label = t.label,
                                            icon = t.icon,
                                            tileColor = t.color,
                                            badgeText = t.badge,
                                            onClick = t.onClick,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowTiles.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Alert Stok Menipis ──
                if (cfg.showHomeLowStock && SessionManager.can(AppAccess.STOCK) && lowStockList.isNotEmpty()) {
                    item {
                        CleanCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                            shape = AppRd.cardLg,
                            shadowElevation = 1.dp,
                            onClick = onOpenStock
                        ) {
                            Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.WarningAmber, null, tint = AppColors.danger, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "STOK MENIPIS (${lowStockList.size} BARANG)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.danger,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("Kelola ›", style = MaterialTheme.typography.labelSmall, color = AppColors.brand, fontWeight = FontWeight.Bold)
                                }
                                lowStockList.take(4).forEach { (prod, qty, _) ->
                                    Row(Modifier.fillMaxWidth()) {
                                        Text("• ${prod.name}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = AppColors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "Sisa ${qty.formatQty()} ${prod.unit}",
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            fontWeight = FontWeight.Bold,
                                            color = AppColors.danger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Alert Kasbon Belum Lunas ──
                if (cfg.showHomeKasbonAlert && cfg.enableKasbon && SessionManager.can(AppAccess.KASBON) && totalDebt > 0L) {
                    item {
                        CleanCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                            shape = AppRd.cardLg,
                            shadowElevation = 1.dp,
                            onClick = onOpenKasbon
                        ) {
                            Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = SquircleColors.gold.copy(alpha = 0.16f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.AccountBalanceWallet, null, tint = SquircleColors.gold)
                                    }
                                }
                                Spacer(Modifier.width(AppSp.md))
                                Column(Modifier.weight(1f)) {
                                    Text("KASBON BELUM LUNAS (${debtors.size} ORANG)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                                    Text(totalDebt.toRupiah(), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.danger)
                                }
                                Icon(Icons.Default.ChevronRight, null, tint = AppColors.inkMuted)
                            }
                        }
                    }
                }
            } else {
                // ── Tab Analitik: Terlaris Hari Ini & Performa Cabang ──
                if (cfg.showHomeTopItems) {
                    item {
                        CleanCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                            shape = AppRd.cardLg,
                            shadowElevation = 1.dp
                        ) {
                            Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("TERLARIS HARI INI", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted, modifier = Modifier.weight(1f))
                                    if (SessionManager.can(AppAccess.REPORT)) {
                                        Text("Semua ›", style = MaterialTheme.typography.labelSmall, color = AppColors.brand, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onOpenReport))
                                    }
                                }
                                if (topItems.isEmpty()) {
                                    Text("Belum ada transaksi lunas hari ini", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                                } else {
                                    topItems.forEachIndexed { idx, row ->
                                        if (idx > 0) HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${idx + 1}.", Modifier.width(24.dp), style = MaterialTheme.typography.bodySmall.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                                            Column(Modifier.weight(1f)) {
                                                Text(row.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = AppColors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(row.totalGrossSales.toRupiah(), style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.inkMuted)
                                            }
                                            Text("${row.totalQty.formatQty()} terjual", style = MaterialTheme.typography.bodySmall.tabular(), fontWeight = FontWeight.Bold, color = AppColors.ink)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (cfg.showHomeBranchPerf && outlets.size > 1) {
                    item {
                        CleanCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg),
                            shape = AppRd.cardLg,
                            shadowElevation = 1.dp
                        ) {
                            Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                                Text("PERFORMA CABANG HARI INI", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                                if (outletPerf.isEmpty()) {
                                    Text("Belum ada penjualan hari ini", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                                } else {
                                    outletPerf.forEachIndexed { idx, row ->
                                        if (idx > 0) HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(row.outletName.ifBlank { "Cabang" }, Modifier.weight(1f), fontWeight = FontWeight.Medium, color = AppColors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${row.txCount}x  ", style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.inkMuted)
                                            Text(row.totalSales.toRupiah(), style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.ink)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomize) {
        HomeCustomizeDialog(
            cfg = cfg,
            availableActions = availableTiles.map { it.action to it.label },
            onSave = { updated ->
                scope.launch { app.saveAndSyncBusinessConfig(updated) }
                showCustomize = false
            },
            onDismiss = { showCustomize = false }
        )
    }
}

@Composable
private fun HeaderCircleBtn(icon: ImageVector, desc: String, tint: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = AppColors.card,
        border = BorderStroke(1.dp, AppColors.border),
        shadowElevation = 2.dp,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, desc, tint = tint, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun HomeMetricCell(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = AppColors.inkMuted)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeCustomizeDialog(
    cfg: BusinessConfig,
    availableActions: List<Pair<HomeQuickAction, String>>,
    onSave: (BusinessConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var showOmzet by remember { mutableStateOf(cfg.showHomeOmzet) }
    var showOps by remember { mutableStateOf(cfg.showHomeOpsStatus) }
    var showLowStock by remember { mutableStateOf(cfg.showHomeLowStock) }
    var showKasbon by remember { mutableStateOf(cfg.showHomeKasbonAlert) }
    var showTop by remember { mutableStateOf(cfg.showHomeTopItems) }
    var showBranch by remember { mutableStateOf(cfg.showHomeBranchPerf) }
    var pickedActions by remember { mutableStateOf(cfg.homeQuickActions) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = { Text("Atur Tampilan Beranda", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("KARTU YANG TAMPIL", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                CustomizeCheckRow("Ringkasan Omzet & Untung", showOmzet) { showOmzet = it }
                CustomizeCheckRow("Kondisi Meja & Dapur/Proses", showOps) { showOps = it }
                CustomizeCheckRow("Peringatan Stok Menipis", showLowStock) { showLowStock = it }
                CustomizeCheckRow("Alert Kasbon Belum Lunas", showKasbon) { showKasbon = it }
                CustomizeCheckRow("Terlaris Hari Ini", showTop) { showTop = it }
                CustomizeCheckRow("Performa Cabang", showBranch) { showBranch = it }

                Spacer(Modifier.height(AppSp.sm))
                Text("IKON AKSES CEPAT (Maks 6)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                availableActions.forEach { (act, lbl) ->
                    val checked = act.id in pickedActions
                    CustomizeCheckRow(lbl, checked) { on ->
                        pickedActions = if (on) {
                            if (pickedActions.size < 6) (pickedActions + act.id).distinct() else pickedActions
                        } else {
                            pickedActions - act.id
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    cfg.copy(
                        showHomeOmzet = showOmzet,
                        showHomeOpsStatus = showOps,
                        showHomeLowStock = showLowStock,
                        showHomeKasbonAlert = showKasbon,
                        showHomeTopItems = showTop,
                        showHomeBranchPerf = showBranch,
                        homeQuickActions = pickedActions
                    )
                )
            }) { Text("Simpan", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun CustomizeCheckRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onToggle(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onToggle)
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppColors.ink)
    }
}
