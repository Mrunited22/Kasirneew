package com.iyonzkasir

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.OrderEntity
import com.iyonzkasir.di.AppContainer
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.iyonzkasir.hardware.ThermalPrinter
import com.iyonzkasir.hardware.WebOrderNotifier
import com.iyonzkasir.ui.activity.*
import com.iyonzkasir.ui.auth.*
import com.iyonzkasir.ui.home.HomeV2Screen
import com.iyonzkasir.ui.manage.*
import com.iyonzkasir.ui.pos.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class IyonzApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as IyonzApp).container
        setContent { IyonzAppTheme { IyonzRoot(container) } }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) ThermalPrinter.disconnect()
    }
}

@Composable
fun IyonzRoot(app: AppContainer) {
    val nav = rememberNavController()
    var ready by remember { mutableStateOf(false) }
    var startDest by remember { mutableStateOf("auth") }
    var showRestore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        app.loadInitialPreferences()
        val hasBiz = SessionManager.businessId.isNotBlank() && app.gateway.currentOwnerUid() != null
        startDest = if (hasBiz) "pin" else "auth"
        ready = true
    }

    if (!ready) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        return
    }

    NavHost(
        navController = nav,
        startDestination = startDest,
        enterTransition = { fadeIn(tween(150)) },
        exitTransition = { fadeOut(tween(150)) },
        popEnterTransition = { fadeIn(tween(150)) },
        popExitTransition = { fadeOut(tween(150)) }
    ) {
        composable("auth") {
            AuthEntryScreen(
                app = app,
                onAuthenticated = { isNew ->
                    if (isNew) nav.navigate("business_setup") { popUpTo(0) { inclusive = true } }
                    else nav.navigate("device_outlet") { popUpTo("auth") { inclusive = true } }
                },
                onOpenRestore = { showRestore = true }
            )
        }
        composable("business_setup") {
            BusinessSetupScreen(app) {
                nav.navigate("main") { popUpTo(0) { inclusive = true } }
            }
        }
        composable("device_outlet") {
            DeviceOutletPickerScreen(app) {
                nav.navigate("pin") { popUpTo("device_outlet") { inclusive = true } }
            }
        }
        composable("pin") {
            StaffPinScreen(app) {
                nav.navigate("main") { popUpTo(0) { inclusive = true } }
            }
        }
        composable("main") {
            MainShell(
                app = app,
                onSwitchUser = {
                    app.stopRealtimeListeners()
                    nav.navigate("pin") { popUpTo(0) { inclusive = true } }
                },
                onLogoutBusiness = {
                    nav.navigate("auth") { popUpTo(0) { inclusive = true } }
                }
            )
        }
    }

    if (showRestore) RestoreFromAuthDialog { showRestore = false }
}

@Composable
private fun RestoreFromAuthDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pwd by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pickedUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.card,
        title = { Text("Pulihkan Backup (.iyonz)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (pickedUri == null) "Pilih File Backup" else "File Dipilih ✓")
                }
                if (pickedUri != null) {
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        label = { Text("Password Backup") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppColors.brand) }
            }
        },
        confirmButton = {
            TextButton(enabled = pickedUri != null && pwd.length >= 6, onClick = {
                scope.launch {
                    val res = ctx.contentResolver.openInputStream(pickedUri!!)?.use {
                        V2BackupHelper.restore(ctx, pwd, it)
                    } ?: Result.failure(Exception("Gagal membuka file"))
                    if (res.isSuccess) {
                        msg = "Berhasil! Memulai ulang..."
                        delay(800); V2BackupHelper.restartApp(ctx)
                    } else msg = res.exceptionOrNull()?.message ?: "Gagal memulihkan"
                }
            }) { Text("Pulihkan", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

private data class ShellBarTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badge: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(app: AppContainer, onSwitchUser: () -> Unit, onLogoutBusiness: () -> Unit) {
    val ctx = LocalContext.current
    val user by SessionManager.userState
    val cfg = BusinessConfigState.current
    val shellNav = rememberNavController()
    val posController = remember(app) { PosV2Controller(app) }
    var activitySection by remember { mutableStateOf<ActivitySection?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        app.startRealtimeListeners()
        app.triggerSyncInBackground()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val webBanner by WebOrderNotifier.bannerAlert.collectAsState()
    LaunchedEffect(user) { if (user == null) onSwitchUser() }

    val canHome = SessionManager.can(AppAccess.HOME)
    val canPos = SessionManager.can(AppAccess.POS)
    val canAct = (cfg.enableProcessBoard && SessionManager.can(AppAccess.KITCHEN)) ||
        SessionManager.can(AppAccess.ORDERS) ||
        ((cfg.enableKasbon || cfg.enableMembersPoints) && SessionManager.can(AppAccess.KASBON)) ||
        SessionManager.can(AppAccess.WEB_ORDERS)
    val canReport = SessionManager.can(AppAccess.REPORT)
    val canManage = SessionManager.canAny(
        AppAccess.MENU_MGMT, AppAccess.STOCK, AppAccess.EXPENSE, AppAccess.REPORT,
        AppAccess.SHIFT, AppAccess.MANAGE_TEAM, AppAccess.WEB_ORDERS, AppAccess.SETTINGS
    ) || SessionManager.isOwner()

    val startTab = when {
        canHome -> "tab_home"
        canPos -> "tab_pos"
        canAct -> "tab_activity"
        canReport -> "tab_report"
        else -> "tab_manage"
    }
    val tabRoutes = setOf("tab_home", "tab_pos", "tab_activity", "tab_report", "tab_manage")
    val backStack by shellNav.currentBackStackEntryAsState()
    val curRoute = backStack?.destination?.route
    val pendingWeb by app.orderRepo.observePendingWebCount(SessionManager.viewingOutletId.ifBlank { "ALL" }).collectAsState(initial = 0)

    fun goTab(route: String) {
        if (route == "tab_activity") activitySection = null
        shellNav.navigate(route) { popUpTo(startTab); launchSingleTop = true }
    }

    Scaffold(
        containerColor = AppColors.canvas,
        topBar = {
            if (!canHome && !canManage && curRoute in tabRoutes) {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = AppColors.card,
                            titleContentColor = AppColors.ink
                        ),
                        title = { Text(user?.name ?: "iyonzkasir", fontWeight = FontWeight.Bold) },
                        actions = {
                            TextButton(onClick = { SessionManager.logoutStaff(ctx); onSwitchUser() }) {
                                Text("Ganti Akun", color = AppColors.brand, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                }
            }
        },
        bottomBar = {
            if (curRoute in tabRoutes) {
                val leftTabs = buildList {
                    if (canHome) add(ShellBarTab("tab_home", "Beranda", Icons.Default.Home))
                    if (canAct) {
                        val b = if (SessionManager.can(AppAccess.WEB_ORDERS)) pendingWeb else 0
                        add(ShellBarTab("tab_activity", "Aktivitas", Icons.Default.ReceiptLong, b))
                    }
                }
                val rightTabs = buildList {
                    if (canReport) add(ShellBarTab("tab_report", "Laporan", Icons.Default.BarChart))
                    if (canManage) add(ShellBarTab("tab_manage", "Kelola", Icons.Default.Tune))
                }

                if (canPos) {
                    RaisedCenterBottomBar(
                        leftTabs = leftTabs,
                        rightTabs = rightTabs,
                        currentRoute = curRoute,
                        onSelectTab = ::goTab,
                        onOpenPos = { goTab("tab_pos") }
                    )
                } else {
                    val flat = leftTabs + rightTabs
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                        NavigationBar(containerColor = AppColors.card, tonalElevation = 0.dp) {
                            flat.forEach { t ->
                                val sel = curRoute == t.route
                                NavigationBarItem(
                                    selected = sel,
                                    onClick = { goTab(t.route) },
                                    icon = {
                                        if (t.badge > 0) {
                                            BadgedBox(badge = { Badge(containerColor = AppColors.brand) { Text("${t.badge}") } }) {
                                                Icon(t.icon, null)
                                            }
                                        } else Icon(t.icon, null)
                                    },
                                    label = { Text(t.label, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal) }
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
        NavHost(
            navController = shellNav,
            startDestination = startTab,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(110)) },
            exitTransition = { fadeOut(tween(110)) },
            popEnterTransition = { fadeIn(tween(110)) },
            popExitTransition = { fadeOut(tween(110)) }
        ) {
            composable("tab_home") {
                HomeV2Screen(
                    app = app,
                    onOpenPos = { goTab("tab_pos") },
                    onOpenKitchen = { activitySection = ActivitySection.KITCHEN; shellNav.navigate("tab_activity") { popUpTo(startTab); launchSingleTop = true } },
                    onOpenOpenBills = { activitySection = ActivitySection.ORDERS; shellNav.navigate("tab_activity") { popUpTo(startTab); launchSingleTop = true } },
                    onOpenExpense = { shellNav.navigate("manage_expense") },
                    onOpenKasbon = { activitySection = ActivitySection.KASBON; shellNav.navigate("tab_activity") { popUpTo(startTab); launchSingleTop = true } },
                    onOpenWebOrders = { activitySection = ActivitySection.WEB; shellNav.navigate("tab_activity") { popUpTo(startTab); launchSingleTop = true } },
                    onOpenReport = { if (canReport) goTab("tab_report") else shellNav.navigate("manage_report") },
                    onOpenStock = { shellNav.navigate("manage_catalog/2") },
                    onOpenShift = { shellNav.navigate("manage_shift") },
                    onOpenNoteImport = { shellNav.navigate("manage_note_import") },
                    onSwitchUser = { SessionManager.logoutStaff(ctx); onSwitchUser() }
                )
            }
            composable("tab_pos") {
                PosV2Screen(app, posController, onOpenCart = { shellNav.navigate("pos_checkout") })
            }
            composable("tab_activity") {
                ActivityHubV2Screen(app, initialSection = activitySection) { orderId ->
                    posController.loadOpenBill(orderId); shellNav.navigate("pos_checkout")
                }
            }
            composable("tab_report") {
                ReportV2Screen(app, showBack = false) { goTab("tab_home") }
            }
            composable("tab_manage") {
                ManageHubV2Screen(
                    app = app,
                    onOpenBusinessSettings = { shellNav.navigate("manage_business_settings") },
                    onOpenCatalog = { tab -> shellNav.navigate("manage_catalog/$tab") },
                    onOpenNoteImport = { shellNav.navigate("manage_note_import") },
                    onOpenBundles = { shellNav.navigate("manage_bundles") },
                    onOpenExpense = { shellNav.navigate("manage_expense") },
                    onOpenReport = { shellNav.navigate("manage_report") },
                    onOpenShift = { shellNav.navigate("manage_shift") },
                    onOpenTeam = { shellNav.navigate("manage_team") },
                    onOpenWebStore = { shellNav.navigate("manage_web_store") },
                    onOpenPrinter = { shellNav.navigate("manage_printer") },
                    onOpenThemeBackup = { shellNav.navigate("manage_theme_backup") },
                    onOpenAudit = { shellNav.navigate("manage_audit") },
                    onSwitchUser = { SessionManager.logoutStaff(ctx); onSwitchUser() },
                    onLogoutBusiness = onLogoutBusiness
                )
            }
            composable("pos_checkout") {
                PosCheckoutScreen(
                    app = app, controller = posController,
                    onBack = { shellNav.popBackStack() },
                    onPaid = { order ->
                        shellNav.navigate("pos_success/${order.id}") { popUpTo("pos_checkout") { inclusive = true } }
                    },
                    onSavedOpenBill = { shellNav.popBackStack() }
                )
            }
            composable("pos_success/{orderId}", arguments = listOf(navArgument("orderId") { type = NavType.StringType })) { e ->
                val orderId = e.arguments?.getString("orderId").orEmpty()
                var order by remember(orderId) { mutableStateOf<OrderEntity?>(null) }
                LaunchedEffect(orderId) { order = app.orderRepo.getOrder(orderId) }
                order?.let { OrderSuccessV2Screen(app, it) { shellNav.popBackStack() } }
            }
            composable("manage_business_settings") { BusinessSettingsScreen(app) { shellNav.popBackStack() } }
            composable("manage_catalog/{tab}", arguments = listOf(navArgument("tab") { type = NavType.IntType })) { e ->
                CatalogManageV2Screen(
                    app = app,
                    initialTab = e.arguments?.getInt("tab") ?: 0,
                    onOpenNoteImport = { shellNav.navigate("manage_note_import") },
                    onBack = { shellNav.popBackStack() }
                )
            }
            composable("manage_note_import") { NoteImportScreen(app) { shellNav.popBackStack() } }
            composable("manage_bundles") { BundleManageV2Screen(app) { shellNav.popBackStack() } }
            composable("manage_expense") { ExpenseV2Screen(app) { shellNav.popBackStack() } }
            composable("manage_report") { ReportV2Screen(app, showBack = true) { shellNav.popBackStack() } }
            composable("manage_shift") { ShiftV2Screen(app) { shellNav.popBackStack() } }
            composable("manage_team") { TeamManageV2Screen(app) { shellNav.popBackStack() } }
            composable("manage_web_store") { WebStoreV2Screen(app) { shellNav.popBackStack() } }
            composable("manage_printer") { PrinterAndReceiptV2Screen(app) { shellNav.popBackStack() } }
            composable("manage_theme_backup") { ThemeAndBackupV2Screen(app) { shellNav.popBackStack() } }
            composable("manage_audit") { AuditLogV2Screen(app) { shellNav.popBackStack() } }
        }
        webBanner?.let { alert ->
            if (SessionManager.can(AppAccess.WEB_ORDERS)) {
                CleanCard(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(AppSp.md),
                    shape = AppRd.cardLg,
                    containerColor = AppColors.brand,
                    borderColor = AppColors.brandDark,
                    shadowElevation = 6.dp
                ) {
                    Row(Modifier.padding(horizontal = AppSp.md, vertical = AppSp.sm), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, null, tint = Color.White)
                        Spacer(Modifier.width(AppSp.sm))
                        Column(Modifier.weight(1f)) {
                            Text("Pesanan Online Baru!", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(
                                "${alert.customerName} • ${alert.total.toRupiah()}" + if (alert.tableNumber.isNotBlank()) " • Meja ${alert.tableNumber}" else "",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = Color.White
                            )
                        }
                        TextButton(onClick = {
                            WebOrderNotifier.dismissBanner()
                            activitySection = ActivitySection.WEB
                            shellNav.navigate("tab_activity") { popUpTo(startTab); launchSingleTop = true }
                        }) { Text("Lihat", color = Color.White, fontWeight = FontWeight.Bold) }
                        IconButton(onClick = { WebOrderNotifier.dismissBanner() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun RaisedCenterBottomBar(
    leftTabs: List<ShellBarTab>,
    rightTabs: List<ShellBarTab>,
    currentRoute: String?,
    onSelectTab: (String) -> Unit,
    onOpenPos: () -> Unit
) {
    val isPosActive = currentRoute == "tab_pos"
    val brand = AppColors.brand

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(82.dp)
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = AppColors.card,
            border = BorderStroke(1.dp, AppColors.border),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                leftTabs.forEach { t ->
                    BottomBarSlot(t, currentRoute == t.route, Modifier.weight(1f)) { onSelectTab(t.route) }
                }
                // Ruang tengah di bawah tombol Kasir timbul
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        "Kasir",
                        modifier = Modifier.padding(bottom = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isPosActive) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isPosActive) brand else AppColors.inkMuted
                    )
                }
                rightTabs.forEach { t ->
                    BottomBarSlot(t, currentRoute == t.route, Modifier.weight(1f)) { onSelectTab(t.route) }
                }
            }
        }

        // Tombol Tengah Timbul "Kasir"
        Surface(
            onClick = onOpenPos,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(58.dp),
            shape = CircleShape,
            color = if (isPosActive) brand else AppColors.card,
            border = BorderStroke(2.dp, if (isPosActive) AppColors.card else AppColors.border),
            shadowElevation = 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                val ringColor = if (isPosActive) Color.White.copy(alpha = 0.16f) else brand.copy(alpha = 0.10f)
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(ringColor, radius = size.width * 0.34f, style = Stroke(width = 4.dp.toPx()))
                }
                Icon(
                    Icons.Default.PointOfSale,
                    contentDescription = "Kasir",
                    tint = if (isPosActive) Color.White else brand,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomBarSlot(
    tab: ShellBarTab,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tint = if (selected) AppColors.brand else AppColors.inkMuted
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (tab.badge > 0) {
            BadgedBox(badge = { Badge(containerColor = AppColors.brand) { Text("${tab.badge}") } }) {
                Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
            }
        } else {
            Icon(tab.icon, contentDescription = tab.label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1
        )
    }
}
