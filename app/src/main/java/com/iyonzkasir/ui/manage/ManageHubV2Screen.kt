package com.iyonzkasir.ui.manage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.BuildConfig
import com.iyonzkasir.core.*
import com.iyonzkasir.di.AppContainer

private data class ManageMenuRow(val title: String, val sub: String, val icon: ImageVector, val onClick: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageHubV2Screen(
    app: AppContainer,
    onOpenBusinessSettings: () -> Unit,
    onOpenCatalog: (Int) -> Unit,
    onOpenNoteImport: () -> Unit,
    onOpenBundles: () -> Unit,
    onOpenExpense: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenShift: () -> Unit,
    onOpenTeam: () -> Unit,
    onOpenWebStore: () -> Unit,
    onOpenPrinter: () -> Unit,
    onOpenThemeBackup: () -> Unit,
    onOpenAudit: () -> Unit,
    onSwitchUser: () -> Unit,
    onLogoutBusiness: () -> Unit
) {
    val ctx = LocalContext.current
    val user by SessionManager.userState
    val cfg = BusinessConfigState.current
    var confirmLogoutBiz by remember { mutableStateOf(false) }

    val rows = remember(user, cfg) {
        buildList {
            if (user?.isOwner == true || SessionManager.can(AppAccess.SETTINGS)) {
                add(ManageMenuRow("Mode & Fitur Usaha", "${cfg.modeEnum().label} • Atur saklar fitur", Icons.Default.DashboardCustomize, onOpenBusinessSettings))
            }
            if (SessionManager.can(AppAccess.MENU_MGMT)) {
                add(ManageMenuRow("Produk & Kategori", "Atur menu, sembako, harga & foto", Icons.Default.RestaurantMenu) { onOpenCatalog(0) })
                if (cfg.enableAiImport) {
                    add(ManageMenuRow("Import AI (Nota / Foto / Suara)", "Scan kertas nota atau dikte barang otomatis", Icons.Default.DocumentScanner, onOpenNoteImport))
                }
                if (cfg.enableBundles) {
                    add(ManageMenuRow("Paket Hemat / Bundling", "Buat menu paket combo promo", Icons.Default.CardGiftcard, onOpenBundles))
                }
            }
            if (SessionManager.can(AppAccess.STOCK)) {
                add(ManageMenuRow("Stok Cabang", "Pantau stok menipis & opname", Icons.Default.Inventory) { onOpenCatalog(2) })
            }
            if (SessionManager.can(AppAccess.EXPENSE)) {
                add(ManageMenuRow("Belanja / Pengeluaran", "Catat biaya & modal harian", Icons.Default.Payments, onOpenExpense))
            }
            if (SessionManager.can(AppAccess.REPORT)) {
                add(ManageMenuRow("Laporan & Export CSV", "Omzet, grafik, laba & excel CSV", Icons.Default.BarChart, onOpenReport))
            }
            if (cfg.enableShift && SessionManager.can(AppAccess.SHIFT)) {
                add(ManageMenuRow("Shift Kasir", "Buka/tutup shift & rekap kas", Icons.Default.Schedule, onOpenShift))
            }
            if (SessionManager.can(AppAccess.MANAGE_TEAM)) {
                add(ManageMenuRow("Cabang & Karyawan", "Tambah gerobak & atur izin custom", Icons.Default.ManageAccounts, onOpenTeam))
            }
            if (SessionManager.can(AppAccess.WEB_ORDERS)) {
                add(ManageMenuRow("Menu Online & Link Meja", "Publikasikan menu ke web pembeli", Icons.Default.QrCode2, onOpenWebStore))
            }
            if (SessionManager.can(AppAccess.SETTINGS)) {
                add(ManageMenuRow("Printer, Struk & Pajak", "Bluetooth 58/80mm & PPN default", Icons.Default.Print, onOpenPrinter))
                add(ManageMenuRow("Tema, AI Key & Backup", "Mode gelap, Gemini API Key & .iyonz", Icons.Default.Palette, onOpenThemeBackup))
            }
            if (user?.isOwner == true) {
                add(ManageMenuRow("Catatan Audit", "Riwayat void, koreksi stok & hapus", Icons.Default.FactCheck, onOpenAudit))
            }
        }
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Kelola & Setelan", fontWeight = FontWeight.Bold) }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(AppSp.md),
            verticalArrangement = Arrangement.spacedBy(AppSp.sm)
        ) {
            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(user?.name ?: "", fontWeight = FontWeight.Bold, color = AppColors.ink)
                            Text("${user?.jobTitle ?: ""} • v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                        }
                        OutlinedButton(
                            onClick = onSwitchUser,
                            shape = AppRd.card,
                            border = BorderStroke(1.dp, AppColors.border)
                        ) { Text("Ganti Akun", color = AppColors.brand, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            items(rows) { r ->
                CleanCard(Modifier.fillMaxWidth(), onClick = r.onClick) {
                    Row(Modifier.padding(AppSp.md), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).background(AppColors.cardAlt, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(r.icon, null, tint = AppColors.ink, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(AppSp.md))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, fontWeight = FontWeight.SemiBold, color = AppColors.ink)
                            Text(r.sub, style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = AppColors.inkMuted)
                    }
                }
            }
            if (user?.isOwner == true) {
                item {
                    OutlinedButton(
                        onClick = { confirmLogoutBiz = true },
                        modifier = Modifier.fillMaxWidth().padding(top = AppSp.sm).height(48.dp),
                        shape = AppRd.card,
                        border = BorderStroke(1.dp, AppColors.danger.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = AppColors.card, contentColor = AppColors.danger)
                    ) {
                        Text("Keluar Akun Usaha (Ganti Email)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (confirmLogoutBiz) {
        AlertDialog(
            onDismissRequest = { confirmLogoutBiz = false },
            containerColor = AppColors.card,
            title = { Text("Keluar Akun Usaha?", fontWeight = FontWeight.Bold) },
            text = { Text("Perangkat ini akan diputus dari akun email Owner.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogoutBiz = false; app.stopRealtimeListeners(); app.gateway.logout(); SessionManager.clearAll(ctx); onLogoutBusiness()
                }) { Text("Keluar", color = AppColors.danger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmLogoutBiz = false }) { Text("Batal") } }
        )
    }
}
