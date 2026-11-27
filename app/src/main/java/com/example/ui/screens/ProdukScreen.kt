package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryColorEntity
import com.example.data.model.ProductUnitInput
import com.example.data.model.ProductWithUnits
import com.example.data.model.UserRole
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.resolveTagColor
import com.example.ui.theme.LocalAdimbaColors
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.formatFileStamp
import com.example.utils.formatRupiah
import com.example.utils.formatStockAmount

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProdukScreen(
    activeRole: UserRole,
    productsWithUnits: List<ProductWithUnits>,
    managedCategories: List<CategoryColorEntity>,
    categoryColorsMap: Map<String, Int>,
    searchQuery: String,
    categoryFilter: String,
    pendingStockDeltas: Map<Long, Int>,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onStageStockDelta: (Long, Int) -> Unit,
    onDiscardStockChanges: () -> Unit,
    onCommitStockChanges: () -> Unit,
    onSaveProduct: (
        existingId: Long?,
        name: String,
        sku: String,
        category: String,
        stock: Int,
        minStock: Int,
        imagePath: String,
        colorTagIndex: Int,
        units: List<ProductUnitInput>,
        stockScale: Int,
        onComplete: () -> Unit,
    ) -> Unit,
    onArchiveProduct: (Long) -> Unit,
    onSeedStarterCatalog: () -> Unit,
    onExportExcelUri: (Uri) -> Unit,
    onImportExcelUri: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canManageProducts = activeRole == UserRole.ADMIN || activeRole == UserRole.SO
    val adimbaColors = LocalAdimbaColors.current

    var editingProduct by remember { mutableStateOf<ProductWithUnits?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var productToArchive by remember { mutableStateOf<ProductWithUnits?>(null) }
    var showCommitStockConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) onExportExcelUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportExcelUri(uri)
    }

    val availableCategories = remember(managedCategories, productsWithUnits) {
        (managedCategories.map { it.categoryName } + productsWithUnits.map { it.product.category })
            .distinctBy { it.lowercase() }
    }

    val filtered = remember(productsWithUnits, searchQuery, categoryFilter) {
        productsWithUnits.filter { pw ->
            val p = pw.product
            val qMatch = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.sku.contains(searchQuery, ignoreCase = true)
            val cMatch = categoryFilter == "Semua" || p.category.equals(categoryFilter, ignoreCase = true)
            qMatch && cMatch
        }
    }

    val lowStockCount = remember(productsWithUnits) {
        productsWithUnits.count { it.product.stock <= it.product.minStock }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!canManageProducts) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = adimbaColors.warningContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Mode Baca Saja (Kasir): Penambahan, edit, dan penyesuaian stok hanya oleh Admin atau SO / Gudang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = adimbaColors.warning,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Stats + Excel Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Total Produk", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${productsWithUnits.size} SKU", style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp))
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (lowStockCount > 0) adimbaColors.warningContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Stok Menipis", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "$lowStockCount item",
                            style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 16.sp),
                            color = if (lowStockCount > 0) adimbaColors.warning else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (canManageProducts) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("Produk_ADIMBA_${formatFileStamp()}.xlsx") },
                        modifier = Modifier.weight(1f).testTag("produk_export_excel"),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export .xlsx")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/octet-stream",
                                )
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("produk_import_excel"),
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import .xlsx")
                    }
                }
            }

            if (pendingStockDeltas.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${pendingStockDeltas.size} produk mengalami perubahan stok cepat",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                "Simpan untuk menerapkan ke database.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        TextButton(onClick = onDiscardStockChanges) {
                            Text("Batal")
                        }
                        Button(
                            onClick = { showCommitStockConfirm = true },
                            modifier = Modifier.testTag("produk_commit_stock_button"),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Simpan")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Cari produk atau SKU...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Hapus Pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("produk_search_input"),
            )

            CategoryFilterRow(
                categories = availableCategories,
                selectedCategory = categoryFilter,
                categoryColorsMap = categoryColorsMap,
                onSelectCategory = onCategoryFilterChange,
            )

            if (productsWithUnits.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Belum Ada Produk", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Tambah produk manual, import Excel (.xlsx), atau muat katalog contoh retail.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (canManageProducts) {
                            OutlinedButton(onClick = onSeedStarterCatalog, modifier = Modifier.testTag("produk_seed_catalog")) {
                                Text("Muat Contoh Produk Retail")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(filtered, key = { it.product.id }) { pw ->
                        val p = pw.product
                        val delta = pendingStockDeltas[p.id] ?: 0
                        val scale = maxOf(1, p.stockScale)
                        val stagedStock = maxOf(0, p.stock + delta * scale)
                        val isLow = stagedStock <= p.minStock
                        val catColorIdx = categoryColorsMap[p.category.lowercase()] ?: p.colorTagIndex
                        val defaultUnit = pw.units.firstOrNull()?.unitName ?: "Pcs"

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (delta != 0) 1.5.dp else 1.dp,
                                color = if (delta != 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ProductThumbnail(
                                        name = p.name,
                                        imagePath = p.imagePath,
                                        colorTagIndex = catColorIdx,
                                        size = 46.dp,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = p.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${p.category} ${if (p.sku.isNotBlank()) "• ${p.sku}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = resolveTagColor(catColorIdx),
                                        )
                                    }
                                    if (canManageProducts) {
                                        IconButton(
                                            onClick = {
                                                editingProduct = pw
                                                showEditorSheet = true
                                            },
                                            modifier = Modifier.testTag("produk_edit_${p.id}"),
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit ${p.name}", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { productToArchive = pw },
                                            modifier = Modifier.testTag("produk_archive_${p.id}"),
                                        ) {
                                            Icon(
                                                Icons.Filled.Archive,
                                                contentDescription = "Arsipkan ${p.name}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    pw.units.forEach { u ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                        ) {
                                            Text(
                                                text = "${u.unitName}: ${formatRupiah(u.price)} (Beli ${formatRupiah(u.purchasePrice)})",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "Stok: ${formatStockAmount(stagedStock, scale)} $defaultUnit" +
                                                if (delta != 0) " (${if (delta > 0) "+$delta" else "$delta"})" else "",
                                            style = MonoNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                            color = if (isLow) adimbaColors.warning else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Min: ${formatStockAmount(p.minStock, scale)} $defaultUnit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (canManageProducts) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onStageStockDelta(p.id, -1) },
                                                modifier = Modifier.testTag("produk_stock_minus_${p.id}"),
                                            ) {
                                                Icon(Icons.Filled.Remove, contentDescription = "Kurangi Stok")
                                            }
                                            IconButton(
                                                onClick = { onStageStockDelta(p.id, +1) },
                                                modifier = Modifier.testTag("produk_stock_plus_${p.id}"),
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = "Tambah Stok")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canManageProducts) {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showEditorSheet = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("produk_fab_add"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Produk Baru")
            }
        }
    }

    if (showEditorSheet) {
        ProductEditorSheet(
            existingProduct = editingProduct,
            managedCategories = managedCategories,
            onSave = onSaveProduct,
            onDismiss = { showEditorSheet = false },
        )
    }

    if (productToArchive != null) {
        ConfirmDialog(
            title = "Arsipkan Produk?",
            message = "Produk \"${productToArchive!!.product.name}\" akan disembunyikan dari katalog aktif, namun histori nota tetap tersimpan.",
            confirmLabel = "Arsipkan",
            isDestructive = true,
            onConfirm = {
                onArchiveProduct(productToArchive!!.product.id)
                productToArchive = null
            },
            onDismiss = { productToArchive = null },
        )
    }

    if (showCommitStockConfirm) {
        ConfirmDialog(
            title = "Simpan Perubahan Stok?",
            message = "Terapkan perubahan stok untuk ${pendingStockDeltas.size} produk ke database?",
            confirmLabel = "Simpan Stok",
            onConfirm = {
                onCommitStockChanges()
                showCommitStockConfirm = false
            },
            onDismiss = { showCommitStockConfirm = false },
        )
    }
}
