package com.iyonzkasir.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.StaffEntity
import com.iyonzkasir.data.repo.PinVerifyResult
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffPinScreen(app: AppContainer, onLoggedIn: (StaffEntity) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val deviceOutlet = SessionManager.deviceOutletId.ifBlank { "ALL" }
    val staffList by app.teamRepo.observeStaffForOutlet(deviceOutlet).collectAsState(initial = emptyList())

    var selected by remember { mutableStateOf<StaffEntity?>(null) }
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lockSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(staffList) {
        if (staffList.isNotEmpty() && !app.teamRepo.hasActiveEmployees()) {
            val owner = staffList.firstOrNull { it.isOwner }
            if (owner != null) {
                SessionManager.loginStaff(ctx, owner.toSessionUser())
                onLoggedIn(owner)
            }
        }
    }

    LaunchedEffect(selected, lockSeconds) {
        if (selected != null && lockSeconds > 0) {
            delay(1000)
            lockSeconds = PinLockGuard.remainingLockSeconds(ctx, selected!!.id)
            if (lockSeconds == 0) errorMsg = null
        }
    }

    fun submitPin(staff: StaffEntity) {
        if (pin.length < 4 || lockSeconds > 0) return
        scope.launch {
            when (val res = app.teamRepo.verifyPin(ctx, staff, pin)) {
                is PinVerifyResult.Success -> {
                    SessionManager.loginStaff(ctx, staff.toSessionUser())
                    onLoggedIn(staff)
                }
                is PinVerifyResult.Wrong -> {
                    errorMsg = "PIN salah (${res.attempts}/5)"
                    pin = ""
                }
                is PinVerifyResult.Locked -> {
                    lockSeconds = res.secondsLeft
                    errorMsg = "Terlalu banyak percobaan. Tunggu ${res.secondsLeft} detik"
                    pin = ""
                }
            }
        }
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AppColors.card,
                        titleContentColor = AppColors.ink
                    ),
                    navigationIcon = {
                        if (selected != null) {
                            IconButton(onClick = { selected = null; pin = ""; errorMsg = null }) {
                                Icon(Icons.Default.ArrowBack, null)
                            }
                        }
                    },
                    title = {
                        Text(
                            if (selected == null) "Pilih Pengguna" else "Masukkan PIN",
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
                HorizontalDivider(thickness = 1.dp, color = AppColors.border)
            }
        }
    ) { pad ->
        val cur = selected
        if (cur == null) {
            Column(Modifier.padding(pad).fillMaxSize().padding(AppSp.lg)) {
                Text(
                    "Siapa yang bertugas?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.ink
                )
                Text(
                    "Ketuk profil untuk masuk ke shift kasir atau dapur",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.inkMuted
                )
                Spacer(Modifier.height(AppSp.lg))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(AppSp.md),
                    verticalArrangement = Arrangement.spacedBy(AppSp.md)
                ) {
                    items(staffList, key = { it.id }) { s ->
                        CleanCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppRd.cardLg,
                            onClick = {
                                if (s.isOwner && s.pinHash.isBlank()) {
                                    SessionManager.loginStaff(ctx, s.toSessionUser())
                                    onLoggedIn(s)
                                } else {
                                    selected = s; pin = ""
                                    lockSeconds = PinLockGuard.remainingLockSeconds(ctx, s.id)
                                    errorMsg = if (lockSeconds > 0) "Tunggu $lockSeconds detik lagi" else null
                                }
                            }
                        ) {
                            Column(
                                Modifier.padding(AppSp.lg).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    modifier = Modifier.size(52.dp),
                                    shape = CircleShape,
                                    color = if (s.isOwner) AppColors.brandSoft else AppColors.cardAlt,
                                    border = BorderStroke(1.dp, if (s.isOwner) AppColors.brand.copy(alpha = 0.35f) else AppColors.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            s.name.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (s.isOwner) AppColors.brand else AppColors.ink
                                        )
                                    }
                                }
                                Spacer(Modifier.height(AppSp.md))
                                Text(s.name, fontWeight = FontWeight.Bold, color = AppColors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(s.jobTitle, style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                Modifier.padding(pad).fillMaxSize().padding(horizontal = AppSp.xl, vertical = AppSp.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(AppSp.sm))
                Surface(
                    modifier = Modifier.size(64.dp),
                    shape = CircleShape,
                    color = AppColors.cardAlt,
                    border = BorderStroke(1.dp, AppColors.border)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(cur.name.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = AppColors.ink)
                    }
                }
                Spacer(Modifier.height(AppSp.sm))
                Text(cur.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AppColors.ink)
                Text("${cur.jobTitle} • PIN 4–6 digit", style = MaterialTheme.typography.bodySmall, color = AppColors.inkMuted)

                Spacer(Modifier.height(AppSp.xl))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(6) { idx ->
                        val filled = idx < pin.length
                        Box(
                            Modifier.size(14.dp).clip(CircleShape)
                                .background(if (filled) AppColors.brand else AppColors.border)
                        )
                    }
                }

                Box(Modifier.height(36.dp), contentAlignment = Alignment.Center) {
                    errorMsg?.let {
                        Text(it, color = AppColors.danger, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
                    }
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("⌫", "0", "✓")
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { key ->
                                val isConfirm = key == "✓"
                                val isBack = key == "⌫"
                                val confirmReady = isConfirm && pin.length >= 4 && lockSeconds == 0
                                val enabled = lockSeconds == 0 && (!isConfirm || pin.length >= 4)

                                Surface(
                                    modifier = Modifier.size(72.dp),
                                    shape = CircleShape,
                                    color = when {
                                        confirmReady -> AppColors.brand
                                        isConfirm -> AppColors.cardAlt
                                        isBack -> AppColors.cardAlt
                                        else -> AppColors.card
                                    },
                                    border = if (confirmReady) null else BorderStroke(1.dp, AppColors.border)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().clickable(enabled = enabled) {
                                            when (key) {
                                                "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                                "✓" -> submitPin(cur)
                                                else -> if (pin.length < 6) {
                                                    pin += key; errorMsg = null
                                                }
                                            }
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when (key) {
                                            "⌫" -> Icon(Icons.Default.Backspace, null, modifier = Modifier.size(22.dp), tint = AppColors.inkMuted)
                                            "✓" -> Icon(Icons.Default.Check, null, modifier = Modifier.size(26.dp), tint = if (confirmReady) Color.White else AppColors.inkMuted)
                                            else -> Text(key, style = MaterialTheme.typography.headlineSmall.tabular(), fontWeight = FontWeight.SemiBold, color = AppColors.ink)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))
                TextButton(onClick = { selected = null; pin = ""; errorMsg = null }) {
                    Text("Ganti Pengguna", color = AppColors.inkMuted, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
