package com.iyonzkasir.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.di.AppContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceOutletPickerScreen(app: AppContainer, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = { Text("Pilih Peran Perangkat", fontWeight = FontWeight.Bold) }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.md)) {
            Text("HP atau Tablet ini dipakai di mana?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AppColors.ink)
            Text(
                "Pilih 'Semua Cabang' untuk HP Owner, atau pilih cabang spesifik untuk perangkat Kasir/Dapur.",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.inkMuted
            )

            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AppRd.cardLg,
                containerColor = AppColors.brandSoft,
                borderColor = AppColors.brand.copy(alpha = 0.35f),
                onClick = {
                    SessionManager.bindBusiness(ctx, SessionManager.businessId, "")
                    SessionManager.setViewingOutlet(ctx, "ALL")
                    onDone()
                }
            ) {
                Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AdminPanelSettings, null, tint = AppColors.brand, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(AppSp.md))
                    Column(Modifier.weight(1f)) {
                        Text("HP Owner (Semua Cabang)", fontWeight = FontWeight.Bold, color = AppColors.ink)
                        Text("Pantau seluruh cabang, kelola karyawan & menu", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = AppColors.brand)
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                items(outlets, key = { it.id }) { o ->
                    CleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            SessionManager.bindBusiness(ctx, SessionManager.businessId, o.id)
                            SessionManager.setViewingOutlet(ctx, o.id)
                            onDone()
                        }
                    ) {
                        Row(Modifier.padding(AppSp.lg), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Store, null, tint = AppColors.ink)
                            Spacer(Modifier.width(AppSp.md))
                            Column(Modifier.weight(1f)) {
                                Text(o.name, fontWeight = FontWeight.SemiBold, color = AppColors.ink)
                                if (o.address.isNotBlank()) Text(o.address, style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = AppColors.inkMuted)
                        }
                    }
                }
            }
        }
    }
}
