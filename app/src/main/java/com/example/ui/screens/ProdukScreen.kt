package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.data.local.entity.UserRole
import com.example.data.repository.ProductUnitInput
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.CurrencyFormatter
import java.util.Locale

@Composable
fun ProdukScreen(
    products: List<ProductWithUnits>,
    categoryColors: Map<String, Int>,
    managedCategoryNames: List<String> = emptyList(),
    activeRole: UserRole = UserRole.ADMIN,
    openAddImmediately: Boolean,
    onConsumeOpenAdd: () -> Unit,
    onSaveProduct: (
        existingId: Long?,
        name: String,
        sku: String,
        category: String,
        purchasePrice: Long,
        stock: Int,
        minStock: Int,
        imagePath: String,
        colorTagIndex: Int,
        units: List<ProductUnitInput>,
        stockScale: Int
    ) -> Unit,
    onCommitStockChanges: (Map<Long, Int>) -> Unit,
    onArchiveProduct: (ProductEntity) -> Unit,
    onExportExcel: (Uri) -> Unit,
    onImportExcel: (Uri) -> Unit,
    onSeedStarterCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canModifyProducts = activeRole != UserRole.KASIR
    var searchQuery by remember { mutableStateOf("") }
    var onlyLowStock by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductWithUnits?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var productToDelete by remember { mutableStateOf<ProductEntity?>(null) }
    var pendingStockDeltas by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var showCommitStockDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            pendingStockDeltas = emptyMap()
        }
    }

    val exportExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) onExportExcel(uri)
    }

    val importExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportExcel(uri)
    }

    LaunchedEffect(openAddImmediately, canModifyProducts) {
        if (openAddImmediately) {
            if (canModifyProducts) {
                editingProduct = null
                showEditorSheet = true
            }
            onConsumeOpenAdd()
        }
    }

    val lowStockCount = remember(products) { products.count { it.product.stock <= it.product.minStock } }
    val totalUnits = remember(products) {
        products.sumOf { it.product.stock / it.product.stockScale.coerceAtLeast(1) }
    }

    val filtered = remember(products, searchQuery, onlyLowStock) {
        val q = searchQuery.trim()
        products.filter { item ->
            val p = item.product
            val matchQuery = q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.sku.contains(q, ignoreCase = true) ||
                p.category.contains(q, ignoreCase = true)
            val matchStock = !onlyLowStock || p.stock <= p.minStock
            matchQuery && matchStock
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canModifyProducts) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showEditorSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = "Tambah Produk")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InventoryStatCard(
                    label = "Total Produk",
                    value = products.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                InventoryStatCard(
                    label = "Total Stok",
                    value = totalUnits.toString(),
                    modifier = Modifier.weight(1f)
                )
                InventoryStatCard(
                    label = "Stok Menipis",
                    value = lowStockCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val stamp = CurrencyFormatter.formatFileStamp()
                        exportExcelLauncher.launch("Audit_Produk_ADIMBA_$stamp.xlsx")
                    },
                    enabled = products.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("export_excel_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ekspor Excel", maxLines = 1)
                }

                if (canModifyProducts) {
                    OutlinedButton(
                        onClick = {
                            importExcelLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-excel",
                                    "*/*"
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("import_excel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Impor Excel", maxLines = 1)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari produk, kategori, SKU…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Hapus")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("produk_search_input")
                )

                FilterChip(
                    selected = onlyLowStock,
                    onClick = { onlyLowStock = !onlyLowStock },
                    label = { Text("Menipis") },
                    leadingIcon = if (onlyLowStock) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier.testTag("filter_low_stock_chip")
                )
            }

            if (pendingStockDeltas.isNotEmpty() && canModifyProducts) {
                QuickStockPendingBanner(
                    changedCount = pendingStockDeltas.size,
                    onCancel = { pendingStockDeltas = emptyMap() },
                    onSaveClick = { showCommitStockDialog = true }
                )
            }

            if (products.isEmpty()) {
                EmptyProductsState(
                    canModifyProducts = canModifyProducts,
                    onSeedStarterCatalog = onSeedStarterCatalog
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filtered, key = { it.product.id }) { item ->
                        val catColorIdx = categoryColors[item.product.category.lowercase(Locale.ROOT)]
                            ?: item.product.colorTagIndex
                        val pendingDelta = pendingStockDeltas[item.product.id] ?: 0
                        ProductInventoryRow(
                            productWithUnits = item,
                            categoryColorIndex = catColorIdx,
                            pendingDelta = pendingDelta,
                            canModify = canModifyProducts,
                            onIncrementStock = {
                                val nextDelta = (pendingStockDeltas[item.product.id] ?: 0) + 1
                                pendingStockDeltas = if (nextDelta == 0) {
                                    pendingStockDeltas - item.product.id
                                } else {
                                    pendingStockDeltas + (item.product.id to nextDelta)
                                }
                            },
                            onDecrementStock = {
                                val scale = item.product.stockScale.coerceAtLeast(1)
                                val currentDelta = pendingStockDeltas[item.product.id] ?: 0
                                val currentEffective = item.product.stock + currentDelta * scale
                                if (currentEffective > 0) {
                                    val nextDelta = currentDelta - 1
                                    pendingStockDeltas = if (nextDelta == 0) {
                                        pendingStockDeltas - item.product.id
                                    } else {
                                        pendingStockDeltas + (item.product.id to nextDelta)
                                    }
                                }
                            },
                            onEdit = {
                                editingProduct = item
                                showEditorSheet = true
                            },
                            onDelete = { productToDelete = item.product }
                        )
                    }
                }
            }
        }
    }

    if (showEditorSheet && canModifyProducts) {
        val existingCategories = remember(products, managedCategoryNames) {
            (managedCategoryNames + products.map { it.product.category })
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase(Locale.ROOT) }
        }
        ProductEditorSheet(
            initialProduct = editingProduct,
            categoryColors = categoryColors,
            existingCategories = existingCategories,
            onSave = { name, sku, category, purchasePrice, stock, minStock, imagePath, colorIdx, unitInputs, stockScale ->
                editingProduct?.product?.id?.let { editedId ->
                    pendingStockDeltas = pendingStockDeltas - editedId
                }
                onSaveProduct(
                    editingProduct?.product?.id,
                    name,
                    sku,
                    category,
                    purchasePrice,
                    stock,
                    minStock,
                    imagePath,
                    colorIdx,
                    unitInputs,
                    stockScale
                )
                showEditorSheet = false
            },
            onDismiss = { showEditorSheet = false }
        )
    }

    if (showCommitStockDialog && pendingStockDeltas.isNotEmpty()) {
        val summaryLines = remember(showCommitStockDialog, pendingStockDeltas, products) {
            val productMap = products.associateBy { it.product.id }
            pendingStockDeltas.entries.mapNotNull { (pid, delta) ->
                val pw = productMap[pid] ?: return@mapNotNull null
                val scale = pw.product.stockScale.coerceAtLeast(1)
                val newStock = (pw.product.stock + delta * scale).coerceAtLeast(0)
                val sign = if (delta > 0) "+$delta" else "$delta"
                "• ${pw.product.name}: ${CurrencyFormatter.formatStockAmount(pw.product.stock, scale)} -> ${CurrencyFormatter.formatStockAmount(newStock, scale)} ${pw.defaultUnit.unitName} ($sign)"
            }
        }
        AlertDialog(
            onDismissRequest = { showCommitStockDialog = false },
            title = { Text("Simpan Perubahan Stok?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Konfirmasi perubahan stok cepat berikut (${summaryLines.size} produk):",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    summaryLines.take(6).forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                        )
                    }
                    if (summaryLines.size > 6) {
                        Text(
                            text = "…dan ${summaryLines.size - 6} produk lainnya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCommitStockChanges(pendingStockDeltas)
                        pendingStockDeltas = emptyMap()
                        showCommitStockDialog = false
                    },
                    modifier = Modifier.testTag("confirm_save_quick_stock_button")
                ) {
                    Text("Ya, Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCommitStockDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    productToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            title = { Text("Hapus Produk?") },
            text = {
                Text("Produk \"${target.name}\" akan dihapus dari katalog kasir. Riwayat transaksi lama tetap tersimpan.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingStockDeltas = pendingStockDeltas - target.id
                        onArchiveProduct(target)
                        productToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_product_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun QuickStockPendingBanner(
    changedCount: Int,
    onCancel: () -> Unit,
    onSaveClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = WarningAmberContainer,
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$changedCount perubahan stok belum disimpan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Tap Simpan Perubahan agar tersimpan permanen",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_quick_stock_button")
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = onSaveClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("save_quick_stock_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = "Simpan Perubahan Stok",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan Perubahan", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun EmptyProductsState(
    canModifyProducts: Boolean,
    onSeedStarterCatalog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_cart),
            contentDescription = "Belum ada produk",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(144.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = "Belum Ada Produk", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tambahkan produk dengan foto, stok minimal, multi-satuan, atau impor langsung dari berkas Excel (.xlsx).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (canModifyProducts) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onSeedStarterCatalog,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("produk_seed_sample_button")
            ) {
                Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Muat 8 Contoh Produk Retail")
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Hubungi Admin atau user SO untuk menambahkan produk.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }
}
