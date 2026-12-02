package com.iyonzkasir.ui.manage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportV2Screen(app: AppContainer, showBack: Boolean = true, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by SessionManager.userState
    val viewingOutlet by SessionManager.viewingOutletIdState
    val outletFilter = remember(viewingOutlet, user) {
        val uo = user?.outletId.orEmpty()
        if (uo.isNotBlank() && uo != "ALL") uo else viewingOutlet.ifBlank { "ALL" }
    }
    val canSeeProfit = SessionManager.can(AppAccess.VIEW_PROFIT_HPP)

    var days by remember { mutableIntStateOf(1) }
    var summary by remember { mutableStateOf(OrderSummaryRow()) }
    var expenseSum by remember { mutableStateOf(0L) }
    var prodProfits by remember { mutableStateOf<List<ProductProfitRow>>(emptyList()) }
    var chart7 by remember { mutableStateOf<List<Pair<String, Long>>>(emptyList()) }
    var exportNotice by remember { mutableStateOf<String?>(null) }

    val range = remember(days) {
        val end = endOfTodayMillis()
        val start = when (days) { 1 -> startOfTodayMillis(); 7 -> daysAgoStartMillis(6); 30 -> daysAgoStartMillis(29); else -> 0L }
        start to end
    }

    LaunchedEffect(outletFilter, range) {
        summary = app.orderRepo.getSummary(outletFilter, range.first, range.second)
        expenseSum = app.expenseRepo.sumInRange(outletFilter, range.first, range.second)
        prodProfits = app.orderRepo.productProfit(outletFilter, range.first, range.second)
        val orders7 = app.orderRepo.paidOrdersInRange(outletFilter, daysAgoStartMillis(6), endOfTodayMillis())
        chart7 = (6 downTo 0).map { d ->
            val s = daysAgoStartMillis(d); val e = s + 86_400_000L - 1L
            s.formatShortDate() to orders7.filter { it.timestamp in s..e }.sumOf { it.total }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val orders = app.orderRepo.paidOrdersInRange(outletFilter, range.first, range.second)
            val sb = StringBuilder("Kode,Tanggal,Cabang,Metode,Total\n")
            orders.forEach { o ->
                val outletSafe = "\"${o.outletName.replace("\"", "\"\"")}\""
                sb.append("${o.receiptCode},${o.timestamp.formatDateTime()},$outletSafe,${o.paymentMethod},${o.total}\n")
            }
            runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(sb.toString().toByteArray()) } }
                .onSuccess { exportNotice = "CSV berhasil disimpan ✅" }.onFailure { exportNotice = "Gagal export: ${it.message}" }
        }
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Laporan Penjualan", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        if (showBack) {
                            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
                        }
                    },
                    actions = { IconButton(onClick = { csvLauncher.launch("laporan-iyonzkasir.csv") }) { Icon(Icons.Default.FileDownload, "Export CSV", tint = AppColors.brand) } }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize().background(AppColors.canvas),
            contentPadding = PaddingValues(AppSp.md),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    items(listOf(1 to "Hari Ini", 7 to "7 Hari", 30 to "30 Hari", 0 to "Semua")) { (d, l) ->
                        CleanFilterPill(label = l, selected = days == d, onClick = { days = d })
                    }
                }
            }
            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("RINGKASAN", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                        Row { Text("Transaksi", Modifier.weight(1f), color = AppColors.inkMuted); Text("${summary.txCount}x", style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.ink) }
                        Row { Text("Omzet Bersih", Modifier.weight(1f), color = AppColors.inkMuted); Text(summary.totalSales.toRupiah(), style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand) }
                        if (canSeeProfit) {
                            Row { Text("Modal (HPP)", Modifier.weight(1f), color = AppColors.inkMuted); Text("-${summary.totalCostHpp.toRupiah()}", style = MaterialTheme.typography.bodyMedium.tabular(), color = AppColors.ink) }
                            Row { Text("Pengeluaran", Modifier.weight(1f), color = AppColors.inkMuted); Text("-${expenseSum.toRupiah()}", style = MaterialTheme.typography.bodyMedium.tabular(), color = AppColors.danger) }
                            HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                            val net = summary.grossProfit - expenseSum
                            Row {
                                Text("UNTUNG BERSIH", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = AppColors.ink)
                                Text(net.toRupiah(), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = if (net >= 0L) AppColors.success else AppColors.danger)
                            }
                        }
                    }
                }
            }
            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg)) {
                        Text("GRAFIK OMZET 7 HARI", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                        Spacer(Modifier.height(AppSp.md))
                        val maxVal = (chart7.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
                        val barColor = AppColors.brand
                        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                            val bw = size.width / (chart7.size * 2f).coerceAtLeast(1f)
                            chart7.forEachIndexed { idx, (_, v) ->
                                val h = (v.toFloat() / maxVal) * (size.height - 8f)
                                drawRoundRect(barColor, Offset(idx * bw * 2f + bw * 0.4f, size.height - h), Size(bw, h), CornerRadius(6f, 6f))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            chart7.forEach { (lbl, _) -> Text(lbl, style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.inkMuted) }
                        }
                    }
                }
            }
            item {
                Text("PERFORMA PRODUK & PAKET", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
            }
            items(prodProfits, key = { it.itemKey }) { p ->
                CleanCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(AppSp.md)) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontWeight = FontWeight.Bold, color = AppColors.ink)
                            Text("${p.totalQty.formatQty()}x terjual • Omzet ${p.totalGrossSales.toRupiah()}", style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.inkMuted)
                        }
                        if (canSeeProfit) {
                            Text(p.profit.toRupiah(), style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = if (p.profit >= 0L) AppColors.success else AppColors.danger)
                        }
                    }
                }
            }
            exportNotice?.let { item { Text(it, color = AppColors.success, fontWeight = FontWeight.SemiBold) } }
        }
    }
}
