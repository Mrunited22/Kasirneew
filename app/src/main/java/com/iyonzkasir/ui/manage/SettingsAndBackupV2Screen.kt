package com.iyonzkasir.ui.manage

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.iyonzkasir.core.*
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.hardware.ReceiptFormatter
import com.iyonzkasir.hardware.ThermalPrinter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterAndReceiptV2Screen(app: AppContainer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mac by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var paper by remember { mutableIntStateOf(58) }
    var autoPrint by remember { mutableStateOf(false) }
    var connected by remember { mutableStateOf(ThermalPrinter.isConnected()) }
    var msg by remember { mutableStateOf<String?>(null) }
    var showPick by remember { mutableStateOf(false) }
    var tax by remember { mutableIntStateOf(0) }
    var queueOn by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        mac = app.prefRepo.getPrinterMac(); name = app.prefRepo.getPrinterName()
        paper = app.prefRepo.getPaperWidth(); autoPrint = app.prefRepo.isAutoPrint()
        tax = app.prefRepo.getDefaultTaxPercent(); queueOn = app.prefRepo.isQueueEnabled()
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) showPick = true else msg = "Izin Bluetooth ditolak"
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Printer, Struk & Pajak", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().background(AppColors.canvas).verticalScroll(rememberScrollState()).padding(AppSp.lg),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AppRd.cardLg,
                containerColor = if (connected) AppColors.brandSoft else AppColors.card,
                borderColor = if (connected) AppColors.brand.copy(alpha = 0.35f) else AppColors.border
            ) {
                Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (connected) Icons.Default.BluetoothConnected else Icons.Default.BluetoothDisabled, null, tint = if (connected) AppColors.brand else AppColors.inkMuted)
                    Spacer(Modifier.width(AppSp.md))
                    Column(Modifier.weight(1f)) {
                        Text(if (connected) "Terhubung: $name" else name.ifBlank { "Belum ada printer" }, fontWeight = FontWeight.Bold, color = AppColors.ink)
                        Text(mac.ifBlank { "Pilih perangkat Bluetooth" }, style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                            permLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                        } else showPick = true
                    },
                    shape = AppRd.card,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                ) { Text("Pilih Printer", fontWeight = FontWeight.Bold) }
                if (mac.isNotBlank()) OutlinedButton(
                    onClick = {
                        scope.launch {
                            if (connected) { ThermalPrinter.disconnect(); connected = false }
                            else { connected = ThermalPrinter.connect(ctx, mac); msg = if (connected) "Terhubung" else ThermalPrinter.lastError }
                        }
                    },
                    shape = AppRd.card,
                    border = BorderStroke(1.dp, AppColors.border),
                    modifier = Modifier.weight(1f)
                ) { Text(if (connected) "Putus" else "Sambung", color = AppColors.ink) }
            }

            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.md)) {
                    Text("UKURAN KERTAS & TEST", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSp.xs), verticalAlignment = Alignment.CenterVertically) {
                        listOf(58, 80).forEach { w -> CleanFilterPill("Kertas ${w}mm", paper == w, { paper = w; scope.launch { app.prefRepo.setPaperWidth(w) } }) }
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            enabled = connected,
                            shape = AppRd.card,
                            border = BorderStroke(1.dp, AppColors.border),
                            onClick = {
                                scope.launch {
                                    val outlet = app.teamRepo.getActiveOutletsSync().firstOrNull()
                                    val ok = ThermalPrinter.send(ReceiptFormatter.buildTestPrintEscPos(app.prefRepo, outlet))
                                    msg = if (ok) "Test print terkirim" else ThermalPrinter.lastError
                                }
                            }
                        ) { Text("Test Print") }
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Cetak Otomatis Setelah Bayar", Modifier.weight(1f), color = AppColors.ink)
                        Switch(checked = autoPrint, onCheckedChange = { autoPrint = it; scope.launch { app.prefRepo.setAutoPrint(it) } })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Nomor Antrian Otomatis", Modifier.weight(1f), color = AppColors.ink)
                        Switch(checked = queueOn, onCheckedChange = { queueOn = it; scope.launch { app.prefRepo.setQueueEnabled(it) } })
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    Text("PAJAK / PPN DEFAULT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                        items(listOf(0, 5, 10, 11, 12)) { p ->
                            CleanFilterPill(if (p == 0) "Off" else "$p%", tax == p, { tax = p; scope.launch { app.prefRepo.setDefaultTaxPercent(p) } })
                        }
                    }
                }
            }
            msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppColors.brand, fontWeight = FontWeight.SemiBold) }
        }
    }

    if (showPick) {
        val adapter = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        val devs: List<BluetoothDevice> = runCatching { adapter?.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())
        AlertDialog(
            onDismissRequest = { showPick = false },
            containerColor = AppColors.card,
            title = { Text("Pilih Printer Ter-pair", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(devs, key = { it.address }) { d ->
                        ListItem(
                            headlineContent = { Text(d.name ?: "Printer") },
                            supportingContent = { Text(d.address) },
                            modifier = Modifier.clickable {
                                mac = d.address; name = d.name ?: "Printer"; showPick = false
                                scope.launch { app.prefRepo.setPrinterMac(mac); app.prefRepo.setPrinterName(name); connected = ThermalPrinter.connect(ctx, mac) }
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPick = false }) { Text("Tutup") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeAndBackupV2Screen(app: AppContainer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(AppThemeState.mode) }
    var preset by remember { mutableStateOf(AppThemeState.preset) }
    var geminiKey by remember { mutableStateOf("") }
    var showGeminiKey by remember { mutableStateOf(false) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingMode by remember { mutableStateOf("") }
    var pwd by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { geminiKey = app.prefRepo.getGeminiApiKey() }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) { pendingUri = uri; pendingMode = "backup"; pwd = "" }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pendingUri = uri; pendingMode = "restore"; pwd = "" }
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Tema, AI & Backup", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().background(AppColors.canvas).verticalScroll(rememberScrollState()).padding(AppSp.lg),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.md)) {
                    Text("MODE TAMPILAN", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                        items(DisplayThemeMode.entries) { m ->
                            CleanFilterPill(m.label, mode == m, {
                                mode = m; AppThemeState.updateMode(m); scope.launch { app.prefRepo.setThemeMode(m) }
                            })
                        }
                    }
                    Text("WARNA AKSEN BRAND", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        BrandPreset.entries.take(4).forEach { p ->
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(Color(p.primaryHex))
                                    .border(if (preset == p) 2.5.dp else 0.dp, AppColors.ink, CircleShape)
                                    .clickable { preset = p; AppThemeState.updatePreset(p); scope.launch { app.prefRepo.setBrandPreset(p) } },
                                contentAlignment = Alignment.Center
                            ) { if (preset == p) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        BrandPreset.entries.drop(4).forEach { p ->
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(Color(p.primaryHex))
                                    .border(if (preset == p) 2.5.dp else 0.dp, AppColors.ink, CircleShape)
                                    .clickable { preset = p; AppThemeState.updatePreset(p); scope.launch { app.prefRepo.setBrandPreset(p) } },
                                contentAlignment = Alignment.Center
                            ) { if (preset == p) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }

            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    Text("AI IMPORT NOTA (GEMINI API KEY LOKAL)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    Text(
                        "Tersimpan hanya di HP ini (tidak dikirim ke cloud usaha). Buat key gratis di aistudio.google.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.inkMuted
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("AIzaSy...") },
                        singleLine = true,
                        visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(if (showGeminiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                            }
                        },
                        shape = AppRd.card,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    app.prefRepo.setGeminiApiKey(geminiKey)
                                    msg = "✅ Gemini API Key disimpan di perangkat"
                                }
                            },
                            shape = AppRd.card,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                            modifier = Modifier.weight(1f)
                        ) { Text("Simpan Key", fontWeight = FontWeight.Bold) }
                        if (geminiKey.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    geminiKey = ""
                                    scope.launch {
                                        app.prefRepo.setGeminiApiKey("")
                                        msg = "API Key dihapus dari perangkat"
                                    }
                                },
                                shape = AppRd.card,
                                border = BorderStroke(1.dp, AppColors.border)
                            ) { Text("Hapus", color = AppColors.danger) }
                        }
                    }
                }
            }

            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    Text("BACKUP & PULIHKAN (.IYONZ)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    Button(
                        onClick = { saveLauncher.launch(V2BackupHelper.defaultFileName()) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = AppRd.card,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                    ) { Text("Backup ke File (.iyonz)", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { openLauncher.launch(arrayOf("*/*")) },
                        shape = AppRd.card,
                        border = BorderStroke(1.dp, AppColors.border),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Pulihkan (Restore) dari File", color = AppColors.ink) }
                }
            }
            msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppColors.brand, fontWeight = FontWeight.SemiBold) }
        }
    }

    if (pendingUri != null) {
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            containerColor = AppColors.card,
            title = { Text(if (pendingMode == "backup") "Buat Password Backup" else "Masukkan Password Backup", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(pwd, { pwd = it }, label = { Text("Password (min 6 karakter)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(enabled = pwd.length >= 6, onClick = {
                    val uri = pendingUri!!; val isBak = pendingMode == "backup"; pendingUri = null
                    scope.launch {
                        if (isBak) {
                            val r = ctx.contentResolver.openOutputStream(uri)?.use { V2BackupHelper.backup(ctx, pwd, it) } ?: Result.failure(Exception("Gagal buka file"))
                            msg = if (r.isSuccess) "✅ Backup tersimpan!" else "❌ ${r.exceptionOrNull()?.message}"
                        } else {
                            val r = ctx.contentResolver.openInputStream(uri)?.use { V2BackupHelper.restore(ctx, pwd, it) } ?: Result.failure(Exception("Gagal buka file"))
                            if (r.isSuccess) { msg = "✅ Restore berhasil! Restart..."; delay(1000); V2BackupHelper.restartApp(ctx) }
                            else msg = "❌ ${r.exceptionOrNull()?.message}"
                        }
                    }
                }) { Text("Lanjut", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingUri = null }) { Text("Batal") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogV2Screen(app: AppContainer, onBack: () -> Unit) {
    val logs by app.teamRepo.observeAudit("ALL").collectAsState(initial = emptyList())
    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Catatan Aktivitas (Audit)", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        if (logs.isEmpty()) Box(Modifier.padding(pad).fillMaxSize().background(AppColors.canvas)) { EmptyPlaceholder(Icons.Default.FactCheck, "Belum ada catatan audit") }
        else LazyColumn(Modifier.padding(pad).background(AppColors.canvas), contentPadding = PaddingValues(AppSp.md), verticalArrangement = Arrangement.spacedBy(AppSp.xs)) {
            items(logs, key = { it.id }) { l ->
                CleanCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(AppSp.md)) {
                        Row {
                            Text(l.action, fontWeight = FontWeight.Bold, color = AppColors.brand, modifier = Modifier.weight(1f))
                            Text(l.timestamp.formatDateTime(), style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.inkMuted)
                        }
                        Text("${l.staffName}: ${l.detail}", style = MaterialTheme.typography.bodySmall, color = AppColors.ink)
                    }
                }
            }
        }
    }
}
