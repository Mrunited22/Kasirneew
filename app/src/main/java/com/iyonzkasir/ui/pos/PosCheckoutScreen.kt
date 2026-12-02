package com.iyonzkasir.ui.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.iyonzkasir.data.local.MemberEntity
import com.iyonzkasir.data.local.OrderEntity
import com.iyonzkasir.data.local.OutletStockEntity
import com.iyonzkasir.di.AppContainer
import com.iyonzkasir.hardware.ReceiptFormatter
import com.iyonzkasir.hardware.ThermalPrinter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosCheckoutScreen(
    app: AppContainer,
    controller: PosV2Controller,
    onBack: () -> Unit,
    onPaid: (OrderEntity) -> Unit,
    onSavedOpenBill: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cfg = BusinessConfigState.current
    val outlets by app.teamRepo.activeOutlets.collectAsState(initial = emptyList())
    val activeOutletId = SessionManager.activeTransactionOutletId(outlets.firstOrNull()?.id.orEmpty())
    val activeOutletName = outlets.firstOrNull { it.id == activeOutletId }?.name ?: ""
    val members by app.crmRepo.members.collectAsState(initial = emptyList())
    val outletStocks by app.stockRepo.observeOutletStocks(activeOutletId.ifBlank { "ALL" }).collectAsState(initial = emptyList())
    val stockMap = remember(outletStocks) { outletStocks.associateBy { it.productId } }

    val cart by controller.cart.collectAsState()
    val subtotal by controller.subtotal.collectAsState()
    val disc = controller.calcDiscount(subtotal)
    val beforePts = (subtotal - disc - controller.voucherAmount).coerceAtLeast(0L)
    val usablePts = if (cfg.enableMembersPoints) {
        controller.selectedMember?.let { minOf(it.points, LoyaltyRules.rupiahToPoints(beforePts)) } ?: 0
    } else 0
    LaunchedEffect(usablePts) {
        if (controller.pointsToRedeem > usablePts) controller.pointsToRedeem = usablePts
    }

    val ptsRp = LoyaltyRules.pointsToRupiah(controller.pointsToRedeem)
    val afterDisc = (beforePts - ptsRp).coerceAtLeast(0L)
    val taxAmt = controller.calcTax(afterDisc)
    val total = afterDisc + taxAmt

    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH.id) }
    var paidText by remember { mutableStateOf("") }
    var voucherInput by remember { mutableStateOf(controller.voucherCode) }
    var showDiscountDlg by remember { mutableStateOf(false) }
    var showMemberDlg by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<CartItem?>(null) }
    var editingLine by remember { mutableStateOf<CartItem?>(null) }

    val canDiscount = cfg.enableDiscountVoucher && SessionManager.can(AppAccess.GIVE_DISCOUNT)
    val canNegotiate = cfg.enableWholesalePrice && SessionManager.can(AppAccess.EDIT_PRICE)
    val methods = remember(controller.activePayments, controller.selectedMember, cfg.enableKasbon) {
        PaymentMethod.entries.filter {
            (controller.activePayments.isEmpty() || it.id in controller.activePayments) &&
                (it != PaymentMethod.KASBON || (cfg.enableKasbon && controller.selectedMember != null))
        }
    }
    LaunchedEffect(methods) { if (methods.none { it.id == paymentMethod } && methods.isNotEmpty()) paymentMethod = methods.first().id }

    val paidLong = paidText.toLongOrNull() ?: 0L
    val change = (paidLong - total).coerceAtLeast(0L)
    val canPay = cart.isNotEmpty() && (paymentMethod != PaymentMethod.CASH.id || paidLong >= total)

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AppColors.card, titleContentColor = AppColors.ink),
                    title = {
                        Column {
                            Text("Ringkasan & Bayar", fontWeight = FontWeight.Bold)
                            if (cfg.enableTables && controller.tableNumber.isNotBlank()) {
                                Text("Meja ${controller.tableNumber}", style = MaterialTheme.typography.labelSmall, color = AppColors.brand)
                            }
                        }
                    },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) } }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        },
        bottomBar = {
            Surface(color = AppColors.card) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = AppSp.lg, vertical = AppSp.md),
                        horizontalArrangement = Arrangement.spacedBy(AppSp.sm)
                    ) {
                        if (cfg.enableOpenBill) {
                            OutlinedButton(
                                onClick = {
                                    controller.submitOrder(activeOutletId, activeOutletName, true, "", 0L) { saved ->
                                        if (cfg.enableKitchenTicket) {
                                            scope.launch {
                                                if (app.prefRepo.isAutoPrint()) {
                                                    val mac = app.prefRepo.getPrinterMac()
                                                    if (!ThermalPrinter.isConnected() && mac.isNotBlank()) ThermalPrinter.connect(ctx, mac)
                                                    if (ThermalPrinter.isConnected()) {
                                                        val items = app.orderRepo.itemsOf(saved.id)
                                                        ThermalPrinter.send(ReceiptFormatter.buildEscPosKitchenTicket(app.prefRepo, saved, items))
                                                    }
                                                }
                                            }
                                        }
                                        onSavedOpenBill()
                                    }
                                },
                                enabled = cart.isNotEmpty(),
                                shape = AppRd.card,
                                border = BorderStroke(1.dp, AppColors.border),
                                modifier = Modifier.weight(0.4f).height(52.dp)
                            ) { Text("Open Bill", color = AppColors.ink, fontWeight = FontWeight.SemiBold) }
                        }

                        Button(
                            onClick = { controller.submitOrder(activeOutletId, activeOutletName, false, paymentMethod, paidLong) { onPaid(it) } },
                            enabled = canPay,
                            shape = AppRd.card,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.brand),
                            modifier = Modifier.weight(if (cfg.enableOpenBill) 0.6f else 1f).height(52.dp)
                        ) { Text("Bayar • ${total.toRupiah()}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall.tabular()) }
                    }
                }
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(AppSp.lg),
            verticalArrangement = Arrangement.spacedBy(AppSp.md)
        ) {
            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg)) {
                        Text(
                            "PESANAN (${cart.sumOf { it.qty }.formatQty()} ITEM)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.inkMuted
                        )
                        Spacer(Modifier.height(AppSp.sm))
                        cart.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(Modifier.padding(vertical = AppSp.sm), thickness = 1.dp, color = AppColors.border)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable { editingLine = item }) {
                                    Text(item.name, fontWeight = FontWeight.SemiBold, color = AppColors.ink)
                                    val unitStr = if (cfg.enableUnits && item.unit.isNotBlank()) " ${item.unit}" else ""
                                    Text(
                                        "${item.unitPrice.toRupiah()} × ${item.qty.formatQty()}$unitStr = ${item.lineTotal.toRupiah()}",
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = if (item.isWholesaleApplied) AppColors.success else AppColors.inkMuted
                                    )
                                    if (item.isWholesaleApplied) {
                                        Text("Harga grosir aktif", style = MaterialTheme.typography.labelSmall, color = AppColors.success)
                                    } else if (item.manualUnitPrice != null && !item.isCustomAmount) {
                                        Text("Harga diubah manual", style = MaterialTheme.typography.labelSmall, color = AppColors.info)
                                    }
                                    if (item.note.isNotBlank()) {
                                        Text("Catatan: ${item.note}", style = MaterialTheme.typography.labelSmall, color = AppColors.brand)
                                    }
                                }
                                if (!item.isBundle && !item.isCustomAmount) {
                                    IconButton(onClick = { noteFor = item }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Default.EditNote, "Catatan", tint = AppColors.inkMuted, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                Surface(
                                    shape = AppRd.pill,
                                    color = AppColors.cardAlt,
                                    border = BorderStroke(1.dp, AppColors.border)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { controller.decrease(item.key) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Remove, null, Modifier.size(16.dp), tint = AppColors.ink)
                                        }
                                        Text(
                                            item.qty.formatQty(),
                                            style = MaterialTheme.typography.bodyMedium.tabular(),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clickable { editingLine = item }
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                        IconButton(onClick = {
                                            if (item.isBundle) controller.addBundle(item.bundle!!, item.picks)
                                            else if (item.product != null) controller.addProduct(item.product, stockMap[item.product.id], item.note)
                                            else controller.setQty(item.key, item.qty + 1.0)
                                        }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Add, null, Modifier.size(16.dp), tint = AppColors.ink)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        if (cfg.enableMembersPoints || canDiscount) {
                            Row(horizontalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                                if (cfg.enableMembersPoints) {
                                    OutlinedButton(
                                        onClick = { showMemberDlg = true },
                                        shape = AppRd.card,
                                        border = BorderStroke(1.dp, AppColors.border),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.PersonOutline, null, Modifier.size(16.dp), tint = AppColors.ink)
                                        Spacer(Modifier.width(6.dp))
                                        Text(controller.selectedMember?.name ?: "Pelanggan", maxLines = 1, color = AppColors.ink)
                                    }
                                }
                                if (canDiscount) {
                                    OutlinedButton(
                                        onClick = { showDiscountDlg = true },
                                        shape = AppRd.card,
                                        border = BorderStroke(1.dp, AppColors.border),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (disc > 0L) "Diskon -${disc.toRupiah()}" else "+ Diskon", color = if (disc > 0L) AppColors.danger else AppColors.ink)
                                    }
                                }
                            }
                        }

                        if (usablePts > 0) {
                            Surface(
                                color = AppColors.brandSoft,
                                shape = AppRd.card,
                                border = BorderStroke(1.dp, AppColors.brand.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = AppSp.md, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Tukar $usablePts poin member", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = AppColors.ink)
                                        Text("Potongan ${LoyaltyRules.pointsToRupiah(usablePts).toRupiah()}", style = MaterialTheme.typography.labelSmall.tabular(), color = AppColors.brandDark)
                                    }
                                    Switch(
                                        checked = controller.pointsToRedeem > 0,
                                        onCheckedChange = { on -> controller.pointsToRedeem = if (on) usablePts else 0 }
                                    )
                                }
                            }
                        }

                        if (canDiscount) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                                OutlinedTextField(
                                    value = voucherInput,
                                    onValueChange = { voucherInput = it.uppercase().take(20) },
                                    placeholder = { Text("Kode voucher") },
                                    singleLine = true,
                                    shape = AppRd.card,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { controller.applyVoucher(voucherInput, subtotal) },
                                    shape = AppRd.card,
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.ink),
                                    modifier = Modifier.height(52.dp)
                                ) { Text("Pakai") }
                            }
                            controller.voucherError?.let { Text(it, color = AppColors.danger, style = MaterialTheme.typography.labelSmall) }
                        }

                        HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                        SummaryRow("Subtotal", subtotal.toRupiah())
                        if (disc > 0L) SummaryRow("Diskon", "-${disc.toRupiah()}", AppColors.danger)
                        if (controller.voucherAmount > 0L) SummaryRow("Voucher (${controller.voucherCode})", "-${controller.voucherAmount.toRupiah()}", AppColors.danger)
                        if (ptsRp > 0L) SummaryRow("Tukar Poin (${controller.pointsToRedeem} pts)", "-${ptsRp.toRupiah()}", AppColors.danger)
                        if (taxAmt > 0L) SummaryRow("Pajak ${controller.taxPercent}%", taxAmt.toRupiah())
                        HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("TOTAL TAGIHAN", Modifier.weight(1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = AppColors.ink)
                            Text(total.toRupiah(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge.tabular(), color = AppColors.brand)
                        }
                    }
                }
            }

            item {
                CleanCard(Modifier.fillMaxWidth(), shape = AppRd.cardLg) {
                    Column(Modifier.padding(AppSp.lg), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                        Text(
                            "METODE PEMBAYARAN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.inkMuted
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                            items(methods) { m ->
                                CleanFilterPill(
                                    label = m.label,
                                    selected = paymentMethod == m.id,
                                    onClick = { paymentMethod = m.id }
                                )
                            }
                        }
                        if (paymentMethod == PaymentMethod.CASH.id) {
                            OutlinedTextField(
                                value = paidText,
                                onValueChange = { paidText = it.filter { c -> c.isDigit() }.take(11) },
                                label = { Text("Uang Diterima (Rp)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = AppRd.card,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val quick = remember(total) {
                                listOf(total, ((total + 4999L) / 5000L) * 5000L, 20_000L, 50_000L, 100_000L).distinct().filter { it >= total }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                                itemsIndexed(quick) { idx, v ->
                                    Surface(
                                        onClick = { paidText = v.toString() },
                                        shape = AppRd.pill,
                                        color = if (idx == 0) AppColors.brandSoft else AppColors.cardAlt,
                                        border = BorderStroke(1.dp, if (idx == 0) AppColors.brand.copy(alpha = 0.4f) else AppColors.border)
                                    ) {
                                        Text(
                                            if (idx == 0) "Pas • ${v.toRupiah()}" else v.toRupiah(),
                                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.labelMedium.tabular(),
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (idx == 0) AppColors.brandDark else AppColors.ink
                                        )
                                    }
                                }
                            }
                            Row(Modifier.padding(top = AppSp.xs)) {
                                Text("Kembalian", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = AppColors.inkMuted)
                                Text(change.toRupiah(), style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = AppColors.success)
                            }
                        }
                    }
                }
            }
        }
    }

    editingLine?.let { line ->
        EditCartLineDialog(
            item = line,
            allowDecimal = cfg.enableDecimalQty,
            canEditPrice = canNegotiate && !line.isBundle,
            stock = line.product?.let { stockMap[it.id] },
            onSave = { newQty, newPrice ->
                controller.setQty(line.key, newQty, line.product?.let { stockMap[it.id] })
                if (newPrice != null) controller.updateManualPrice(line.key, newPrice)
                editingLine = null
            },
            onRemove = {
                controller.remove(line.key)
                editingLine = null
            },
            onDismiss = { editingLine = null }
        )
    }

    noteFor?.let { line ->
        var txt by remember { mutableStateOf(line.note) }
        AlertDialog(
            onDismissRequest = { noteFor = null },
            containerColor = AppColors.card,
            title = { Text("Catatan • ${line.name}", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(txt, { txt = it }, label = { Text("cth: pedas, tanpa es") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { controller.updateNote(line.key, txt.trim()); noteFor = null }) { Text("Simpan", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { noteFor = null }) { Text("Batal") } }
        )
    }
    if (showDiscountDlg) {
        var t by remember { mutableStateOf(controller.discountType) }
        var v by remember { mutableStateOf(if (controller.discountValue > 0L) controller.discountValue.toString() else "") }
        AlertDialog(
            onDismissRequest = { showDiscountDlg = false },
            containerColor = AppColors.card,
            title = { Text("Atur Diskon", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                        listOf("NONE" to "Nol", "NOMINAL" to "Rp", "PERCENT" to "%").forEach { (k, l) ->
                            CleanFilterPill(label = l, selected = t == k, onClick = { t = k })
                        }
                    }
                    if (t != "NONE") OutlinedTextField(v, { v = it.filter { c -> c.isDigit() }.take(9) }, label = { Text("Nilai") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { controller.discountType = t; controller.discountValue = v.toLongOrNull() ?: 0L; showDiscountDlg = false }) { Text("Pakai", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showDiscountDlg = false }) { Text("Batal") } }
        )
    }
    if (showMemberDlg) {
        MemberPickDialog(members, onDismiss = { showMemberDlg = false }) { m ->
            controller.selectedMember = m
            controller.pointsToRedeem = 0
            showMemberDlg = false
        }
    }
}

@Composable
private fun EditCartLineDialog(
    item: CartItem,
    allowDecimal: Boolean,
    canEditPrice: Boolean,
    stock: OutletStockEntity?,
    onSave: (Double, Long?) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var qtyTxt by remember { mutableStateOf(item.qty.formatQty()) }
    var priceTxt by remember { mutableStateOf(item.unitPrice.toString()) }
    val presets = if (allowDecimal) listOf("0.5", "1", "1.5", "2", "5", "10") else listOf("1", "2", "5", "10", "20")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = { Text(item.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                if (item.product?.trackStock == true && stock != null) {
                    Text("Stok tersedia: ${stock.stockQty.formatQty()} ${item.unit}", style = MaterialTheme.typography.labelSmall, color = AppColors.inkMuted)
                }
                OutlinedTextField(
                    value = qtyTxt,
                    onValueChange = { raw ->
                        qtyTxt = if (allowDecimal) raw.filter { it.isDigit() || it == '.' }.take(7)
                        else raw.filter { it.isDigit() }.take(5)
                    },
                    label = { Text("Jumlah (${item.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number),
                    singleLine = true,
                    shape = AppRd.card,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    items(presets) { p ->
                        CleanFilterPill(label = p, selected = qtyTxt == p, onClick = { qtyTxt = p })
                    }
                }
                if (canEditPrice) {
                    OutlinedTextField(
                        value = priceTxt,
                        onValueChange = { priceTxt = it.filter { c -> c.isDigit() }.take(9) },
                        label = { Text("Harga Satuan / Nego (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppRd.card,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val q = qtyTxt.toDoubleOrNull() ?: item.qty
                val p = if (canEditPrice) priceTxt.toLongOrNull() else null
                val finalP = if (p != null && p != item.unitPrice) p else null
                onSave(q, finalP)
            }) { Text("Simpan", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) { Text("Hapus", color = AppColors.danger) }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        }
    )
}

@Composable
private fun SummaryRow(label: String, valStr: String, color: Color = AppColors.ink) {
    Row {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)
        Text(valStr, style = MaterialTheme.typography.bodySmall.tabular(), fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun MemberPickDialog(members: List<MemberEntity>, onDismiss: () -> Unit, onPick: (MemberEntity?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = { Text("Pilih Pelanggan", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                item { TextButton(onClick = { onPick(null) }) { Text("Tanpa Member / Umum", color = AppColors.brand, fontWeight = FontWeight.SemiBold) } }
                items(members, key = { it.id }) { m ->
                    ListItem(
                        headlineContent = { Text(m.name, fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text("${m.phone.ifBlank { "-" }} • ${m.points} pts • Kasbon: ${m.debt.toRupiah()}", style = MaterialTheme.typography.bodySmall.tabular()) },
                        modifier = Modifier.clickable { onPick(m) }
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
