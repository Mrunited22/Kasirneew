package com.iyonzkasir.ui.manage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iyonzkasir.core.*
import com.iyonzkasir.data.local.*
import com.iyonzkasir.di.AppContainer
import kotlinx.coroutines.launch

@Composable
fun SembakoPresetDialog(
    app: AppContainer,
    existingCategories: List<CategoryEntity>,
    existingProducts: List<ProductEntity>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val existingNames = remember(existingProducts) {
        existingProducts.map { it.name.trim().lowercase() }.toSet()
    }
    var selectedCat by remember { mutableStateOf<String?>(null) }
    var trackStockDefault by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    var pickedNames by remember(existingNames) {
        mutableStateOf(
            SembakoPresetData.items
                .filter { it.name.trim().lowercase() !in existingNames }
                .map { it.name }
                .toSet()
        )
    }

    val visibleItems = remember(selectedCat) {
        if (selectedCat == null) SembakoPresetData.items
        else SembakoPresetData.items.filter { it.categoryName == selectedCat }
    }

    val newSelectableCount = pickedNames.count { n -> n.trim().lowercase() !in existingNames }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = AppColors.card,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storefront, null, tint = AppColors.brand)
                Spacer(Modifier.width(AppSp.sm))
                Text("Template Warung Sembako", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(AppSp.sm)) {
                Text(
                    "Centang barang yang ingin dimasukkan ke katalog. Harga bisa langsung diubah nanti.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.inkMuted
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    item { CleanFilterPill("Semua", selectedCat == null, { selectedCat = null }) }
                    items(SembakoPresetData.categories, key = { it.name }) { c ->
                        CleanFilterPill("${c.icon} ${c.name}", selectedCat == c.name, { selectedCat = c.name })
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSp.xs)) {
                    TextButton(
                        onClick = {
                            val add = visibleItems.filter { it.name.trim().lowercase() !in existingNames }.map { it.name }.toSet()
                            pickedNames = pickedNames + add
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) { Text("Pilih Semua", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }

                    TextButton(
                        onClick = {
                            val rem = visibleItems.map { it.name }.toSet()
                            pickedNames = pickedNames - rem
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) { Text("Kosongkan", style = MaterialTheme.typography.labelMedium, color = AppColors.inkMuted) }

                    Spacer(Modifier.weight(1f))
                    Text("Stok", style = MaterialTheme.typography.labelSmall, color = AppColors.inkMuted)
                    Switch(checked = trackStockDefault, onCheckedChange = { trackStockDefault = it })
                }

                HorizontalDivider(thickness = 1.dp, color = AppColors.border)

                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(visibleItems, key = { it.name }) { item ->
                        val alreadyExists = item.name.trim().lowercase() in existingNames
                        val checked = !alreadyExists && item.name in pickedNames
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !alreadyExists && !busy) {
                                pickedNames = if (checked) pickedNames - item.name else pickedNames + item.name
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked || alreadyExists,
                                enabled = !alreadyExists && !busy,
                                onCheckedChange = null
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (alreadyExists) AppColors.inkMuted else AppColors.ink
                                )
                                Text(
                                    if (alreadyExists) "Sudah ada di katalog" else "${item.categoryName} • ${item.defaultSellPrice.toRupiah()}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = if (alreadyExists) AppColors.success else AppColors.inkMuted
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && newSelectableCount > 0,
                onClick = {
                    busy = true
                    scope.launch {
                        val catMap = existingCategories.associateBy { it.name.trim().lowercase() }.toMutableMap()
                        val chosen = SembakoPresetData.items.filter {
                            it.name in pickedNames && it.name.trim().lowercase() !in existingNames
                        }
                        chosen.map { it.categoryName }.distinct().forEach { cName ->
                            val key = cName.trim().lowercase()
                            if (key !in catMap) {
                                val presetCat = SembakoPresetData.categories.firstOrNull { it.name == cName }
                                val newCat = CategoryEntity(
                                    id = newUuid(),
                                    businessId = SessionManager.businessId,
                                    name = cName,
                                    colorHex = presetCat?.colorHex ?: CATEGORY_COLORS.first()
                                )
                                app.catalogRepo.saveCategory(newCat)
                                catMap[key] = newCat
                            }
                        }
                        chosen.forEach { item ->
                            val cat = catMap[item.categoryName.trim().lowercase()]
                            val prod = ProductEntity(
                                id = newUuid(),
                                businessId = SessionManager.businessId,
                                name = item.name,
                                categoryId = cat?.id ?: "",
                                categoryName = cat?.name ?: item.categoryName,
                                sellPrice = item.defaultSellPrice,
                                costPrice = item.defaultCostPrice,
                                barcode = item.barcode,
                                trackStock = trackStockDefault && item.trackStock
                            )
                            app.catalogRepo.saveProduct(prod)
                        }
                        app.triggerSyncInBackground()
                        busy = false
                        onDismiss()
                    }
                }
            ) {
                Text(if (busy) "Menyimpan..." else "Tambah ($newSelectableCount)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Batal") }
        }
    )
}
