package com.iyonzkasir.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.iyonzkasir.data.local.OrderSummaryRow
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch

@Composable
fun HomeV2Screen(
    app: AppContainer,
    onOpenPos: () -> Unit,
    onOpenKitchen: () -> Unit,
    onOpenExpense: () -> Unit,
    onOpenKasbon: () -> Unit,
    onOpenWebOrders: () -> Unit,
    onOpenReport: () -> Unit,
    onSwitchUser: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by SessionManager.userState
    val viewingOutlet by SessionManager.viewingOutletIdState
    val isSyncing by app.isSyncing.collectAsState()

    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val activeFilterOutlet = remember(viewingOutlet, user) {
        val uOutlet = user?.outletId.orEmpty()
        if (uOutlet.isNotBlank() && uOutlet != "ALL") uOutlet else viewingOutlet.ifBlank { "ALL" }
    }

    val startToday = remember { startOfTodayMillis() }
    val endToday = remember { endOfTodayMillis() }
    val summary by app.orderRepo.observeSummary(activeFilterOutlet, startToday, endToday).collectAsState(initial = OrderSummaryRow())
    val todayExpense by app.expenseRepo.observeSumInRange(activeFilterOutlet, startToday, endToday).collectAsState(initial = 0L)
    val outletPerf by app.orderRepo.observeOutletPerf(startToday, endToday).collectAsState(initial = emptyList())
    val pendingWeb by app.orderRepo.observePendingWebCount(activeFilterOutlet).collectAsState(initial = 0)
    val canSeeProfit = SessionManager.can(AppAccess.VIEW_PROFIT_HPP)
    val netProfit = summary.grossProfit - todayExpense

    Box(Modifier.fillMaxSize().background(AppColors.canvas)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = AppSp.lg, end = AppSp.lg, top = AppSp.lg, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            // ── Header Minimalis ──
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            user?.name ?: "Pengguna",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            buildString {
                                append(user?.jobTitle ?: "Kasir")
                                val outletName = outlets.firstOrNull { it.id == activeFilterOutlet }?.name
                                if (activeFilterOutlet == "ALL" && outlets.size > 1) append(" • Semua Cabang")
                                else if (!outletName.isNullOrBlank()) append(" • $outletName")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = { scope.launch { app.syncNow() } },
                        enabled = !isSyncing,
                        shape = AppRd.card,
                        color = AppColors.card,
                        border = BorderStroke(1.dp, AppColors.border),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSyncing) CircularProgressIndicator(Modifier.size(18.dp), color = AppColors.brand, strokeWidth = 2.dp)
                            else Icon(Icons.Default.CloudSync, "Sinkronkan", tint = AppColors.ink, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(AppSp.sm))
                    Surface(
                        onClick = onSwitchUser,
                        shape = AppRd.card,
                        color = AppColors.card,
                        border = BorderStroke(1.dp, AppColors.border),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.SwitchAccount, "Ganti Akun", tint = AppColors.ink, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // ── Filter Cabang (khusus multi-cabang) ──
            if ((user?.outletId == "ALL" || user?.isOwner == true) && outlets.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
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

            // ── Kartu Ringkasan Hari Ini ──
            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "OMZET HARI INI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.inkMuted,
                                modifier = Modifier.weight(1f)
                            )
                            if (SessionManager.can(AppAccess.REPORT)) {
                                Text(
                                    "Laporan ›",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppColors.brand,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable(onClick = onOpenReport)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            summary.totalSales.toRupiah(),
                            style = MaterialTheme.typography.headlineMedium.tabular(),
                            fontWeight = FontWeight.Bold,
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

            // ── Notifikasi Pesanan Web ──
            if (pendingWeb > 0 && SessionManager.can(AppAccess.WEB_ORDERS)) {
                item {
                    CleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = AppColors.brandSoft,
                        borderColor = AppColors.brand.copy(alpha = 0.4f),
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

            // ── Akses Cepat ──
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    Text(
                        "AKSES CEPAT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.inkMuted
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        if (SessionManager.can(AppAccess.EXPENSE)) {
                            QuickActionTile("Belanja", Icons.Default.Payments, Modifier.weight(1f), onOpenExpense)
                        }
                        if (SessionManager.can(AppAccess.KITCHEN)) {
                            QuickActionTile("Dapur", Icons.Default.SoupKitchen, Modifier.weight(1f), onOpenKitchen)
                        }
                        if (SessionManager.can(AppAccess.KASBON)) {
                            QuickActionTile("Kasbon", Icons.Default.AccountBalanceWallet, Modifier.weight(1f), onOpenKasbon)
                        }
                        if (SessionManager.can(AppAccess.WEB_ORDERS)) {
                            QuickActionTile("Web QR", Icons.Default.QrCode2, Modifier.weight(1f), onOpenWebOrders)
                        }
                    }
                }
            }

            // ── Performa Cabang ──
            if (activeFilterOutlet == "ALL" && outletPerf.size > 1) {
                item {
                    CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                        Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                            Text(
                                "PERFORMA CABANG HARI INI",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.inkMuted
                            )
                            outletPerf.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        row.outletName.ifBlank { "Cabang" },
                                        Modifier.weight(1f),
                                        fontWeight = FontWeight.Medium,
                                        color = AppColors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${row.txCount}x  ",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = AppColors.inkMuted
                                    )
                                    Text(
                                        row.totalSales.toRupiah(),
                                        style = MaterialTheme.typography.bodyMedium.tabular(),
                                        fontWeight = FontWeight.Bold,
                                        color = AppColors.ink
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Primary Bottom CTA ──
        if (SessionManager.can(AppAccess.POS)) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                color = AppColors.canvas.copy(alpha = 0.94f)
            ) {
                Button(
                    onClick = onOpenPos,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.lg, vertical = AppSp.md).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                    shape = AppRd.card
                ) {
                    Icon(Icons.Default.PointOfSale, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(AppSp.sm))
                    Text("Mulai Transaksi", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                }
            }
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
private fun QuickActionTile(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    CleanCard(modifier = modifier, shape = AppRd.card, onClick = onClick) {
        Column(
            Modifier.padding(vertical = AppSp.md, horizontal = AppSp.xs).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(38.dp).background(AppColors.cardAlt, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = AppColors.ink, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = AppColors.ink, maxLines = 1)
        }
    }
}
