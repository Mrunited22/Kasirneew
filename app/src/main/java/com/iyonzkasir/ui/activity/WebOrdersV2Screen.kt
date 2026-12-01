package com.iyonzkasir.ui.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch
import org.json.JSONArray

@Composable
fun WebOrdersV2Screen(app: AppContainer, onOrderAccepted: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val user by SessionManager.userState
    val viewingOutlet by SessionManager.viewingOutletIdState
    val activeOutlet = remember(viewingOutlet, user) {
        val uo = user?.outletId.orEmpty()
        if (uo.isNotBlank() && uo != "ALL") uo else viewingOutlet.ifBlank { "ALL" }
    }
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val targetOutletId = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())
    val targetOutletName = outlets.firstOrNull { it.id == targetOutletId }?.name ?: ""
    val webOrders by app.orderRepo.observeWebOrders(activeOutlet).collectAsState(initial = emptyList())

    if (webOrders.isEmpty()) {
        EmptyPlaceholder(
            Icons.Default.QrCode2,
            "Belum ada pesanan online",
            "Aktifkan Menu Online di tab Kelola agar pembeli bisa pesan via QR / Link Web"
        )
        return
    }

    LazyColumn(
        Modifier.fillMaxSize().background(AppColors.canvas),
        contentPadding = PaddingValues(AppSp.md),
        verticalArrangement = Arrangement.spacedBy(AppSp.md)
    ) {
        items(webOrders, key = { it.id }) { wo ->
            val st = WebOrderStatus.fromId(wo.status)
            val stColor = when (st) {
                WebOrderStatus.PENDING -> AppColors.warning
                WebOrderStatus.ACCEPTED -> AppColors.success
                WebOrderStatus.REJECTED -> AppColors.danger
            }
            CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(wo.customerName.ifBlank { "Pelanggan Web" }, fontWeight = FontWeight.Bold, color = AppColors.ink, modifier = Modifier.weight(1f))
                        Surface(color = stColor.copy(alpha = 0.14f), shape = RoundedCornerShape(AppRd.xs)) {
                            Text(st.label, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), color = stColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        buildString {
                            if (wo.tableNumber.isNotBlank()) append("Meja ${wo.tableNumber} • ")
                            if (wo.customerPhone.isNotBlank()) append("${wo.customerPhone} • ")
                            append(wo.timestamp.formatDateTime())
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.inkMuted
                    )

                    val parsed = remember(wo.itemsJson) {
                        runCatching {
                            val arr = JSONArray(wo.itemsJson)
                            (0 until arr.length()).map { i ->
                                val o = arr.getJSONObject(i)
                                "${o.optInt("qty", 1)}x ${o.optString("nama")} (${o.optLong("totalPrice").toRupiah()})"
                            }
                        }.getOrDefault(emptyList())
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp), thickness = 1.dp, color = AppColors.border)
                    parsed.forEach { line -> Text("• $line", style = MaterialTheme.typography.bodySmall, color = AppColors.ink) }
                    if (wo.note.isNotBlank()) Text("Catatan: ${wo.note}", style = MaterialTheme.typography.bodySmall, color = AppColors.danger)
                    Row(Modifier.padding(top = 4.dp)) {
                        Text("Total", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = AppColors.ink)
                        Text(wo.total.toRupiah(), style = MaterialTheme.typography.bodyLarge.tabular(), fontWeight = FontWeight.Bold, color = AppColors.brand)
                    }

                    if (st == WebOrderStatus.PENDING) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        app.orderRepo.rejectWebOrder(wo.id)
                                        val slug = app.prefRepo.getWebSlug()
                                        runCatching { app.gateway.updateWebOrderStatus(slug, wo.id, WebOrderStatus.REJECTED.id) }
                                    }
                                },
                                shape = AppRd.card,
                                border = BorderStroke(1.dp, AppColors.border),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.danger)
                            ) { Text("Tolak", fontWeight = FontWeight.SemiBold) }

                            Button(
                                onClick = {
                                    scope.launch {
                                        val created = app.orderRepo.acceptWebOrder(wo, targetOutletId, targetOutletName)
                                        val slug = app.prefRepo.getWebSlug()
                                        runCatching { app.gateway.updateWebOrderStatus(slug, wo.id, WebOrderStatus.ACCEPTED.id) }
                                        app.triggerSyncInBackground()
                                        onOrderAccepted(created.id)
                                    }
                                },
                                shape = AppRd.card,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand)
                            ) { Text("Terima & Proses", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}
