package com.iyonzkasir.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSetupScreen(
    app: AppContainer,
    onFinished: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(1) }
    var storeName by remember { mutableStateOf("") }
    var phoneWa by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var footer by remember { mutableStateOf("Terima kasih sudah berbelanja") }
    var selectedMode by remember { mutableStateOf(BusinessMode.CULINARY_RESTO) }
    var ownerName by remember { mutableStateOf("Owner") }
    var busy by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val outlet = app.teamRepo.getActiveOutletsSync().firstOrNull()
        val owner = app.teamRepo.getOwner()
        if (outlet != null) {
            storeName = outlet.name
            phoneWa = outlet.phoneWa
            address = outlet.address
            if (outlet.footerReceipt.isNotBlank()) footer = outlet.footerReceipt
        }
        if (owner != null) ownerName = owner.name
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    navigationIcon = {
                        if (step == 2) {
                            IconButton(enabled = !busy, onClick = { step = 1 }) {
                                Icon(Icons.Default.ArrowBack, null)
                            }
                        }
                    },
                    title = {
                        Text(
                            if (step == 1) "Langkah 1/2: Profil Toko" else "Langkah 2/2: Jenis Usaha",
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .background(AppColors.canvas)
                .verticalScroll(rememberScrollState())
                .padding(AppSp.lg),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            if (step == 1) {
                Text(
                    "Lengkapi info toko untuk struk & order online",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.inkMuted
                )

                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.md)) {
                        OutlinedTextField(
                            value = storeName,
                            onValueChange = { storeName = it; errMsg = null },
                            label = { Text("Nama Usaha / Toko *") },
                            placeholder = { Text("cth: Warung Berkah Jaya") },
                            singleLine = true,
                            shape = AppRd.card,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = phoneWa,
                            onValueChange = { phoneWa = it.filter { c -> c.isDigit() || c == '+' }.take(18) },
                            label = { Text("No. HP / WhatsApp Toko") },
                            placeholder = { Text("cth: 081234567890") },
                            supportingText = { Text("Dipakai di struk & menerima orderan Web Menu") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = AppRd.card,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Alamat Toko (opsional)") },
                            placeholder = { Text("cth: Jl. Melati No. 12, Bandung") },
                            shape = AppRd.card,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = footer,
                            onValueChange = { footer = it },
                            label = { Text("Ucapan Bawah Struk") },
                            singleLine = true,
                            shape = AppRd.card,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                errMsg?.let { Text(it, color = AppColors.danger, style = MaterialTheme.typography.bodySmall) }

                Button(
                    onClick = {
                        if (storeName.isBlank()) {
                            errMsg = "Nama usaha wajib diisi"
                            return@Button
                        }
                        step = 2
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = AppRd.card,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                ) {
                    Text("Lanjut Pilih Jenis Usaha", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    "Pilih jenis usaha agar tampilan kasir langsung pas. Semua fitur tetap bisa di-on/off-kan kapan saja di menu Kelola.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.inkMuted
                )

                BusinessMode.entries.forEach { mode ->
                    val isSel = selectedMode == mode
                    CleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppRd.cardLg,
                        containerColor = if (isSel) AppColors.brandSoft else AppColors.card,
                        borderColor = if (isSel) AppColors.brand else AppColors.border,
                        borderWidth = if (isSel) 1.5.dp else 1.dp,
                        onClick = { if (!busy) selectedMode = mode }
                    ) {
                        Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) AppColors.card else AppColors.cardAlt,
                                border = BorderStroke(1.dp, AppColors.border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(mode.emoji, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                            Spacer(Modifier.width(AppSp.md))
                            Column(Modifier.weight(1f)) {
                                Text(mode.label, fontWeight = FontWeight.Bold, color = AppColors.ink)
                                Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                            }
                            Icon(
                                if (isSel) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                null,
                                tint = if (isSel) AppColors.brand else AppColors.inkMuted
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        busy = true
                        scope.launch {
                            val bizId = SessionManager.businessId
                            val (outlet, owner) = app.teamRepo.createInitialSetup(
                                businessId = bizId,
                                ownerName = ownerName,
                                businessName = storeName.trim(),
                                address = address.trim(),
                                phoneWa = phoneWa.trim(),
                                footerReceipt = footer.trim()
                            )
                            val cfg = BusinessConfigPresets.forMode(selectedMode, setupCompleted = true)
                            if (cfg.enableTables) {
                                app.teamRepo.seedDefaultTablesIfEmpty(bizId, outlet.id, 6)
                            }
                            app.saveAndSyncBusinessConfig(cfg)
                            SessionManager.setViewingOutlet(ctx, outlet.id)
                            SessionManager.loginStaff(ctx, owner.toSessionUser())
                            busy = false
                            onFinished()
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = AppRd.card,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("Mulai Jualan ✓", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
