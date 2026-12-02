package com.iyonzkasir.ui.manage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSettingsScreen(app: AppContainer, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val cfg = BusinessConfigState.current
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    var notice by remember { mutableStateOf<String?>(null) }

    fun updateCfg(newCfg: BusinessConfig, msg: String? = null) {
        scope.launch {
            if (newCfg.enableTables) {
                val targetOutlet = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())
                if (targetOutlet.isNotBlank()) {
                    app.teamRepo.seedDefaultTablesIfEmpty(SessionManager.businessId, targetOutlet, 6)
                }
            }
            app.saveAndSyncBusinessConfig(newCfg)
            if (msg != null) notice = msg
        }
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Mode & Fitur Usaha", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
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
                .padding(AppSp.md),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            notice?.let {
                CleanCard(
                    Modifier.fillMaxWidth(),
                    containerColor = AppColors.brandSoft,
                    borderColor = AppColors.brand.copy(alpha = 0.35f)
                ) {
                    Text(it, Modifier.padding(AppSp.md), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = AppColors.brandDark)
                }
            }

            // ── Preset Mode Usaha ──
            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    Text("PRESET MODE USAHA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    Text(
                        "Pilih template cepat sesuai jenis usaha, lalu bebas atur saklar di bawah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.inkMuted
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                        items(BusinessMode.entries) { m ->
                            CleanFilterPill(
                                label = "${m.emoji} ${m.shortLabel}",
                                selected = cfg.mode == m.id,
                                onClick = {
                                    val preset = BusinessConfigPresets.forMode(m, setupCompleted = true)
                                    updateCfg(preset, "Preset '${m.label}' diterapkan ✓")
                                }
                            )
                        }
                    }
                }
            }

            // ── Operasional ──
            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    Text("OPERASIONAL & ALUR ORDER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    Spacer(Modifier.height(4.dp))
                    FeatureToggleRow("Board Dapur / Status Proses", "Tampilkan antrian proses pesanan di tab Aktivitas", cfg.enableProcessBoard) {
                        updateCfg(cfg.copy(enableProcessBoard = it))
                    }
                    if (cfg.enableProcessBoard) {
                        Text("Istilah Board Proses:", style = MaterialTheme.typography.labelSmall, color = AppColors.inkMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs), modifier = Modifier.padding(vertical = 4.dp)) {
                            items(ProcessBoardLabel.entries) { lbl ->
                                CleanFilterPill(lbl.tabLabel, cfg.processLabelMode == lbl.id, {
                                    updateCfg(cfg.copy(processLabelMode = lbl.id))
                                })
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Nomor & Daftar Meja", "Matikan untuk gerobakan, warung sembako, atau retail", cfg.enableTables) {
                        updateCfg(cfg.copy(enableTables = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Tipe Order (Makan Sini / Bungkus)", "Matikan jika langsung transaksi tanpa pilih tipe", cfg.enableOrderTypes) {
                        updateCfg(cfg.copy(enableOrderTypes = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Open Bill (Bayar Nanti)", "Simpan pesanan sementara sebelum dibayar", cfg.enableOpenBill) {
                        updateCfg(cfg.copy(enableOpenBill = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Nomor Antrian Otomatis", "Cetak #Antrian di struk & layar sukses", cfg.enableQueueNumber) {
                        updateCfg(cfg.copy(enableQueueNumber = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Cetak Struk Dapur (Checker)", "Format cetak pesanan tanpa harga untuk dapur", cfg.enableKitchenTicket) {
                        updateCfg(cfg.copy(enableKitchenTicket = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Shift Kasir", "Buka/tutup shift & rekap kas laci", cfg.enableShift) {
                        updateCfg(cfg.copy(enableShift = it))
                    }
                }
            }

            // ── Kasir, Produk & Harga ──
            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    Text("KASIR, PRODUK & HARGA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AppColors.inkMuted)
                    Spacer(Modifier.height(4.dp))
                    Text("Tampilan Default Kasir:", style = MaterialTheme.typography.labelSmall, color = AppColors.inkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSp.xs), modifier = Modifier.padding(vertical = 4.dp)) {
                        listOf(PosViewStyle.GRID, PosViewStyle.LIST).forEach { style ->
                            CleanFilterPill(style.label, cfg.defaultPosView == style.id, {
                                updateCfg(cfg.copy(defaultPosView = style.id))
                            })
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Scan Barcode di Kasir", "Tampilkan tombol scan barcode cepat di POS", cfg.enableBarcodePos) {
                        updateCfg(cfg.copy(enableBarcodePos = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Satuan Produk (kg, sak, pcs)", "Pilih/tampilkan satuan di produk & struk", cfg.enableUnits) {
                        updateCfg(cfg.copy(enableUnits = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Qty & Stok Desimal (0.5 / 1.5)", "Untuk laundry kiloan, telur, bahan bangunan", cfg.enableDecimalQty) {
                        updateCfg(cfg.copy(enableDecimalQty = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Harga Grosir & Nego Harga", "Diskon otomatis min. beli + ubah harga di keranjang", cfg.enableWholesalePrice) {
                        updateCfg(cfg.copy(enableWholesalePrice = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Tombol Nominal Bebas (+ Rp)", "Input barang dadakan tanpa masuk katalog dulu", cfg.enableCustomAmount) {
                        updateCfg(cfg.copy(enableCustomAmount = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Paket Hemat / Bundling", "Menu paket gabungan beberapa item", cfg.enableBundles) {
                        updateCfg(cfg.copy(enableBundles = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Pajak / PPN", "Hitung pajak penjualan di kasir & web", cfg.enableTax) {
                        updateCfg(cfg.copy(enableTax = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Diskon & Voucher Promo", "Potongan harga & kode promo di kasir", cfg.enableDiscountVoucher) {
                        updateCfg(cfg.copy(enableDiscountVoucher = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Pelanggan & Poin Member", "Simpan member & tukar poin belanja", cfg.enableMembersPoints) {
                        updateCfg(cfg.copy(enableMembersPoints = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Kasbon / Hutang Pelanggan", "Pembayaran tempo dicatat ke piutang member", cfg.enableKasbon) {
                        updateCfg(cfg.copy(enableKasbon = it))
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    FeatureToggleRow("Asisten Kamera AI (Nota / Suara)", "Scan nota kertas/daftar harga otomatis pakai AI", cfg.enableAiImport) {
                        updateCfg(cfg.copy(enableAiImport = it))
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = AppSp.sm)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = AppColors.ink)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = AppColors.inkMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
