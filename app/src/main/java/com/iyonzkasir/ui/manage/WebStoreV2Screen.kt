package com.iyonzkasir.ui.manage

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebStoreV2Screen(app: AppContainer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    var selectedOutletId by remember { mutableStateOf("") }
    var savedGlobalSlug by remember { mutableStateOf("") }
    var slugInput by remember { mutableStateOf("") }
    var tableNo by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { savedGlobalSlug = app.prefRepo.getWebSlug() }
    LaunchedEffect(outlets) {
        if (selectedOutletId.isBlank() && outlets.isNotEmpty()) {
            selectedOutletId = SessionManager.activeTransactionOutletId(outlets.first().id)
        }
    }
    val chosenOutlet = outlets.firstOrNull { it.id == selectedOutletId } ?: outlets.firstOrNull()
    val effectiveSavedSlug = remember(chosenOutlet, savedGlobalSlug) {
        chosenOutlet?.webSlug?.takeIf { it.isNotBlank() }
            ?: if (chosenOutlet?.isMain == true) savedGlobalSlug else ""
    }
    LaunchedEffect(chosenOutlet?.id, effectiveSavedSlug) {
        slugInput = effectiveSavedSlug
        statusMsg = null
    }

    val activeUrl = if (effectiveSavedSlug.isNotBlank()) {
        val base = "https://iyonzkasirv2.web.app/?store=$effectiveSavedSlug"
        if (tableNo.isBlank() || !BusinessConfigState.current.enableTables) base else "$base&meja=${tableNo.trim()}"
    } else ""

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Menu Online & Link Cabang", fontWeight = FontWeight.Bold) },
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
                    Text("PUBLIKASI MENU DIGITAL", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    if (outlets.size > 1) {
                        Text("Pilih cabang (setiap cabang bisa punya link & nomor WA berbeda):", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                            items(outlets, key = { it.id }) { o ->
                                CleanFilterPill(o.name, o.id == chosenOutlet?.id, { selectedOutletId = o.id })
                            }
                        }
                    }

                    if (chosenOutlet != null && chosenOutlet.phoneWa.isBlank()) {
                        CleanCard(
                            Modifier.fillMaxWidth(),
                            containerColor = AppColors.brandSoft,
                            borderColor = AppColors.brand.copy(alpha = 0.35f)
                        ) {
                            Row(Modifier.padding(AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WarningAmber, null, tint = AppColors.brand, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(AppSp.sm))
                                Text(
                                    "No. WhatsApp '${chosenOutlet.name}' belum diisi. Isi di Kelola > Cabang agar checkout pembeli langsung kirim ke WA cabang ini.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.ink
                                )
                            }
                        }
                    } else if (chosenOutlet != null) {
                        Text("Tujuan WA Cabang: ${normalizeWaPhone(chosenOutlet.phoneWa)}", style = MaterialTheme.typography.labelSmall, color = AppColors.success, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedTextField(
                        value = slugInput,
                        onValueChange = {
                            slugInput = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(32)
                            statusMsg = null
                        },
                        label = { Text("Link Toko (${chosenOutlet?.name ?: "Toko"}) *") },
                        placeholder = { Text("cth: warung-berkah-pusat") },
                        supportingText = { Text("Huruf kecil, angka, dan tanda '-' (min 3 karakter)") },
                        singleLine = true,
                        enabled = !busy,
                        shape = AppRd.card,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val cleanSlug = slugInput.trim('-')
                            if (cleanSlug.length < 3) {
                                isError = true; statusMsg = "Link minimal 3 karakter"; return@Button
                            }
                            busy = true; statusMsg = "Menyiapkan foto & menyinkronkan menu..."
                            isError = false
                            scope.launch {
                                val avail = app.gateway.checkSlugAvailable(cleanSlug, SessionManager.businessId).getOrElse { false }
                                if (!avail) {
                                    busy = false; isError = true
                                    statusMsg = "Link '$cleanSlug' sudah dipakai toko lain"; return@launch
                                }
                                chosenOutlet?.let {
                                    app.teamRepo.saveOutlet(it.copy(webSlug = cleanSlug))
                                }
                                if (chosenOutlet?.isMain == true || savedGlobalSlug.isBlank()) {
                                    app.prefRepo.setWebSlug(cleanSlug)
                                    savedGlobalSlug = cleanSlug
                                }
                                app.syncNow()
                                val prods = app.catalogRepo.products.first()
                                val bundles = app.catalogRepo.bundles.first()
                                val groupsMap = mutableMapOf<String, List<BundleGroupEntity>>()
                                val optionsMap = mutableMapOf<String, List<BundleOptionEntity>>()
                                bundles.forEach { b ->
                                    val (_, gs, om) = app.catalogRepo.loadBundleFull(b.id)
                                    groupsMap[b.id] = gs
                                    om.forEach { (gid, opts) -> optionsMap[gid] = opts }
                                }
                                val colorHex = String.format(Locale.US, "#%06X", (0xFFFFFF and AppThemeState.preset.primaryHex.toInt()))
                                val tax = app.prefRepo.getDefaultTaxPercent()
                                val res = app.gateway.publishWebStorefront(
                                    businessId = SessionManager.businessId,
                                    slug = cleanSlug,
                                    outletId = chosenOutlet?.id.orEmpty(),
                                    storeName = chosenOutlet?.name ?: "Toko Saya",
                                    address = chosenOutlet?.address ?: "",
                                    phoneWa = normalizeWaPhone(chosenOutlet?.phoneWa ?: ""),
                                    themeColorHex = colorHex,
                                    taxPercent = tax,
                                    products = prods,
                                    bundles = bundles,
                                    groupsMap = groupsMap,
                                    optionsMap = optionsMap
                                )
                                busy = false
                                res.onSuccess {
                                    slugInput = cleanSlug
                                    app.startRealtimeListeners()
                                    isError = false; statusMsg = "✅ Menu online '${chosenOutlet?.name}' berhasil dipublikasikan!"
                                }.onFailure {
                                    isError = true; statusMsg = "❌ Gagal: ${it.message}"
                                }
                            }
                        },
                        enabled = !busy && slugInput.length >= 3,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = AppRd.card,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("Sync & Publikasikan Menu Web", fontWeight = FontWeight.Bold)
                    }
                    statusMsg?.let {
                        Text(it, color = if (isError) AppColors.danger else AppColors.success, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (activeUrl.isNotBlank()) {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.md)) {
                        Text("LINK PEMBELI / QR ${if (BusinessConfigState.current.enableTables) "MEJA" else "TOKO"}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                        if (BusinessConfigState.current.enableTables) {
                            OutlinedTextField(tableNo, { tableNo = it.take(10) }, label = { Text("Nomor Meja (opsional)") }, singleLine = true, shape = AppRd.card, modifier = Modifier.fillMaxWidth())
                        }
                        Surface(color = AppColors.cardAlt, shape = AppRd.card, border = BorderStroke(1.dp, AppColors.border)) {
                            Text(activeUrl, Modifier.padding(AppSp.md).fillMaxWidth(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = AppColors.ink)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                            OutlinedButton(
                                onClick = {
                                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                        .setPrimaryClip(ClipData.newPlainText("Web Menu", activeUrl))
                                    statusMsg = "Link disalin ✅"; isError = false
                                },
                                border = BorderStroke(1.dp, AppColors.border),
                                shape = AppRd.card,
                                modifier = Modifier.weight(1f)
                            ) { Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp), tint = AppColors.ink); Spacer(Modifier.width(4.dp)); Text("Salin", color = AppColors.ink) }
                            Button(
                                onClick = {
                                    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, activeUrl) }, "Bagikan Link Menu")) }
                                },
                                shape = AppRd.card,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                            ) {
                                Icon(Icons.Default.Share, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Bagikan")
                            }
                        }
                    }
                }
            }
        }
    }
}
