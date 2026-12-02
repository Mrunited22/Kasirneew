package com.iyonzkasir.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.OrderEntity
import com.iyonzkasir.data.local.OrderItemEntity
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.hardware.ReceiptFormatter
import com.iyonzkasir.hardware.ThermalPrinter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun KitchenV2Screen(app: AppContainer) {
    val scope = rememberCoroutineScope()
    val user by SessionManager.userState
    val cfg = BusinessConfigState.current
    val labels = cfg.processLabels()
    val viewingOutlet by SessionManager.viewingOutletIdState
    val activeOutlet = remember(viewingOutlet, user) {
        val uo = user?.outletId.orEmpty()
        if (uo.isNotBlank() && uo != "ALL") uo else viewingOutlet.ifBlank { "ALL" }
    }
    val queue by app.orderRepo.observeKitchenQueue(activeOutlet).collectAsState(initial = emptyList())

    var statusFilter by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var recapItems by remember { mutableStateOf<List<Pair<String, Double>>>(emptyList()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(queue) {
        val activeIds = queue.filter {
            it.kitchenStatus == KitchenStatus.WAITING.id || it.kitchenStatus == KitchenStatus.COOKING.id
        }.map { it.id }
        val counts = linkedMapOf<String, Double>()
        activeIds.forEach { oid ->
            app.orderRepo.itemsOf(oid).filter { !it.isBundleComponent }.forEach { item ->
                counts[item.name] = (counts[item.name] ?: 0.0) + item.qty
            }
        }
        recapItems = counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    val filtered = remember(queue, statusFilter) {
        if (statusFilter == null) queue else queue.filter { it.kitchenStatus == statusFilter }
    }

    if (queue.isEmpty()) {
        val icon = if (cfg.processLabelMode == ProcessBoardLabel.LAUNDRY.id) Icons.Default.LocalLaundryService else Icons.Default.SoupKitchen
        EmptyPlaceholder(
            icon,
            "${labels.tabLabel} sedang kosong",
            "Pesanan baru dari Kasir atau Web akan muncul otomatis di sini"
        )
        return
    }

    Column(Modifier.fillMaxSize().background(AppColors.canvas)) {
        // ── Filter Status Pills ──
        val waitCount = queue.count { it.kitchenStatus == KitchenStatus.WAITING.id }
        val progCount = queue.count { it.kitchenStatus == KitchenStatus.COOKING.id }
        val readyCount = queue.count { it.kitchenStatus == KitchenStatus.READY.id }
        LazyRow(
            contentPadding = PaddingValues(horizontal = AppSp.md, vertical = AppSp.sm),
            horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
        ) {
            item { CleanFilterPill("Semua (${queue.size})", statusFilter == null, { statusFilter = null }) }
            item { CleanFilterPill("${labels.waitingLabel} ($waitCount)", statusFilter == KitchenStatus.WAITING.id, { statusFilter = KitchenStatus.WAITING.id }) }
            item { CleanFilterPill("${labels.progressLabel} ($progCount)", statusFilter == KitchenStatus.COOKING.id, { statusFilter = KitchenStatus.COOKING.id }) }
            item { CleanFilterPill("${labels.readyLabel} ($readyCount)", statusFilter == KitchenStatus.READY.id, { statusFilter = KitchenStatus.READY.id }) }
        }

        // ── Rekap Item Sedang Antri ──
        if (recapItems.isNotEmpty()) {
            CleanCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = AppSp.xs),
                containerColor = AppColors.brandSoft,
                borderColor = AppColors.brand.copy(alpha = 0.3f)
            ) {
                Column(Modifier.padding(horizontal = AppSp.md, vertical = AppSp.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("REKAP ANTRI (${recapItems.size} JENIS)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.brandDark)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                        items(recapItems.take(10)) { (name, qty) ->
                            Surface(color = AppColors.card, shape = AppRd.pill, border = BorderStroke(1.dp, AppColors.border)) {
                                Text(
                                    "${qty.formatQty()}x $name",
                                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppColors.ink
                                )
                            }
                        }
                    }
                }
            }
        }

        BoxWithConstraints(Modifier.weight(1f)) {
            val isTablet = maxWidth >= 640.dp
            if (isTablet) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(AppSp.md),
                    horizontalArrangement = Arrangement.spacedBy(AppSp.md),
                    verticalArrangement = Arrangement.spacedBy(AppSp.md)
                ) {
                    items(filtered, key = { it.id }) { order ->
                        KitchenOrderCard(order, app, labels, nowMs, cfg.enableKitchenTicket) { nextStatus ->
                            scope.launch {
                                app.orderRepo.updateKitchenStatus(order.id, nextStatus)
                                app.triggerSyncInBackground()
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(AppSp.md),
                    verticalArrangement = Arrangement.spacedBy(AppSp.md)
                ) {
                    items(filtered, key = { it.id }) { order ->
                        KitchenOrderCard(order, app, labels, nowMs, cfg.enableKitchenTicket) { nextStatus ->
                            scope.launch {
                                app.orderRepo.updateKitchenStatus(order.id, nextStatus)
                                app.triggerSyncInBackground()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KitchenOrderCard(
    order: OrderEntity,
    app: AppContainer,
    labels: ProcessBoardLabel,
    nowMs: Long,
    showTicketPrint: Boolean,
    onAdvance: (KitchenStatus) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember(order.id) { mutableStateOf<List<OrderItemEntity>>(emptyList()) }
    LaunchedEffect(order.id, order.updatedAt) { items = app.orderRepo.itemsOf(order.id) }

    val status = KitchenStatus.fromId(order.kitchenStatus)
    val badgeColor = when (status) {
        KitchenStatus.WAITING -> AppColors.danger
        KitchenStatus.COOKING -> AppColors.warning
        KitchenStatus.READY -> AppColors.success
        else -> AppColors.info
    }
    val statusText = when (status) {
        KitchenStatus.WAITING -> labels.waitingLabel
        KitchenStatus.COOKING -> labels.progressLabel
        KitchenStatus.READY -> labels.readyLabel
        else -> labels.servedLabel
    }

    val waitMin = ((nowMs - order.timestamp) / 60_000L).coerceAtLeast(0L)
    val isLate = waitMin >= 15L && status != KitchenStatus.READY

    CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
        Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(AppRd.xs)) {
                    Text(
                        statusText.uppercase(),
                        Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        color = badgeColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(AppSp.sm))
                Text(
                    buildString {
                        if (order.queueNumber > 0) append("#${order.queueNumber} ")
                        if (order.tableNumber.isNotBlank()) append("• Meja ${order.tableNumber} ")
                        if (BusinessConfigState.current.enableOrderTypes) {
                            append("• ${OrderType.fromId(order.orderType).label}")
                        }
                    }.trim(' ', '•').ifBlank { order.receiptCode },
                    fontWeight = FontWeight.Bold,
                    color = AppColors.ink,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.Schedule, null, Modifier.size(14.dp), tint = if (isLate) AppColors.danger else AppColors.inkMuted)
                Spacer(Modifier.width(3.dp))
                Text(
                    if (waitMin == 0L) "Baru" else "$waitMin mnt",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = if (isLate) FontWeight.Bold else FontWeight.Normal,
                    color = if (isLate) AppColors.danger else AppColors.inkMuted
                )
            }
            if (order.customerName.isNotBlank() || order.outletName.isNotBlank()) {
                Text(
                    "${order.outletName} • ${order.customerName}".trim(' ', '•'),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.inkMuted
                )
            }
            HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            items.forEach { it ->
                if (it.isBundleComponent) {
                    Text("   ↳ ${it.name} x${it.qty.formatQty()}", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                } else {
                    Row {
                        Text("${it.qty.formatQty()}x", Modifier.width(42.dp), style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                        Column(Modifier.weight(1f)) {
                            Text(it.name, fontWeight = FontWeight.SemiBold, color = AppColors.ink)
                            if (it.note.isNotBlank()) Text("Catatan: ${it.note}", style = MaterialTheme.typography.bodySmall, color = AppColors.danger)
                        }
                    }
                }
            }
            if (order.note.isNotBlank()) {
                Text("Note Order: ${order.note}", style = MaterialTheme.typography.bodySmall, color = AppColors.danger, fontWeight = FontWeight.SemiBold)
            }
            val (btnText, next) = when (status) {
                KitchenStatus.WAITING -> labels.actionStart to KitchenStatus.COOKING
                KitchenStatus.COOKING -> labels.actionReady to KitchenStatus.READY
                else -> labels.actionDone to KitchenStatus.SERVED
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                if (showTicketPrint) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val mac = app.prefRepo.getPrinterMac()
                                if (!ThermalPrinter.isConnected() && mac.isNotBlank()) ThermalPrinter.connect(ctx, mac)
                                if (ThermalPrinter.isConnected()) {
                                    ThermalPrinter.send(ReceiptFormatter.buildEscPosKitchenTicket(app.prefRepo, order, items))
                                }
                            }
                        },
                        shape = AppRd.card,
                        border = BorderStroke(1.dp, AppColors.border),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Icon(Icons.Default.Print, null, Modifier.size(18.dp), tint = AppColors.ink)
                    }
                }
                Button(
                    onClick = { onAdvance(next) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = AppRd.card,
                    colors = ButtonDefaults.buttonColors(containerColor = badgeColor)
                ) { Text(btnText, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
