package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryColorEntity
import com.example.data.model.ProductUnitInput
import com.example.data.model.ProductWithUnits
import com.example.data.model.UnitConversionDraft
import com.example.ui.components.ProductThumbnail
import com.example.ui.theme.LocalAdimbaColors
import com.example.utils.formatEditableStockInput
import com.example.utils.formatRupiah
import com.example.utils.formatUnitRelation
import com.example.utils.resolveConversionsRelativeToDefault
import com.example.utils.saveCompressedImageFromUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class UnitRowUiState(
    val unitName: String,
    val buyPrice: String,
    val sellPrice: String,
    val factorValue: String,
    val referenceIndex: Int,
    val isInverted: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductEditorSheet(
    existingProduct: ProductWithUnits?,
    managedCategories: List<CategoryColorEntity>,
    onSave: (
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
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val adimbaColors = LocalAdimbaColors.current

    var name by remember(existingProduct) { mutableStateOf(existingProduct?.product?.name ?: "") }
    var sku by remember(existingProduct) { mutableStateOf(existingProduct?.product?.sku ?: "") }
    var category by remember(existingProduct) {
        mutableStateOf(
            existingProduct?.product?.category
                ?: managedCategories.firstOrNull()?.categoryName
                ?: "Sembako"
        )
    }
    var stockInput by remember(existingProduct) {
        mutableStateOf(
            existingProduct?.let { formatEditableStockInput(it.product.stock, it.product.stockScale) } ?: "0"
        )
    }
    var minStockInput by remember(existingProduct) {
        mutableStateOf(
            existingProduct?.let { formatEditableStockInput(it.product.minStock, it.product.stockScale) } ?: "5"
        )
    }
    var imagePath by remember(existingProduct) { mutableStateOf(existingProduct?.product?.imagePath ?: "") }
    var catMenuExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val unitRows = remember(existingProduct) {
        mutableStateListOf<UnitRowUiState>().apply {
            val units = existingProduct?.units.orEmpty()
            val scale = maxOf(1, existingProduct?.product?.stockScale ?: 1)
            if (units.isNotEmpty()) {
                units.forEachIndexed { idx, u ->
                    val factor = maxOf(1, u.conversionFactor)
                    val isInv = idx > 0 && factor < scale && (scale % factor == 0)
                    val valStr = when {
                        idx == 0 -> "1"
                        isInv -> (scale / factor).toString()
                        else -> maxOf(1, factor / scale).toString()
                    }
                    add(
                        UnitRowUiState(
                            unitName = u.unitName,
                            buyPrice = u.purchasePrice.takeIf { it > 0L }?.toString() ?: "",
                            sellPrice = u.price.takeIf { it > 0L }?.toString() ?: "",
                            factorValue = valStr,
                            referenceIndex = 0,
                            isInverted = isInv,
                        )
                    )
                }
            } else {
                add(
                    UnitRowUiState(
                        unitName = "Pcs",
                        buyPrice = "",
                        sellPrice = "",
                        factorValue = "1",
                        referenceIndex = -1,
                        isInverted = false,
                    )
                )
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        saveCompressedImageFromUri(context, uri, "prod")
                    }
                }.onSuccess { path ->
                    imagePath = path
                }.onFailure {
                    errorMsg = it.message ?: "Gagal memproses foto"
                }
            }
        }
    }

    val liveDrafts = unitRows.mapIndexed { idx, row ->
        UnitConversionDraft(
            value = row.factorValue.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            referenceIndex = if (idx == 0) -1 else row.referenceIndex.coerceIn(0, idx - 1),
            isInverted = idx > 0 && row.isInverted,
        )
    }
    val liveNormalized = resolveConversionsRelativeToDefault(liveDrafts)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (existingProduct != null) "Edit Produk" else "Tambah Produk Baru",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup")
                }
            }

            // Photo + Name + SKU
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProductThumbnail(
                    name = name.ifBlank { "P" },
                    imagePath = imagePath,
                    colorTagIndex = managedCategories.firstOrNull {
                        it.categoryName.equals(category, ignoreCase = true)
                    }?.colorIndex ?: 0,
                    size = 64.dp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("product_pick_photo"),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (imagePath.isNotBlank()) "Ganti Foto" else "Pilih Foto (Opsional)")
                    }
                    if (imagePath.isNotBlank()) {
                        OutlinedButton(onClick = { imagePath = "" }) {
                            Text("Hapus Foto")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("Nama Produk *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("product_name_input"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it.uppercase() },
                    label = { Text("Kode SKU") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                ExposedDropdownMenuBox(
                    expanded = catMenuExpanded,
                    onExpandedChange = { catMenuExpanded = it },
                    modifier = Modifier.weight(1.2f),
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategori") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = catMenuExpanded,
                        onDismissRequest = { catMenuExpanded = false },
                    ) {
                        val catList = (managedCategories.map { it.categoryName } + category).distinct()
                        catList.forEach { catName ->
                            DropdownMenuItem(
                                text = { Text(catName) },
                                onClick = {
                                    category = catName
                                    catMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            val defaultUnitLabel = unitRows.firstOrNull()?.unitName?.ifBlank { "Satuan 1" } ?: "Satuan 1"
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = stockInput,
                    onValueChange = { stockInput = it },
                    label = { Text("Stok ($defaultUnitLabel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("product_stock_input"),
                )
                OutlinedTextField(
                    value = minStockInput,
                    onValueChange = { minStockInput = it },
                    label = { Text("Stok Min ($defaultUnitLabel)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            // Multi-Unit Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Satuan & Harga (${unitRows.size}/3)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (unitRows.size < 3) {
                    OutlinedButton(
                        onClick = {
                            unitRows.add(
                                UnitRowUiState(
                                    unitName = if (unitRows.size == 1) "Dus" else "Karton",
                                    buyPrice = "",
                                    sellPrice = "",
                                    factorValue = "10",
                                    referenceIndex = 0,
                                    isInverted = false,
                                )
                            )
                        },
                        modifier = Modifier.testTag("product_add_unit"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah Satuan")
                    }
                }
            }

            unitRows.forEachIndexed { idx, row ->
                val buyVal = row.buyPrice.filter { it.isDigit() }.toLongOrNull() ?: 0L
                val sellVal = row.sellPrice.filter { it.isDigit() }.toLongOrNull() ?: 0L
                val margin = sellVal - buyVal

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (idx == 0) "Satuan 1 (Default Stok)" else "Satuan ${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (idx > 0) {
                                IconButton(onClick = { unitRows.removeAt(idx) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Hapus Satuan",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = row.unitName,
                            onValueChange = { v -> unitRows[idx] = row.copy(unitName = v) },
                            label = { Text("Nama Satuan * (mis. Pcs, Kg, Dus)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("product_unit_name_$idx"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = row.buyPrice,
                                onValueChange = { v ->
                                    unitRows[idx] = row.copy(buyPrice = v.filter { it.isDigit() })
                                },
                                label = { Text("Harga Beli *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("product_unit_buy_$idx"),
                            )
                            OutlinedTextField(
                                value = row.sellPrice,
                                onValueChange = { v ->
                                    unitRows[idx] = row.copy(sellPrice = v.filter { it.isDigit() })
                                },
                                label = { Text("Harga Jual *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("product_unit_sell_$idx"),
                            )
                        }

                        if (buyVal > 0 && sellVal > 0) {
                            Text(
                                text = "Laba per ${row.unitName.ifBlank { "satuan" }}: ${formatRupiah(margin)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (margin >= 0) adimbaColors.success else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        if (idx > 0) {
                            val refIdx = row.referenceIndex.coerceIn(0, idx - 1)
                            val refName = unitRows[refIdx].unitName.ifBlank { "Satuan ${refIdx + 1}" }
                            val uName = row.unitName.ifBlank { "Satuan ${idx + 1}" }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = row.factorValue,
                                    onValueChange = { v ->
                                        unitRows[idx] = row.copy(factorValue = v.filter { it.isDigit() })
                                    },
                                    label = { Text("Nilai Konversi") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.width(120.dp),
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = !row.isInverted,
                                        onClick = { unitRows[idx] = row.copy(isInverted = false) },
                                        label = { Text("1 $uName = N $refName") },
                                    )
                                    FilterChip(
                                        selected = row.isInverted,
                                        onClick = { unitRows[idx] = row.copy(isInverted = true) },
                                        label = { Text("1 $refName = N $uName") },
                                    )
                                }
                            }
                            if (idx > 1) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (r in 0 until idx) {
                                        val rLabel = unitRows[r].unitName.ifBlank { "Satuan ${r + 1}" }
                                        FilterChip(
                                            selected = refIdx == r,
                                            onClick = { unitRows[idx] = row.copy(referenceIndex = r) },
                                            label = { Text("Acuan: $rLabel") },
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Relasi: ${formatUnitRelation(liveNormalized.unitFactors.getOrElse(idx) { 1 }, liveNormalized.stockScale, uName, defaultUnitLabel)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMsg = "Nama produk wajib diisi"
                        return@Button
                    }
                    val parsedUnits = unitRows.mapIndexed { idx, row ->
                        ProductUnitInput(
                            unitName = row.unitName.trim(),
                            price = row.sellPrice.filter { it.isDigit() }.toLongOrNull() ?: 0L,
                            purchasePrice = row.buyPrice.filter { it.isDigit() }.toLongOrNull() ?: 0L,
                            conversionFactor = liveNormalized.unitFactors.getOrElse(idx) { 1 },
                        )
                    }
                    if (parsedUnits.any { it.unitName.isEmpty() || it.purchasePrice <= 0L || it.price <= 0L }) {
                        errorMsg = "Semua satuan harus memiliki nama, harga beli > 0, dan harga jual > 0"
                        return@Button
                    }
                    val scale = maxOf(1, liveNormalized.stockScale)
                    val stockFloat = stockInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val minStockFloat = minStockInput.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val rawStock = maxOf(0, (stockFloat * scale).roundToInt())
                    val rawMinStock = maxOf(0, (minStockFloat * scale).roundToInt())
                    val colorIdx = managedCategories.firstOrNull {
                        it.categoryName.equals(category, ignoreCase = true)
                    }?.colorIndex ?: 0

                    onSave(
                        existingProduct?.product?.id,
                        name,
                        sku,
                        category,
                        rawStock,
                        rawMinStock,
                        imagePath,
                        colorIdx,
                        parsedUnits,
                        scale,
                        onDismiss,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("product_save_button"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan Produk", fontWeight = FontWeight.Bold)
            }
        }
    }
}
