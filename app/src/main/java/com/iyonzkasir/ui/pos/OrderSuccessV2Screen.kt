package com.iyonzkasir.ui.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.OrderEntity
import com.iyonzkasir.data.local.OrderItemEntity
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.hardware.ReceiptFormatter
import com.iyonzkasir.hardware.ThermalPrinter
import kotlinx.coroutines.launch

@Composable
fun OrderSuccessV2Screen(
    app: AppContainer,
    order: OrderEntity,
    onNewTransaction: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg = BusinessConfigState.current
    var items by remember { mutableStateOf<List<OrderItemEntity>>(emptyList()) }
    var previewText by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(order.id) {
        items = app.orderRepo.itemsOf(order.id)
        if (app.prefRepo.isAutoPrint()) {
            val outlet = app.teamRepo.getOutlet(order.outletId)
            val mac = app.prefRepo.getPrinterMac()
            if (!ThermalPrinter.isConnected() && mac.isNotBlank()) ThermalPrinter.connect(ctx, mac)
            if (ThermalPrinter.isConnected()) {
                ThermalPrinter.send(ReceiptFormatter.buildEscPosOrder(app.prefRepo, outlet, order, items))
                if (cfg.enableKitchenTicket) {
                    ThermalPrinter.send(ReceiptFormatter.buildEscPosKitchenTicket(app.prefRepo, order, items))
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(AppColors.canvas).padding(AppSp.xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(AppSp.xl))
        Surface(
            modifier = Modifier.size(88.dp),
            shape = CircleShape,
            color = AppColors.success.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, AppColors.success.copy(alpha = 0.3f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, null, tint = AppColors.success, modifier = Modifier.size(44.dp))
            }
        }
        Spacer(Modifier.height(AppSp.md))
        Text("Transaksi Lunas", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = AppColors.ink)
        Text(order.receiptCode.ifBlank { "#${order.id.take(8)}" }, style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
        if (order.queueNumber > 0) {
            Spacer(Modifier.height(4.dp))
            Text("Antrian #${order.queueNumber}", fontWeight = FontWeight.Bold, color = AppColors.brand)
        }

        Spacer(Modifier.height(AppSp.xl))
        CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
            Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                Row {
                    Text("Total Tagihan", Modifier.weight(1f), color = AppColors.inkMuted)
                    Text(order.total.toRupiah(), style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.ink)
                }
                Row {
                    Text("Dibayar (${PaymentMethod.fromId(order.paymentMethod).label})", Modifier.weight(1f), color = AppColors.inkMuted)
                    Text(order.paidAmount.toRupiah(), style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.ink)
                }
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kembalian", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = AppColors.ink)
                    Text(order.changeAmount.toRupiah(), style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                }
            }
        }

        statusMsg?.let {
            Spacer(Modifier.height(AppSp.sm))
            Text(it, style = MaterialTheme.typography.bodySmall, color = AppColors.brand, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val outlet = app.teamRepo.getOutlet(order.outletId)
                        val mac = app.prefRepo.getPrinterMac()
                        if (!ThermalPrinter.isConnected() && mac.isNotBlank()) ThermalPrinter.connect(ctx, mac)
                        val ok = ThermalPrinter.isConnected() && ThermalPrinter.send(ReceiptFormatter.buildEscPosOrder(app.prefRepo, outlet, order, items))
                        statusMsg = if (ok) "Struk terkirim ke printer" else (ThermalPrinter.lastError ?: "Printer belum tersambung")
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.card, contentColor = AppColors.ink),
                border = BorderStroke(1.dp, AppColors.border),
                shape = AppRd.card,
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Icon(Icons.Default.Print, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Cetak") }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        val outlet = app.teamRepo.getOutlet(order.outletId)
                        previewText = ReceiptFormatter.buildText(app.prefRepo, outlet, order, items)
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.card, contentColor = AppColors.ink),
                border = BorderStroke(1.dp, AppColors.border),
                shape = AppRd.card,
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Icon(Icons.Default.Receipt, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Nota") }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        val outlet = app.teamRepo.getOutlet(order.outletId)
                        ReceiptFormatter.shareReceiptText(ctx, ReceiptFormatter.buildText(app.prefRepo, outlet, order, items))
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.card, contentColor = AppColors.ink),
                border = BorderStroke(1.dp, AppColors.border),
                shape = AppRd.card,
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Icon(Icons.Default.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("WA") }
        }

        if (cfg.enableKitchenTicket) {
            Spacer(Modifier.height(AppSp.sm))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val mac = app.prefRepo.getPrinterMac()
                        if (!ThermalPrinter.isConnected() && mac.isNotBlank()) ThermalPrinter.connect(ctx, mac)
                        val ok = ThermalPrinter.isConnected() && ThermalPrinter.send(ReceiptFormatter.buildEscPosKitchenTicket(app.prefRepo, order, items))
                        statusMsg = if (ok) "Tiket dapur terkirim ke printer" else (ThermalPrinter.lastError ?: "Printer belum tersambung")
                    }
                },
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.card, contentColor = AppColors.ink),
                border = BorderStroke(1.dp, AppColors.border),
                shape = AppRd.card,
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Icon(Icons.Default.Restaurant, null, Modifier.size(16.dp), tint = AppColors.brand)
                Spacer(Modifier.width(6.dp))
                Text("Cetak Tiket ${cfg.processLabels().tabLabel}")
            }
        }

        Spacer(Modifier.height(AppSp.md))
        Button(
            onClick = onNewTransaction,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
            shape = AppRd.card
        ) {
            Text("Transaksi Baru", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
        }
    }

    previewText?.let { txt ->
        AlertDialog(
            onDismissRequest = { previewText = null },
            containerColor = AppColors.card,
            title = { Text("Preview Struk", fontWeight = FontWeight.Bold) },
            text = { Box(Modifier.horizontalScroll(rememberScrollState())) { Text(txt, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = AppColors.ink) } },
            confirmButton = { TextButton(onClick = { previewText = null }) { Text("Tutup", fontWeight = FontWeight.Bold) } }
        )
    }
}
