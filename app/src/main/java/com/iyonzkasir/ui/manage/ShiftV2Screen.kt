package com.iyonzkasir.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.ShiftEntity
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.hardware.ReceiptFormatter
import com.iyonzkasir.hardware.ThermalPrinter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftV2Screen(app: AppContainer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val outletId = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())
    val outletName = outlets.firstOrNull { it.id == outletId }?.name ?: ""
    val activeShift by app.shiftRepo.observeActive(outletId).collectAsState(initial = null)
    val history by app.shiftRepo.observeAll(outletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())

    var showOpen by remember { mutableStateOf(false) }
    var showClose by remember { mutableStateOf(false) }
    var lastClosed by remember { mutableStateOf<ShiftEntity?>(null) }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Shift Kasir ($outletName)", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(AppColors.canvas).padding(AppSp.md), verticalArrangement = Arrangement.spacedBy(AppSp.md)) {
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AppRd.cardLg,
                containerColor = if (activeShift != null) AppColors.brandSoft else AppColors.card,
                borderColor = if (activeShift != null) AppColors.brand.copy(alpha = 0.35f) else AppColors.border
            ) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    if (activeShift == null) {
                        Text("Shift Belum Dibuka", fontWeight = FontWeight.Bold, color = AppColors.ink)
                        Text("Buka shift untuk mencatat modal awal uang laci", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                        Button(onClick = { showOpen = true }, shape = AppRd.card, colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Buka Shift", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("Shift Aktif — ${activeShift!!.staffName}", fontWeight = FontWeight.Bold, color = AppColors.ink)
                        Text("Modal Awal: ${activeShift!!.openingCash.toRupiah()} • ${activeShift!!.openedAt.formatDateTime()}", style = MaterialTheme.typography.bodySmall.tabular(), color = AppColors.inkMuted)
                        Button(onClick = { showClose = true }, shape = AppRd.card, colors = ButtonDefaults.buttonColors(containerColor = AppColors.danger), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Tutup Shift & Hitung Kas", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Text("RIWAYAT SHIFT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                items(history, key = { it.id }) { s ->
                    CleanCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(AppSp.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row {
                                Text("${s.staffName} • ${s.status}", fontWeight = FontWeight.Bold, color = AppColors.ink, modifier = Modifier.weight(1f))
                                Text(s.totalSales.toRupiah(), style = MaterialTheme.typography.bodyMedium.tabular(), color = AppColors.brand, fontWeight = FontWeight.Bold)
                            }
                            Text("Tunai: ${s.cashSales.toRupiah()} • Non-Tunai: ${s.nonCashSales.toRupiah()} • Kasbon: ${s.kasbonSales.toRupiah()}", style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.inkMuted)
                        }
                    }
                }
            }
        }
    }

    if (showOpen) {
        var modalTxt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showOpen = false },
            containerColor = AppColors.card,
            title = { Text("Modal Awal Laci", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(modalTxt, { modalTxt = it.filter { c -> c.isDigit() }.take(10) }, label = { Text("Jumlah Uang Tunai (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { scope.launch { app.shiftRepo.openShift(SessionManager.businessId, outletId, outletName, modalTxt.toLongOrNull() ?: 0L); app.triggerSyncInBackground(); showOpen = false } }) { Text("Buka", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showOpen = false }) { Text("Batal") } }
        )
    }
    if (showClose && activeShift != null) {
        var cashTxt by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showClose = false },
            containerColor = AppColors.card,
            title = { Text("Tutup Shift", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    OutlinedTextField(cashTxt, { cashTxt = it.filter { c -> c.isDigit() }.take(10) }, label = { Text("Uang Fisik di Laci (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(note, { note = it }, label = { Text("Catatan (opsional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = cashTxt.isNotBlank(), onClick = {
                    scope.launch {
                        lastClosed = app.shiftRepo.closeShift(activeShift!!.id, cashTxt.toLongOrNull() ?: 0L, note.trim())
                        app.triggerSyncInBackground(); showClose = false
                    }
                }) { Text("Tutup", color = AppColors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showClose = false }) { Text("Batal") } }
        )
    }
    lastClosed?.let { s ->
        AlertDialog(
            onDismissRequest = { lastClosed = null },
            containerColor = AppColors.card,
            title = { Text("Rekap Shift", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Transaksi: ${s.txCount}x • Omzet: ${s.totalSales.toRupiah()}", style = MaterialTheme.typography.bodySmall.tabular())
                    Text("Tunai: ${s.cashSales.toRupiah()} | Non-Tunai: ${s.nonCashSales.toRupiah()} | Kasbon: ${s.kasbonSales.toRupiah()}", style = MaterialTheme.typography.bodySmall.tabular())
                    Text("Selisih Kas: ${s.cashDiff.toRupiah()}", style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = FontWeight.Bold, color = if (s.cashDiff == 0L) AppColors.success else AppColors.danger)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val mac = app.prefRepo.getPrinterMac()
                        if (!ThermalPrinter.isConnected() && mac.isNotBlank()) ThermalPrinter.connect(ctx, mac)
                        if (ThermalPrinter.isConnected()) ThermalPrinter.send(ReceiptFormatter.buildShiftEscPos(app.prefRepo, s))
                    }
                }) { Text("Cetak Struk", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { lastClosed = null }) { Text("Tutup") } }
        )
    }
}
