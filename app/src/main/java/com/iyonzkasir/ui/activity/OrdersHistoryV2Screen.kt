package com.iyonzkasir.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ReceiptLong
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
import kotlinx.coroutines.launch

@Composable
fun OrdersHistoryV2Screen(
    app: AppContainer,
    onResumeOpenBill: (String) -> Unit
) {
    val user by SessionManager.userState
    val viewingOutlet by SessionManager.viewingOutletIdState
    val activeOutlet = remember(viewingOutlet, user) {
        val uo = user?.outletId.orEmpty()
        if (uo.isNotBlank() && uo != "ALL") uo else viewingOutlet.ifBlank { "ALL" }
    }

    var subTab by remember { mutableIntStateOf(0) }
    val openBills by app.orderRepo.observeOpenBills(activeOutlet).collectAsState(initial = emptyList())
    val history by app.orderRepo.observeHistory(activeOutlet).collectAsState(initial = emptyList())
    var selectedOrder by remember { mutableStateOf<OrderEntity?>(null) }

    Column(Modifier.fillMaxSize().background(AppColors.canvas)) {
        Row(Modifier.fillMaxWidth().padding(AppSp.md), horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
            CleanFilterPill(label = "Belum Bayar (${openBills.size})", selected = subTab == 0, onClick = { subTab = 0 })
            CleanFilterPill(label = "Riwayat (${history.size})", selected = subTab == 1, onClick = { subTab = 1 })
        }

        if (subTab == 0) {
            if (openBills.isEmpty()) {
                EmptyPlaceholder(Icons.Default.ReceiptLong, "Belum ada Open Bill", "Pesanan yang ditahan/belum bayar muncul di sini")
            } else {
                LazyColumn(contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, bottom = AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    items(openBills, key = { it.id }) { o ->
                        CleanCard(Modifier.fillMaxWidth(), onClick = { onResumeOpenBill(o.id) }) {
                            Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (o.tableNumber.isNotBlank()) "Meja ${o.tableNumber}" else o.receiptCode, fontWeight = FontWeight.Bold, color = AppColors.ink)
                                    Text("${OrderType.fromId(o.orderType).label} • ${o.customerName}".trim(' ', '•'), style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                                    Text(o.timestamp.formatDateTime(), style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.inkMuted)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(o.total.toRupiah(), style = MaterialTheme.typography.bodyLarge.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Lanjut Bayar ›", style = MaterialTheme.typography.labelSmall, color = AppColors.brand, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (history.isEmpty()) {
                EmptyPlaceholder(Icons.Default.History, "Belum ada transaksi", "Riwayat struk lunas akan muncul di sini")
            } else {
                LazyColumn(contentPadding = PaddingValues(start = AppSp.md, end = AppSp.md, bottom = AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    items(history, key = { it.id }) { o ->
                        CleanCard(Modifier.fillMaxWidth(), onClick = { selectedOrder = o }) {
                            Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(o.receiptCode.ifBlank { "#${o.id.take(8)}" }, fontWeight = FontWeight.Bold, color = AppColors.ink)
                                        if (o.status != OrderStatus.PAID.id) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(color = AppColors.danger.copy(alpha = 0.14f), shape = RoundedCornerShape(AppRd.xs)) {
                                                Text(o.status, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = AppColors.danger, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    Text(
                                        "${PaymentMethod.fromId(o.paymentMethod).label} • ${o.outletName} • ${o.timestamp.formatDateTime()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppColors.inkMuted
                                    )
                                }
                                Text(
                                    o.total.toRupiah(),
                                    style = MaterialTheme.typography.bodyLarge.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (o.status == OrderStatus.PAID.id) AppColors.ink else AppColors.inkMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedOrder?.let { order ->
        OrderDetailModal(app, order, onDismiss = { selectedOrder = null })
    }
}

@Composable
private fun OrderDetailModal(app: AppContainer, order: OrderEntity, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<OrderItemEntity>>(emptyList()) }
    var voidPrompt by remember { mutableStateOf<Boolean?>(null) }
    var reason by remember { mutableStateOf("") }
    var printInfo by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(order.id) { items = app.orderRepo.itemsOf(order.id) }
    val canVoid = SessionManager.can(AppAccess.VOID_REFUND) && order.status == OrderStatus.PAID.id

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = { Text(order.receiptCode.ifBlank { "Detail Order" }, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${order.outletName} • ${order.timestamp.formatDateTime()}", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                if (order.voidReason.isNotBlank()) Text("${order.status}: ${order.voidReason} (${order.voidBy})", color = AppColors.danger, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                items.forEach { it ->
                    if (it.isBundleComponent) Text("  - ${it.name} x${it.qty.formatQty()}", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                    else Row {
                        Text("${it.qty.formatQty()}x ${it.name}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = AppColors.ink)
                        Text(it.lineTotal.toRupiah(), style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.ink)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                Row {
                    Text("TOTAL", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = AppColors.ink)
                    Text(order.total.toRupiah(), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                }
                printInfo?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = AppColors.brand) }

                Row(horizontalArrangement = Arrangement.spacedBy(AppSp.xs), modifier = Modifier.padding(top = AppSp.sm)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val outlet = app.teamRepo.getOutlet(order.outletId)
                                val mac = app.prefRepo.getPrinterMac()
                                if (!ThermalPrinter.isConnected() && mac.isNotBlank()) ThermalPrinter.connect(ctx, mac)
                                val ok = ThermalPrinter.isConnected() && ThermalPrinter.send(ReceiptFormatter.buildEscPosOrder(app.prefRepo, outlet, order, items))
                                printInfo = if (ok) "Struk terkirim ke printer" else (ThermalPrinter.lastError ?: "Printer belum tersambung")
                            }
                        },
                        border = BorderStroke(1.dp, AppColors.border),
                        shape = AppRd.card,
                        modifier = Modifier.weight(1f)
                    ) { Text("Cetak", color = AppColors.ink) }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val outlet = app.teamRepo.getOutlet(order.outletId)
                                ReceiptFormatter.shareReceiptText(ctx, ReceiptFormatter.buildText(app.prefRepo, outlet, order, items))
                            }
                        },
                        border = BorderStroke(1.dp, AppColors.border),
                        shape = AppRd.card,
                        modifier = Modifier.weight(1f)
                    ) { Text("Kirim WA", color = AppColors.ink) }
                }
                if (canVoid) {
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                        OutlinedButton(
                            onClick = { voidPrompt = false },
                            shape = AppRd.card,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.danger)
                        ) { Text("Void") }
                        OutlinedButton(
                            onClick = { voidPrompt = true },
                            shape = AppRd.card,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.warning)
                        ) { Text("Refund") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", fontWeight = FontWeight.Bold) } }
    )

    voidPrompt?.let { isRefund ->
        AlertDialog(
            onDismissRequest = { voidPrompt = null },
            containerColor = AppColors.card,
            title = { Text(if (isRefund) "Alasan Refund" else "Alasan Batalkan (Void)", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(reason, { reason = it }, label = { Text("Alasan wajib diisi") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(enabled = reason.isNotBlank(), onClick = {
                    scope.launch {
                        app.orderRepo.voidOrRefund(order.id, isRefund, reason.trim())
                        app.triggerSyncInBackground()
                        voidPrompt = null; onDismiss()
                    }
                }) { Text("Konfirmasi", color = AppColors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { voidPrompt = null }) { Text("Batal") } }
        )
    }
}
