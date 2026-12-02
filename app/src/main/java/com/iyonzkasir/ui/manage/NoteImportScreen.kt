package com.iyonzkasir.ui.manage

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.data.remote.DraftImportedItem
import com.iyonzkasir.data.remote.NoteImportHelper
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.resume

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteImportScreen(app: AppContainer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories by app.catalogRepo.categories.collectAsState(initial = emptyList())
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val activeOutletId = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())

    var mode by remember { mutableIntStateOf(0) } // 0 = Foto Nota, 1 = Teks / Suara
    var apiKey by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }
    var marginPct by remember { mutableIntStateOf(15) }
    var round500 by remember { mutableStateOf(true) }
    var addStock by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isErr by remember { mutableStateOf(false) }
    var showCamera by remember { mutableStateOf(false) }
    var drafts by remember { mutableStateOf<List<DraftImportedItem>>(emptyList()) }

    LaunchedEffect(Unit) { apiKey = app.prefRepo.getGeminiApiKey() }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true; isErr = false; statusMsg = "Membaca nota dengan AI..."
            scope.launch {
                val res = NoteImportHelper.parseFromImageUri(ctx, apiKey, uri, marginPct, round500)
                busy = false
                res.onSuccess { list ->
                    drafts = list
                    statusMsg = "Berhasil membaca ${list.size} barang. Periksa sebelum simpan."
                }.onFailure {
                    isErr = true; statusMsg = it.message ?: "Gagal memproses foto"
                }
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                rawText = if (rawText.isBlank()) spoken else "$rawText\n$spoken"
            }
        }
    }

    fun applyMarginToAll(newMargin: Int, newRound: Boolean) {
        marginPct = newMargin
        round500 = newRound
        drafts = drafts.map { d ->
            if (!d.sellPriceFromSource && d.costPrice > 0L) {
                d.copy(sellPrice = NoteImportHelper.calcSellFromMargin(d.costPrice, newMargin, newRound))
            } else if (newRound && d.sellPrice > 0L) {
                d.copy(sellPrice = NoteImportHelper.roundUp500(d.sellPrice))
            } else d
        }
    }

    val selectedCount = drafts.count { it.selected && it.name.isNotBlank() && it.sellPrice > 0L }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Import Nota & Suara AI", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        },
        bottomBar = {
            if (drafts.isNotEmpty()) {
                Surface(color = AppColors.card) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                        Row(Modifier.fillMaxWidth().padding(AppSp.md), horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                            OutlinedButton(
                                onClick = { drafts = emptyList(); statusMsg = null },
                                shape = AppRd.card,
                                border = BorderStroke(1.dp, AppColors.border),
                                modifier = Modifier.weight(0.35f).height(48.dp)
                            ) { Text("Reset", color = AppColors.ink) }
                            Button(
                                enabled = !busy && selectedCount > 0,
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        val catMap = categories.associateBy { it.name.trim().lowercase() }.toMutableMap()
                                        val toSave = drafts.filter { it.selected && it.name.isNotBlank() && it.sellPrice > 0L }
                                        toSave.forEach { d ->
                                            val catKey = d.categoryName.trim().lowercase()
                                            val catObj = if (catKey == "umum" || catKey.isBlank()) null else {
                                                catMap[catKey] ?: CategoryEntity(
                                                    id = newUuid(),
                                                    businessId = SessionManager.businessId,
                                                    name = d.categoryName.trim(),
                                                    colorHex = SembakoPresetData.categories.firstOrNull { it.name.equals(d.categoryName, true) }?.colorHex ?: CATEGORY_COLORS.first()
                                                ).also {
                                                    app.catalogRepo.saveCategory(it)
                                                    catMap[catKey] = it
                                                }
                                            }
                                            val prod = ProductEntity(
                                                id = newUuid(),
                                                businessId = SessionManager.businessId,
                                                name = d.name.trim(),
                                                categoryId = catObj?.id ?: "",
                                                categoryName = catObj?.name ?: "Umum",
                                                sellPrice = d.sellPrice,
                                                costPrice = d.costPrice,
                                                trackStock = addStock && d.trackStock
                                            )
                                            app.catalogRepo.saveProduct(prod)
                                            if (addStock && d.trackStock && d.qty > 0 && activeOutletId.isNotBlank()) {
                                                app.stockRepo.addStock(SessionManager.businessId, activeOutletId, prod, d.qty.toDouble(), "Import AI Nota")
                                            }
                                        }
                                        app.triggerSyncInBackground()
                                        busy = false
                                        drafts = emptyList()
                                        isErr = false
                                        statusMsg = "✅ ${toSave.size} barang berhasil disimpan ke katalog!"
                                    }
                                },
                                shape = AppRd.card,
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                                modifier = Modifier.weight(0.65f).height(48.dp)
                            ) {
                                Text(if (busy) "Menyimpan..." else "Simpan ($selectedCount Barang)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize().background(AppColors.canvas),
            contentPadding = PaddingValues(AppSp.md),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            if (apiKey.isBlank()) {
                item {
                    CleanCard(
                        Modifier.fillMaxWidth(),
                        containerColor = AppColors.brandSoft,
                        borderColor = AppColors.brand.copy(alpha = 0.35f)
                    ) {
                        Row(Modifier.padding(AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Key, null, tint = AppColors.brand)
                            Spacer(Modifier.width(AppSp.sm))
                            Text(
                                "Untuk scan foto nota & teks bebas AI, masukkan Gemini API Key gratis di Kelola > Tema & Backup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.ink
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    CleanFilterPill("Foto Nota / Kertas", mode == 0, { mode = 0 })
                    CleanFilterPill("Teks / Dikte Suara", mode == 1, { mode = 1 })
                }
            }

            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        if (mode == 0) {
                            Text("SCAN FOTO NOTA SUPPLIER / CATATAN HARGA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                                Button(
                                    enabled = !busy,
                                    onClick = { showCamera = true },
                                    shape = AppRd.card,
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.CameraAlt, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Foto Kamera", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = { galleryPicker.launch(arrayOf("image/*")) },
                                    shape = AppRd.card,
                                    border = BorderStroke(1.dp, AppColors.border),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Image, null, Modifier.size(18.dp), tint = AppColors.ink)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Galeri", color = AppColors.ink)
                                }
                            }
                        } else {
                            Text("KETIK ATAU DIKTE SUARA DAFTAR BARANG", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                            OutlinedTextField(
                                value = rawText,
                                onValueChange = { rawText = it },
                                placeholder = { Text("Contoh:\nBeras 5kg modal 63500 jual 68000\nIndomie goreng 3500\nMinyakita 1L 10 pcs 15500") },
                                minLines = 4,
                                maxLines = 7,
                                shape = AppRd.card,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Sebutkan nama barang & harga...")
                                        }
                                        runCatching { speechLauncher.launch(intent) }
                                            .onFailure { isErr = true; statusMsg = "Dikte suara tidak tersedia di perangkat ini" }
                                    },
                                    shape = AppRd.card,
                                    border = BorderStroke(1.dp, AppColors.border),
                                    modifier = Modifier.weight(0.42f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.Mic, null, Modifier.size(18.dp), tint = AppColors.brand)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Dikte", color = AppColors.ink)
                                }
                                Button(
                                    enabled = !busy && rawText.isNotBlank(),
                                    onClick = {
                                        busy = true; isErr = false; statusMsg = "Memproses teks..."
                                        scope.launch {
                                            val res = NoteImportHelper.parseFromText(apiKey, rawText, marginPct, round500)
                                            busy = false
                                            res.onSuccess { list ->
                                                drafts = list
                                                statusMsg = "Berhasil membaca ${list.size} barang."
                                            }.onFailure {
                                                isErr = true; statusMsg = it.message ?: "Gagal memproses teks"
                                            }
                                        }
                                    },
                                    shape = AppRd.card,
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                                    modifier = Modifier.weight(0.58f).height(48.dp)
                                ) {
                                    Text("Proses Teks", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // ── Pengaturan Auto-Margin & Pembulatan ──
            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        Text("AUTO-MARGIN HARGA JUAL & STOK", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                            items(listOf(10, 15, 20, 25, 30)) { m ->
                                CleanFilterPill("Untung $m%", marginPct == m, { applyMarginToAll(m, round500) })
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Bulatkan Harga Jual ke Rp 500", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = AppColors.ink)
                            Switch(checked = round500, onCheckedChange = { applyMarginToAll(marginPct, it) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Masukkan Qty ke Stok Cabang", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = AppColors.ink)
                            Switch(checked = addStock, onCheckedChange = { addStock = it })
                        }
                    }
                }
            }

            if (busy) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = AppColors.brand, strokeWidth = 2.dp)
                        Spacer(Modifier.width(AppSp.sm))
                        Text(statusMsg ?: "Memproses...", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                    }
                }
            } else statusMsg?.let { msg ->
                item {
                    Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (isErr) AppColors.danger else AppColors.success)
                }
            }

            if (drafts.isNotEmpty()) {
                item {
                    Text("REVIEW DRAFT (${drafts.size} ITEM)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                }
                items(drafts, key = { it.id }) { item ->
                    CleanCard(Modifier.fillMaxWidth(), shape = AppRd.card) {
                        Column(Modifier.padding(AppSp.md), verticalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = item.selected,
                                    onCheckedChange = { chk -> drafts = drafts.map { if (it.id == item.id) it.copy(selected = chk) else it } }
                                )
                                OutlinedTextField(
                                    value = item.name,
                                    onValueChange = { v -> drafts = drafts.map { if (it.id == item.id) it.copy(name = v) else it } },
                                    label = { Text("Nama Barang") },
                                    singleLine = true,
                                    shape = AppRd.card,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { drafts = drafts.filterNot { it.id == item.id } }) {
                                    Icon(Icons.Default.DeleteOutline, null, tint = AppColors.danger)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                                OutlinedTextField(
                                    value = if (item.costPrice > 0L) item.costPrice.toString() else "",
                                    onValueChange = { v ->
                                        val c = v.filter { it.isDigit() }.take(9).toLongOrNull() ?: 0L
                                        drafts = drafts.map {
                                            if (it.id == item.id) it.copy(costPrice = c) else it
                                        }
                                    },
                                    label = { Text("Modal (Rp)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = AppRd.card,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = if (item.sellPrice > 0L) item.sellPrice.toString() else "",
                                    onValueChange = { v ->
                                        val s = v.filter { it.isDigit() }.take(9).toLongOrNull() ?: 0L
                                        drafts = drafts.map {
                                            if (it.id == item.id) it.copy(sellPrice = s, sellPriceFromSource = true) else it
                                        }
                                    },
                                    label = { Text("Jual (Rp) *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = AppRd.card,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = item.qty.toString(),
                                    onValueChange = { v ->
                                        val q = v.filter { it.isDigit() }.take(4).toIntOrNull() ?: 1
                                        drafts = drafts.map { if (it.id == item.id) it.copy(qty = q) else it }
                                    },
                                    label = { Text("Qty") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = AppRd.card,
                                    modifier = Modifier.width(72.dp)
                                )
                            }
                            Text("Kategori: ${item.categoryName}", style = MaterialTheme.typography.labelSmall, color = AppColors.inkMuted)
                        }
                    }
                }
            }
        }
    }

    if (showCamera) {
        NoteCameraCaptureDialog(
            onCaptured = { file ->
                showCamera = false
                busy = true; isErr = false; statusMsg = "Membaca foto nota dengan AI..."
                scope.launch {
                    val res = NoteImportHelper.parseFromFile(apiKey, file, marginPct, round500)
                    runCatching { file.delete() }
                    busy = false
                    res.onSuccess { list ->
                        drafts = list
                        statusMsg = "Berhasil membaca ${list.size} barang. Periksa sebelum simpan."
                    }.onFailure {
                        isErr = true; statusMsg = it.message ?: "Gagal membaca foto"
                    }
                }
            },
            onDismiss = { showCamera = false }
        )
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun NoteCameraCaptureDialog(onCaptured: (File) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val camPerm = rememberPermissionState(Manifest.permission.CAMERA)
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    var capturing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (!camPerm.status.isGranted) camPerm.launchPermissionRequest() }

    LaunchedEffect(camPerm.status.isGranted, lifecycleOwner) {
        if (!camPerm.status.isGranted) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(ctx)
        val provider = runCatching {
            suspendCancellableCoroutine<ProcessCameraProvider> { cont ->
                future.addListener({ runCatching { cont.resume(future.get()) }.onFailure { cont.cancel(it) } }, ContextCompat.getMainExecutor(ctx))
            }
        }.getOrNull() ?: return@LaunchedEffect
        runCatching { provider.unbindAll() }
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        runCatching { provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture) }
    }

    DisposableEffect(Unit) { onDispose { runCatching { executor.shutdown() } } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = { Text("Foto Nota / Kertas Harga", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(min = 320.dp, max = 420.dp), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                if (!camPerm.status.isGranted) {
                    Text("Izin kamera dibutuhkan untuk memfoto nota.", color = AppColors.inkMuted)
                    Button(onClick = { camPerm.launchPermissionRequest() }, colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)) {
                        Text("Izinkan Kamera")
                    }
                } else {
                    Box(Modifier.fillMaxWidth().weight(1f).clip(AppRd.card).background(Color.Black)) {
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    }
                    Button(
                        enabled = !capturing,
                        onClick = {
                            capturing = true
                            val outFile = File(ctx.cacheDir, "note_${System.currentTimeMillis()}.jpg")
                            val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                            imageCapture.takePicture(opts, executor, object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                    ContextCompat.getMainExecutor(ctx).execute { onCaptured(outFile) }
                                }
                                override fun onError(exception: ImageCaptureException) {
                                    ContextCompat.getMainExecutor(ctx).execute { capturing = false }
                                }
                            })
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = AppRd.card,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                    ) {
                        Text(if (capturing) "Mengambil foto..." else "Ambil Foto Nota", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
