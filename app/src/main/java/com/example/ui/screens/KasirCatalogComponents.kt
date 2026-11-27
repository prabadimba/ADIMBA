package com.example.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.ui.CartLineKey
import com.example.ui.KasirUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ProductTagPalette
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.util.CurrencyFormatter
import java.io.File
import java.util.Locale

@Composable
internal fun CatalogPane(
    allProductsEmpty: Boolean,
    filteredProducts: List<ProductWithUnits>,
    categoryColors: Map<String, Int>,
    categories: List<String>,
    kasirState: KasirUiState,
    bottomExtraPadding: Dp,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectProductUnit: (productId: Long, unitId: Long) -> Unit,
    onAddToCart: (ProductWithUnits, ProductUnitEntity) -> Unit,
    onNavigateToAddProduct: () -> Unit,
    onSeedStarterCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = kasirState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Cari nama produk atau SKU…") },
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
                if (kasirState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(imageVector = Icons.Filled.Clear, contentDescription = "Hapus pencarian")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("kasir_search_input")
        )

        if (categories.size > 1) {
            val activeCat = kasirState.selectedCategory
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("kasir_category_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                categories.forEach { category ->
                    val selected = category == activeCat
                    val catColorIdx = categoryColors[category.lowercase(Locale.ROOT)]
                    val catColor = if (category != "Semua") {
                        catColorIdx?.let { ProductTagPalette[it.mod(ProductTagPalette.size)] }
                    } else null

                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        leadingIcon = if (catColor != null) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                            }
                        } else null,
                        label = {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("kasir_category_$category")
                    )
                }
            }
        }

        if (allProductsEmpty) {
            EmptyCatalogState(
                onNavigateToAddProduct = onNavigateToAddProduct,
                onSeedStarterCatalog = onSeedStarterCatalog,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            )
        } else if (filteredProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Produk tidak ditemukan",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Coba kata kunci atau kategori lain.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val textMeasurer = rememberTextMeasurer()
                val isPortrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
                val columnCount = if (isPortrait || maxWidth < 600.dp) {
                    3
                } else {
                    ((maxWidth - 32.dp + 12.dp) / (156.dp + 12.dp))
                        .toInt()
                        .coerceAtLeast(3)
                }
                val isCompact3Col = columnCount >= 3 && maxWidth < 520.dp
                val outerHorizontalPadding = if (isCompact3Col) 12.dp else 16.dp
                val gridSpacing = if (isCompact3Col) 8.dp else 12.dp
                val cardInnerPadding = if (isCompact3Col) 8.dp else 12.dp
                val cardWidth = (maxWidth - (outerHorizontalPadding * 2) - gridSpacing * (columnCount - 1)) / columnCount
                val innerTextWidthPx = with(density) {
                    (cardWidth - (cardInnerPadding * 2)).toPx().toInt().coerceAtLeast(60)
                }
                val nameTextStyle = if (isCompact3Col) {
                    MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 16.sp
                    )
                } else {
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val maxNameHeightDp = remember(filteredProducts, innerTextWidthPx, nameTextStyle) {
                    val maxPx = filteredProducts.maxOfOrNull { item ->
                        textMeasurer.measure(
                            text = item.product.name,
                            style = nameTextStyle,
                            constraints = Constraints(maxWidth = innerTextWidthPx)
                        ).size.height
                    } ?: 40
                    with(density) { maxPx.toDp() }
                }
                val fixedChromeHeight = if (isCompact3Col) 244.dp else 300.dp
                val uniformCardHeight = maxNameHeightDp + fixedChromeHeight
                val cartTotalsByProduct = remember(kasirState.cartQuantities) {
                    val map = HashMap<Long, Int>(kasirState.cartQuantities.size * 2)
                    for ((key, qty) in kasirState.cartQuantities) {
                        map[key.productId] = (map[key.productId] ?: 0) + qty
                    }
                    map
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(columnCount),
                    contentPadding = PaddingValues(
                        start = outerHorizontalPadding,
                        end = outerHorizontalPadding,
                        top = 8.dp,
                        bottom = bottomExtraPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(gridSpacing),
                    horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredProducts, key = { it.product.id }) { productWithUnits ->
                        val catColorIdx = categoryColors[productWithUnits.product.category.lowercase(Locale.ROOT)]
                            ?: productWithUnits.product.colorTagIndex
                        val selectedUnitId = kasirState.selectedUnitByProduct[productWithUnits.product.id]
                        val selectedUnit = productWithUnits.units.firstOrNull { it.id == selectedUnitId }
                            ?: productWithUnits.defaultUnit
                        val qtyInCartForUnit = kasirState.cartQuantities[
                            CartLineKey(productWithUnits.product.id, selectedUnit.id)
                        ] ?: 0
                        val totalProductUnitsInCart = cartTotalsByProduct[productWithUnits.product.id] ?: 0

                        PosProductCard(
                            productWithUnits = productWithUnits,
                            categoryColorIndex = catColorIdx,
                            selectedUnit = selectedUnit,
                            qtyInCartForSelectedUnit = qtyInCartForUnit,
                            totalQtyInCartForProduct = totalProductUnitsInCart,
                            uniformHeight = uniformCardHeight,
                            isCompact = isCompact3Col,
                            onSelectUnit = { unit ->
                                onSelectProductUnit(productWithUnits.product.id, unit.id)
                            },
                            onAdd = { onAddToCart(productWithUnits, selectedUnit) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosProductCard(
    productWithUnits: ProductWithUnits,
    categoryColorIndex: Int,
    selectedUnit: ProductUnitEntity,
    qtyInCartForSelectedUnit: Int,
    totalQtyInCartForProduct: Int,
    uniformHeight: Dp,
    isCompact: Boolean,
    onSelectUnit: (ProductUnitEntity) -> Unit,
    onAdd: () -> Unit
) {
    val product = productWithUnits.product
    val accentColor = ProductTagPalette[categoryColorIndex.mod(ProductTagPalette.size)]
    val factor = selectedUnit.conversionFactor.coerceAtLeast(1)
    val availableInSelectedUnit = product.stock / factor
    val outOfStock = availableInSelectedUnit <= 0
    var unitMenuExpanded by remember { mutableStateOf(false) }

    val existingImageFile = remember(product.imagePath) {
        if (product.imagePath.isNotBlank()) File(product.imagePath).takeIf { it.exists() } else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(uniformHeight)
            .clip(RoundedCornerShape(if (isCompact) 14.dp else 18.dp))
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(if (isCompact) 14.dp else 18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (totalQtyInCartForProduct > 0) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (totalQtyInCartForProduct > 0) 1.5.dp else 1.dp,
            color = if (totalQtyInCartForProduct > 0) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 4.dp else 5.dp)
                    .background(accentColor)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 66.dp else 94.dp)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (existingImageFile != null) {
                    AsyncImage(
                        model = existingImageFile,
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = product.name.take(2).uppercase(Locale.getDefault()),
                        style = (if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall)
                            .copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                }

                if (!isCompact) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = product.category,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (qtyInCartForSelectedUnit > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (isCompact) 5.dp else 6.dp)
                    ) {
                        Text(
                            text = "${qtyInCartForSelectedUnit}x",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(
                                horizontal = if (isCompact) 6.dp else 8.dp,
                                vertical = 2.dp
                            )
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isCompact) 8.dp else 10.dp)
            ) {
                Text(
                    text = product.name,
                    style = if (isCompact) {
                        MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 16.sp
                        )
                    } else {
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                )

                if (product.sku.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = product.sku,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(10.dp)
                            )
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { unitMenuExpanded = true }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("unit_dropdown_${product.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedUnit.unitName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = "Pilih satuan ${product.name}",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = unitMenuExpanded,
                        onDismissRequest = { unitMenuExpanded = false }
                    ) {
                        val defaultUnit = productWithUnits.defaultUnit
                        val scale = product.stockScale.coerceAtLeast(1)
                        val defaultFactor = defaultUnit.conversionFactor.coerceAtLeast(1)
                        productWithUnits.units.forEachIndexed { idx, unit ->
                            val isSelected = unit.id == selectedUnit.id
                            val unitFactor = unit.conversionFactor.coerceAtLeast(1)
                            val availForUnit = product.stock / unitFactor
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (idx == 0) "${unit.unitName} (Default)" else unit.unitName,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            )
                                            Text(
                                                text = CurrencyFormatter.formatRupiah(unit.price),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = if (idx == 0) {
                                                "Stok Dasar • Tersedia: ${CurrencyFormatter.formatStockAmount(product.stock, scale)} ${unit.unitName}"
                                            } else {
                                                val relation = CurrencyFormatter.formatUnitRelation(unitFactor, defaultFactor, unit.unitName, defaultUnit.unitName)
                                                "$relation • Tersedia: $availForUnit"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSelectUnit(unit)
                                    unitMenuExpanded = false
                                },
                                modifier = Modifier.testTag("unit_option_${product.id}_${unit.id}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = if (isCompact) 4.dp else 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = CurrencyFormatter.formatRupiah(selectedUnit.price),
                            style = (if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium).copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val stockBg = if (outOfStock) MaterialTheme.colorScheme.errorContainer else SuccessGreenContainer
                        val stockText = if (outOfStock) MaterialTheme.colorScheme.error else SuccessGreen
                        val defaultUnit = productWithUnits.defaultUnit
                        val isDefaultUnitSelected = selectedUnit.id == defaultUnit.id
                        val defaultStockDisplay = CurrencyFormatter.formatStockAmount(product.stock, product.stockScale)
                        val stockLabel = when {
                            product.stock <= 0 -> "Habis"
                            outOfStock -> "Kurang"
                            isCompact -> if (isDefaultUnitSelected) defaultStockDisplay else "$availableInSelectedUnit"
                            isDefaultUnitSelected -> "Stok: $defaultStockDisplay"
                            else -> "Stok: $availableInSelectedUnit ($defaultStockDisplay ${defaultUnit.unitName})"
                        }
                        Surface(
                            color = stockBg,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = if (isCompact) 5.dp else 7.dp,
                                    vertical = 3.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (outOfStock) {
                                    Icon(
                                        imageVector = Icons.Filled.WarningAmber,
                                        contentDescription = "Stok habis",
                                        tint = stockText,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Text(
                                    text = stockLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = stockText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = onAdd,
                        enabled = !outOfStock,
                        color = if (!outOfStock) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        contentColor = if (!outOfStock) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .size(if (isCompact) 34.dp else 40.dp)
                            .testTag("card_add_${product.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Tambah ${product.name}",
                                modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCatalogState(
    onNavigateToAddProduct: () -> Unit,
    onSeedStarterCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_cart),
            contentDescription = "Ilustrasi katalog kosong",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(28.dp))
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Katalog Produk Masih Kosong",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Semua data produk & transaksi ADIMBA tersimpan aman langsung di perangkat Anda tanpa internet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onNavigateToAddProduct,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("empty_add_product_button")
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Tambah Produk Pertama")
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSeedStarterCatalog,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("seed_sample_catalog_button")
        ) {
            Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Muat 8 Contoh Produk Retail")
        }
    }
}
