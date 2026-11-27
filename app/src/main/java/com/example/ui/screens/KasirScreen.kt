package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CartItem
import com.example.data.model.CategoryColorEntity
import com.example.data.model.CheckoutStep
import com.example.data.model.CustomerEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductUnitEntity
import com.example.data.model.ProductWithUnits
import com.example.ui.components.AlphabetFilterBar
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.matchesAlphabetFilter
import com.example.ui.components.resolveTagColor
import com.example.ui.theme.LocalAdimbaColors
import com.example.ui.theme.MonoNumberStyle
import com.example.utils.formatRupiah
import com.example.utils.formatStockAmount

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KasirScreen(
    productsWithUnits: List<ProductWithUnits>,
    managedCategories: List<CategoryColorEntity>,
    categoryColorsMap: Map<String, Int>,
    customers: List<CustomerEntity>,
    searchQuery: String,
    categoryFilter: String,
    alphabetFilter: String,
    cartItems: List<CartItem>,
    checkoutStep: CheckoutStep,
    cartSubtotal: Long,
    cartDiscount: Long,
    cartTotal: Long,
    cartTotalQty: Int,
    discountText: String,
    isTanpaPersenan: Boolean,
    paymentMethod: PaymentMethod,
    cashReceivedText: String,
    selectedCustomerId: Long?,
    customerNameText: String,
    transactionNotes: String,
    onSearchQueryChange: (String) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onAlphabetFilterChange: (String) -> Unit,
    onAddToCart: (ProductWithUnits, ProductUnitEntity) -> Unit,
    onIncrementCartItem: (Int) -> Unit,
    onDecrementCartItem: (Int) -> Unit,
    onChangeCartItemUnit: (Int, ProductUnitEntity) -> Unit,
    onClearCart: () -> Unit,
    onSetCheckoutStep: (CheckoutStep) -> Unit,
    onDiscountTextChange: (String) -> Unit,
    onToggleTanpaPersenan: (Boolean) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onCashReceivedChange: (String) -> Unit,
    onSelectCustomer: (Long?) -> Unit,
    onCustomerNameChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmitCheckout: (onSuccess: () -> Unit) -> Unit,
    onSeedStarterCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMobileCartSheet by remember { mutableStateOf(false) }
    val selectedUnitIdxByProduct = remember { mutableStateMapOf<Long, Int>() }

    val availableCategories = remember(managedCategories, productsWithUnits) {
        val fromCats = managedCategories.map { it.categoryName }
        val fromProds = productsWithUnits.map { it.product.category }
        (fromCats + fromProds).distinctBy { it.lowercase() }
    }

    val filteredProducts = remember(productsWithUnits, searchQuery, categoryFilter, alphabetFilter) {
        productsWithUnits.filter { pw ->
            val p = pw.product
            val matchesQuery = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.sku.contains(searchQuery, ignoreCase = true)
            val matchesCat = categoryFilter == "Semua" || p.category.equals(categoryFilter, ignoreCase = true)
            val matchesAlpha = matchesAlphabetFilter(p.name, alphabetFilter)
            matchesQuery && matchesCat && matchesAlpha
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplitPane = maxWidth >= 760.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left: Catalog Grid
            Box(
                modifier = Modifier
                    .weight(if (isSplitPane) 1.35f else 1f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Cari nama produk atau SKU...") },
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
                        modifier = Modifier.fillMaxWidth().testTag("kasir_search_input"),
                    )

                    CategoryFilterRow(
                        categories = availableCategories,
                        selectedCategory = categoryFilter,
                        categoryColorsMap = categoryColorsMap,
                        onSelectCategory = onCategoryFilterChange,
                    )

                    AlphabetFilterBar(
                        selectedLetter = alphabetFilter,
                        onSelectLetter = onAlphabetFilterChange,
                    )

                    if (productsWithUnits.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    "Katalog Produk Kosong",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Tambahkan barang di menu Produk atau muat katalog contoh untuk mulai bertransaksi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = onSeedStarterCatalog,
                                    modifier = Modifier.testTag("kasir_seed_catalog"),
                                ) {
                                    Text("Muat Contoh Produk Retail")
                                }
                            }
                        }
                    } else if (filteredProducts.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Text(
                                "Tidak ada produk yang cocok dengan filter.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 170.dp),
                            contentPadding = PaddingValues(
                                bottom = if (!isSplitPane && cartTotalQty > 0) 84.dp else 16.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filteredProducts, key = { it.product.id }) { pw ->
                                val selectedIdx = (selectedUnitIdxByProduct[pw.product.id] ?: 0)
                                    .coerceIn(0, maxOf(0, pw.units.lastIndex))
                                val activeUnit = pw.units.getOrNull(selectedIdx) ?: pw.units.first()
                                val catColorIdx = categoryColorsMap[pw.product.category.lowercase()]
                                    ?: pw.product.colorTagIndex
                                val inCartCount = cartItems
                                    .filter { it.product.id == pw.product.id }
                                    .sumOf { it.quantity }

                                KasirProductCard(
                                    pw = pw,
                                    activeUnit = activeUnit,
                                    selectedUnitIndex = selectedIdx,
                                    colorTagIndex = catColorIdx,
                                    inCartCount = inCartCount,
                                    onSelectUnit = { idx -> selectedUnitIdxByProduct[pw.product.id] = idx },
                                    onTapProduct = { onAddToCart(pw, activeUnit) },
                                )
                            }
                        }
                    }
                }

                // Compact Floating Cart Summary Bar
                if (!isSplitPane && cartTotalQty > 0) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .clickable { showMobileCartSheet = true }
                            .testTag("kasir_floating_cart_bar"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = "Buka Keranjang")
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "$cartTotalQty item di Keranjang",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Tap untuk checkout",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Text(
                                text = formatRupiah(cartTotal),
                                style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                            )
                        }
                    }
                }
            }

            // Right Panel on Tablet / Landscape / Foldable
            if (isSplitPane) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .padding(top = 10.dp, end = 12.dp, bottom = 10.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    KasirCartContent(
                        cartItems = cartItems,
                        checkoutStep = checkoutStep,
                        subtotal = cartSubtotal,
                        discountAmount = cartDiscount,
                        totalAmount = cartTotal,
                        discountText = discountText,
                        isTanpaPersenan = isTanpaPersenan,
                        paymentMethod = paymentMethod,
                        cashReceivedText = cashReceivedText,
                        customers = customers,
                        selectedCustomerId = selectedCustomerId,
                        customerNameText = customerNameText,
                        transactionNotes = transactionNotes,
                        onIncrementItem = onIncrementCartItem,
                        onDecrementItem = onDecrementCartItem,
                        onChangeItemUnit = onChangeCartItemUnit,
                        onClearCart = onClearCart,
                        onSetStep = onSetCheckoutStep,
                        onDiscountTextChange = onDiscountTextChange,
                        onToggleTanpaPersenan = onToggleTanpaPersenan,
                        onPaymentMethodChange = onPaymentMethodChange,
                        onCashReceivedChange = onCashReceivedChange,
                        onSelectCustomer = onSelectCustomer,
                        onCustomerNameChange = onCustomerNameChange,
                        onNotesChange = onNotesChange,
                        onSubmitCheckout = { onSubmitCheckout {} },
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
    }

    if (showMobileCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMobileCartSheet = false },
            sheetState = sheetState,
        ) {
            KasirCartContent(
                cartItems = cartItems,
                checkoutStep = checkoutStep,
                subtotal = cartSubtotal,
                discountAmount = cartDiscount,
                totalAmount = cartTotal,
                discountText = discountText,
                isTanpaPersenan = isTanpaPersenan,
                paymentMethod = paymentMethod,
                cashReceivedText = cashReceivedText,
                customers = customers,
                selectedCustomerId = selectedCustomerId,
                customerNameText = customerNameText,
                transactionNotes = transactionNotes,
                onIncrementItem = onIncrementCartItem,
                onDecrementItem = onDecrementCartItem,
                onChangeItemUnit = onChangeCartItemUnit,
                onClearCart = onClearCart,
                onSetStep = onSetCheckoutStep,
                onDiscountTextChange = onDiscountTextChange,
                onToggleTanpaPersenan = onToggleTanpaPersenan,
                onPaymentMethodChange = onPaymentMethodChange,
                onCashReceivedChange = onCashReceivedChange,
                onSelectCustomer = onSelectCustomer,
                onCustomerNameChange = onCustomerNameChange,
                onNotesChange = onNotesChange,
                onSubmitCheckout = {
                    onSubmitCheckout { showMobileCartSheet = false }
                },
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KasirProductCard(
    pw: ProductWithUnits,
    activeUnit: ProductUnitEntity,
    selectedUnitIndex: Int,
    colorTagIndex: Int,
    inCartCount: Int,
    onSelectUnit: (Int) -> Unit,
    onTapProduct: () -> Unit,
) {
    val p = pw.product
    val accent = resolveTagColor(colorTagIndex)
    val adimbaColors = LocalAdimbaColors.current
    val isLowStock = p.stock <= p.minStock

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (inCartCount > 0) 1.8.dp else 1.dp,
            color = if (inCartCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onTapProduct)
            .testTag("kasir_product_card_${p.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accent)
            )
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProductThumbnail(
                        name = p.name,
                        imagePath = p.imagePath,
                        colorTagIndex = colorTagIndex,
                        size = 40.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = p.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = p.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                        )
                    }
                    if (inCartCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "×$inCartCount",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                if (pw.units.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        pw.units.forEachIndexed { idx, u ->
                            FilterChip(
                                selected = idx == selectedUnitIndex,
                                onClick = { onSelectUnit(idx) },
                                label = { Text(u.unitName, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = formatRupiah(activeUnit.price),
                            style = MonoNumberStyle.copy(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Stok: ${formatStockAmount(p.stock, p.stockScale)} ${pw.units.firstOrNull()?.unitName ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLowStock) adimbaColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isLowStock) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddShoppingCart,
                            contentDescription = "Tambah ${p.name}",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(7.dp),
                        )
                    }
                }
            }
        }
    }
}
