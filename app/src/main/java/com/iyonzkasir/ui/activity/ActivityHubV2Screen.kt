package com.iyonzkasir.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.di.AppContainer

enum class ActivitySection(val label: String) {
    KITCHEN("Dapur"),
    ORDERS("Open Bill & Riwayat"),
    KASBON("Kasbon"),
    WEB("Order Web")
}

@Composable
fun ActivityHubV2Screen(
    app: AppContainer,
    initialSection: ActivitySection? = null,
    onResumeOpenBill: (String) -> Unit
) {
    val user by SessionManager.userState
    val cfg = BusinessConfigState.current
    val tabs = remember(user, cfg) {
        buildList {
            if (cfg.enableProcessBoard && SessionManager.can(AppAccess.KITCHEN)) add(ActivitySection.KITCHEN)
            if (SessionManager.can(AppAccess.ORDERS)) add(ActivitySection.ORDERS)
            if ((cfg.enableKasbon || cfg.enableMembersPoints) && SessionManager.can(AppAccess.KASBON)) add(ActivitySection.KASBON)
            if (SessionManager.can(AppAccess.WEB_ORDERS)) add(ActivitySection.WEB)
        }
    }
    var selected by remember(tabs, initialSection) {
        mutableStateOf(if (initialSection != null && initialSection in tabs) initialSection else tabs.firstOrNull())
    }

    Column(Modifier.fillMaxSize().background(AppColors.canvas)) {
        if (tabs.size > 1 && selected != null) {
            Surface(color = AppColors.card) {
                Column {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AppSp.md, vertical = AppSp.sm),
                        horizontalArrangement = Arrangement.spacedBy(AppSp.xs)
                    ) {
                        items(tabs) { sec ->
                            val lbl = when (sec) {
                                ActivitySection.KITCHEN -> cfg.processLabels().tabLabel
                                ActivitySection.ORDERS -> if (cfg.enableOpenBill) "Open Bill & Riwayat" else "Riwayat"
                                else -> sec.label
                            }
                            CleanFilterPill(
                                label = lbl,
                                selected = selected == sec,
                                onClick = { selected = sec }
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = AppColors.border)
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when (selected) {
                ActivitySection.KITCHEN -> KitchenV2Screen(app)
                ActivitySection.ORDERS -> OrdersHistoryV2Screen(app, onResumeOpenBill)
                ActivitySection.KASBON -> KasbonAndCrmV2Screen(app)
                ActivitySection.WEB -> WebOrdersV2Screen(app, onOrderAccepted = onResumeOpenBill)
                null -> EmptyPlaceholder(Icons.Default.Lock, "Tidak ada akses aktivitas")
            }
        }
    }
}
