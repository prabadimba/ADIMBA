package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.entity.ProductWithUnits
import com.example.data.repository.ProductUnitInput
import com.example.ui.components.dismissKeyboardOnTap
import com.example.ui.theme.ProductTagPalette
import com.example.ui.theme.SuccessGreen
import com.example.util.CurrencyFormatter
import com.example.util.ProductImageHelper
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.round

private fun filterDecimalStockInput(raw: String): String {
    var hasSeparator = false
    return buildString {
        for (ch in raw) {
            when {
                ch.isDigit() -> append(ch)
                (ch == '.' || ch == ',') && !hasSeparator -> {
                    hasSeparator = true
                    append(ch)
                }
            }
        }
    }
}

private fun pickFirstUnusedCategoryColor(
    categoryColors: Map<String, Int>,
    currentCategoryKey: String
): Int {
    val existing = categoryColors[currentCategoryKey]
    if (existing != null) return existing.mod(ProductTagPalette.size)
    val used = categoryColors.entries
        .filter { it.key != currentCategoryKey }
        .map { it.value.mod(ProductTagPalette.size) }
        .toSet()
    return ProductTagPalette.indices.firstOrNull { it !in used } ?: 0
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductEditorSheet(
    initialProduct: ProductWithUnits?,
    categoryColors: Map<String, Int>,
    existingCategories: List<String>,
    onSave: (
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
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val product = initialProduct?.product
    val initialScale = (product?.stockScale ?: 1).coerceAtLeast(1)
    var name by remember(initialProduct) { mutableStateOf(product?.name ?: "") }
    var sku by remember(initialProduct) { mutableStateOf(product?.sku ?: "") }
    var category by remember(initialProduct) { mutableStateOf(product?.category ?: "Sembako") }
    var purchasePriceText by remember(initialProduct) {
        mutableStateOf(
            if ((product?.purchasePrice ?: 0L) > 0L) product!!.purchasePrice.toString() else ""
        )
    }
    var stockText by remember(initialProduct) {
        mutableStateOf(
            product?.let { CurrencyFormatter.formatEditableStockInput(it.stock, initialScale) } ?: "24"
        )
    }
    var minStockText by remember(initialProduct) {
        mutableStateOf(
            product?.let { CurrencyFormatter.formatEditableStockInput(it.minStock, initialScale) } ?: "5"
        )
    }
    var imagePath by remember(initialProduct) { mutableStateOf(product?.imagePath ?: "") }
    var colorIndex by remember(initialProduct, categoryColors) {
        val catKey = (product?.category ?: "Sembako").trim().lowercase(Locale.ROOT)
        val resolved = categoryColors[catKey]?.mod(ProductTagPalette.size)
            ?: pickFirstUnusedCategoryColor(categoryColors, catKey)
        mutableIntStateOf(resolved)
    }
    var showError by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = ProductImageHelper.copyPickedImageToInternalStorage(context, uri)
                if (savedPath != null) {
                    imagePath = savedPath
                }
            }
        }
    }

    val unitRows = remember(initialProduct) {
        val initialUnits = initialProduct?.units
        if (initialUnits != null && initialUnits.isNotEmpty()) {
            val defaultFactor = initialUnits.first().conversionFactor.coerceAtLeast(1)
            mutableStateListOf<UnitDraftRow>().apply {
                addAll(
                    initialUnits.mapIndexed { idx, u ->
                        val f = u.conversionFactor.coerceAtLeast(1)
                        when {
                            idx == 0 -> UnitDraftRow(
                                unitName = u.unitName,
                                priceText = u.price.toString(),
                                factorText = "1",
                                referenceIndex = -1,
                                isInverted = false
                            )
                            f >= defaultFactor && f % defaultFactor == 0 -> UnitDraftRow(
                                unitName = u.unitName,
                                priceText = u.price.toString(),
                                factorText = (f / defaultFactor).toString(),
                                referenceIndex = 0,
                                isInverted = false
                            )
                            defaultFactor > f && defaultFactor % f == 0 -> UnitDraftRow(
                                unitName = u.unitName,
                                priceText = u.price.toString(),
                                factorText = (defaultFactor / f).toString(),
                                referenceIndex = 0,
                                isInverted = true
                            )
                            else -> UnitDraftRow(
                                unitName = u.unitName,
                                priceText = u.price.toString(),
                                factorText = f.toString(),
                                referenceIndex = 0,
                                isInverted = false
                            )
                        }
                    }
                )
            }
        } else {
            mutableStateListOf(
                UnitDraftRow(unitName = "Pcs", priceText = "", factorText = "1", referenceIndex = -1),
                UnitDraftRow(unitName = "Pack", priceText = "", factorText = "6", referenceIndex = 0)
            )
        }
    }

    val presetCategories = listOf("Sembako", "Minuman", "Snack", "Kebutuhan", "Lainnya")
    val dropdownCategories = remember(existingCategories) {
        existingCategories
            .ifEmpty { presetCategories }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var isCustomCategoryInput by remember(initialProduct) {
        mutableStateOf(
            product?.category?.isNotBlank() == true &&
                dropdownCategories.none { it.equals(product.category, ignoreCase = true) }
        )
    }
    val conversionResult = computeConversionsRelativeToDefault(unitRows)
    val currentScale = conversionResult.stockScale.coerceAtLeast(1)
    val parsedStockDouble = stockText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedMinStockDouble = minStockText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 5.0
    val scaledStock = round(parsedStockDouble * currentScale).toInt().coerceAtLeast(0)
    val scaledMinStock = round(parsedMinStockDouble * currentScale).toInt().coerceAtLeast(0)
    val baseUnitName = unitRows.firstOrNull()?.unitName?.ifBlank { "Satuan Default" } ?: "Satuan Default"
    val existingImageFile = remember(imagePath) {
        if (imagePath.isNotBlank()) File(imagePath).takeIf { it.exists() } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .dismissKeyboardOnTap()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialProduct == null) "Tambah Produk Baru" else "Edit Produk",
                style = MaterialTheme.typography.headlineSmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("pick_product_image_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (existingImageFile != null) {
                        AsyncImage(
                            model = existingImageFile,
                            contentDescription = "Foto produk",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "Tambah foto produk",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Foto Produk", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Opsional. Ketuk kotak untuk memilih foto dari galeri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Text(if (imagePath.isBlank()) "Pilih Foto" else "Ganti Foto")
                        }
                        if (imagePath.isNotBlank()) {
                            TextButton(
                                onClick = { imagePath = "" },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text("Hapus")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    showError = false
                },
                label = { Text("Nama Produk Lengkap *") },
                isError = showError && name.isBlank(),
                singleLine = false,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1.2f)) {
                    val activeKey = category.trim().lowercase(Locale.ROOT)
                    val activeCatColor = categoryColors[activeKey]?.let {
                        ProductTagPalette[it.mod(ProductTagPalette.size)]
                    } ?: ProductTagPalette[colorIndex.mod(ProductTagPalette.size)]

                    Surface(
                        onClick = { categoryDropdownExpanded = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("product_category_dropdown")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(activeCatColor)
                                )
                                Column {
                                    Text(
                                        text = "Kategori",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = category.ifBlank { "Pilih Kategori" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Pilih kategori produk"
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = categoryDropdownExpanded,
                        onDismissRequest = { categoryDropdownExpanded = false }
                    ) {
                        dropdownCategories.forEach { option ->
                            val isSelected = !isCustomCategoryInput && category.equals(option, ignoreCase = true)
                            val optionKey = option.trim().lowercase(Locale.ROOT)
                            val optionColor = categoryColors[optionKey]?.let {
                                ProductTagPalette[it.mod(ProductTagPalette.size)]
                            }
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (optionColor != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(optionColor)
                                            )
                                        }
                                        Text(
                                            text = option,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        )
                                    }
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else null,
                                onClick = {
                                    isCustomCategoryInput = false
                                    category = option
                                    colorIndex = categoryColors[optionKey]?.mod(ProductTagPalette.size)
                                        ?: if (categoryColors.entries.any { it.key != optionKey && it.value.mod(ProductTagPalette.size) == colorIndex }) {
                                            pickFirstUnusedCategoryColor(categoryColors, optionKey)
                                        } else {
                                            colorIndex
                                        }
                                    categoryDropdownExpanded = false
                                },
                                modifier = Modifier.testTag("product_category_option_$option")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("+ Kategori Baru…") },
                            onClick = {
                                isCustomCategoryInput = true
                                category = ""
                                categoryDropdownExpanded = false
                            },
                            modifier = Modifier.testTag("product_category_option_custom")
                        )
                    }
                }
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it.uppercase(Locale.getDefault()) },
                    label = { Text("SKU") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("product_sku_input")
                )
            }

            if (isCustomCategoryInput) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { nextCat ->
                        category = nextCat
                        val key = nextCat.trim().lowercase(Locale.ROOT)
                        colorIndex = categoryColors[key]?.mod(ProductTagPalette.size)
                            ?: if (categoryColors.entries.any { it.key != key && it.value.mod(ProductTagPalette.size) == colorIndex }) {
                                pickFirstUnusedCategoryColor(categoryColors, key)
                            } else {
                                colorIndex
                            }
                    },
                    label = { Text("Nama Kategori Baru") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_category_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = filterDecimalStockInput(it) },
                    label = { Text("Stok ($baseUnitName)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_stock_input")
                )
                OutlinedTextField(
                    value = minStockText,
                    onValueChange = { minStockText = filterDecimalStockInput(it) },
                    label = { Text("Stok Min ($baseUnitName)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_min_stock_input")
                )
            }

            val parsedPurchasePrice = purchasePriceText.filter(Char::isDigit).toLongOrNull() ?: 0L
            val defaultSellPrice = unitRows.firstOrNull()?.priceText?.filter(Char::isDigit)?.toLongOrNull() ?: 0L
            OutlinedTextField(
                value = purchasePriceText,
                onValueChange = {
                    purchasePriceText = it.filter(Char::isDigit)
                    showError = false
                },
                label = { Text("Harga Beli ($baseUnitName) *") },
                placeholder = { Text("Wajib diisi > 0") },
                singleLine = true,
                isError = showError && parsedPurchasePrice <= 0L,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = if (parsedPurchasePrice > 0L && defaultSellPrice > 0L) {
                    {
                        val profitPerUnit = defaultSellPrice - parsedPurchasePrice
                        val color = if (profitPerUnit >= 0L) SuccessGreen else MaterialTheme.colorScheme.error
                        Text(
                            text = "Estimasi laba/$baseUnitName: ${CurrencyFormatter.formatRupiah(profitPerUnit)}",
                            color = color
                        )
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_purchase_price_input")
            )

            val currentCategoryKey = category.trim().lowercase(Locale.ROOT).ifBlank { "lainnya" }
            val resolvedDisplayColor = categoryColors[currentCategoryKey]?.let {
                ProductTagPalette[it.mod(ProductTagPalette.size)]
            } ?: ProductTagPalette[colorIndex.mod(ProductTagPalette.size)]
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(resolvedDisplayColor)
                    )
                    Text(
                        text = "Warna kategori (${category.ifBlank { "Lainnya" }}) hanya dapat diatur pada menu Pengaturan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Satuan & Konversi Stok Manual",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Satuan #1 (Default) menjadi nilai stok dasar (1x). Satuan ke-2 dan seterusnya dikonversi terhadap satuan default atau satuan lain.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        unitRows.add(
                            UnitDraftRow(
                                unitName = "",
                                priceText = "",
                                factorText = "1",
                                referenceIndex = 0
                            )
                        )
                    },
                    modifier = Modifier.testTag("add_unit_row_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            }

            val normalizedFactors = conversionResult.unitFactors
            unitRows.forEachIndexed { idx, row ->
                ProductUnitDraftCard(
                    index = idx,
                    row = row,
                    allRows = unitRows,
                    baseUnitName = baseUnitName,
                    baseFactor = normalizedFactors.getOrElse(idx) { 1 }.coerceAtLeast(1),
                    currentScale = currentScale,
                    scaledStock = scaledStock,
                    canDelete = unitRows.size > 1,
                    onUpdateRow = { updated ->
                        unitRows[idx] = updated
                        showError = false
                    },
                    onDeleteRow = {
                        unitRows.removeAt(idx)
                        for (i in unitRows.indices) {
                            if (i == 0) {
                                unitRows[i] = unitRows[i].copy(referenceIndex = -1, isInverted = false, factorText = "1")
                            } else {
                                val r = unitRows[i].referenceIndex
                                if (r == idx) {
                                    unitRows[i] = unitRows[i].copy(referenceIndex = 0)
                                } else if (r > idx) {
                                    unitRows[i] = unitRows[i].copy(referenceIndex = r - 1)
                                }
                            }
                        }
                    }
                )
            }

            val validUnits = unitRows.mapIndexedNotNull { idx, row ->
                val price = row.priceText.filter(Char::isDigit).toLongOrNull() ?: 0L
                val factor = normalizedFactors.getOrElse(idx) { 1 }.coerceAtLeast(1)
                if (row.unitName.isNotBlank() && price > 0L) {
                    ProductUnitInput(unitName = row.unitName, price = price, conversionFactor = factor)
                } else null
            }

            if (showError && (name.isBlank() || parsedPurchasePrice <= 0L || validUnits.isEmpty())) {
                Text(
                    text = "Isi nama produk, Harga Beli (> 0), dan minimal 1 satuan dengan harga jual lebih dari 0.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        if (name.isBlank() || parsedPurchasePrice <= 0L || validUnits.isEmpty()) {
                            showError = true
                        } else {
                            onSave(
                                name,
                                sku,
                                category,
                                parsedPurchasePrice,
                                scaledStock,
                                scaledMinStock,
                                imagePath,
                                colorIndex,
                                validUnits,
                                currentScale
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_product_button")
                ) {
                    Text("Simpan Produk")
                }
            }
        }
    }
}
