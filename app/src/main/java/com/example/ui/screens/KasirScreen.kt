package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.ui.CartItem
import com.example.ui.CheckoutDraft
import com.example.ui.KasirUiState
import com.example.ui.components.dismissKeyboardOnTap
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirScreen(
    products: List<ProductWithUnits>,
    customers: List<CustomerEntity>,
    categoryColors: Map<String, Int>,
    categories: List<String>,
    kasirState: KasirUiState,
    cartItems: List<CartItem>,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectProductUnit: (productId: Long, unitId: Long) -> Unit,
    onAddToCart: (ProductWithUnits, ProductUnitEntity) -> Unit,
    onDecrementFromCart: (productId: Long, unitId: Long) -> Unit,
    onRemoveFromCart: (productId: Long, unitId: Long) -> Unit,
    onClearCart: () -> Unit,
    onSelectCustomer: (CustomerEntity?) -> Unit,
    onUpdateDraft: ((CheckoutDraft) -> CheckoutDraft) -> Unit,
    onSetExactCash: (Long) -> Unit,
    onCompleteCheckout: (onSuccess: () -> Unit) -> Unit,
    onNavigateToAddProduct: () -> Unit,
    onSeedStarterCatalog: () -> Unit,
    openCartSignal: Int = 0,
    onConsumeOpenCart: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var checkoutStep by remember { mutableStateOf(KasirCheckoutStep.CART) }
    var isWideLayoutState by remember { mutableStateOf(false) }

    LaunchedEffect(openCartSignal) {
        if (openCartSignal > 0) {
            checkoutStep = KasirCheckoutStep.CART
            if (!isWideLayoutState) {
                showCheckoutSheet = true
            }
            onConsumeOpenCart()
        }
    }

    val productsById = remember(products) { products.associateBy { it.product.id } }

    val filteredProducts = remember(products, kasirState.searchQuery, kasirState.selectedCategory) {
        val query = kasirState.searchQuery.trim()
        products.filter { item ->
            val p = item.product
            val matchesCategory = kasirState.selectedCategory == "Semua" ||
                p.category.equals(kasirState.selectedCategory, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                p.name.contains(query, ignoreCase = true) ||
                p.sku.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    val totalItemCount = remember(cartItems) { cartItems.sumOf { it.quantity } }
    val subtotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 700.dp
        isWideLayoutState = isWideLayout

        if (isWideLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                CatalogPane(
                    allProductsEmpty = products.isEmpty(),
                    filteredProducts = filteredProducts,
                    categoryColors = categoryColors,
                    categories = categories,
                    kasirState = kasirState,
                    bottomExtraPadding = 16.dp,
                    onSearchChange = onSearchChange,
                    onSelectCategory = onSelectCategory,
                    onSelectProductUnit = onSelectProductUnit,
                    onAddToCart = onAddToCart,
                    onNavigateToAddProduct = onNavigateToAddProduct,
                    onSeedStarterCatalog = onSeedStarterCatalog,
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                )

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(end = 16.dp, bottom = 16.dp, top = 8.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    SeparatedCartAndPaymentFlow(
                        step = checkoutStep,
                        onStepChange = { checkoutStep = it },
                        cartItems = cartItems,
                        customers = customers,
                        draft = kasirState.checkoutDraft,
                        isCheckingOut = kasirState.isCheckingOut,
                        onIncrementLine = { item ->
                            productsById[item.product.id]?.let { productWithUnits ->
                                onAddToCart(productWithUnits, item.unit)
                            }
                        },
                        onDecrementLine = { item ->
                            onDecrementFromCart(item.product.id, item.unit.id)
                        },
                        onRemoveLine = { item ->
                            onRemoveFromCart(item.product.id, item.unit.id)
                        },
                        onClearCart = {
                            onClearCart()
                            checkoutStep = KasirCheckoutStep.CART
                        },
                        onSelectCustomer = onSelectCustomer,
                        onUpdateDraft = onUpdateDraft,
                        onSetExactCash = onSetExactCash,
                        onCompleteCheckout = {
                            onCompleteCheckout {
                                checkoutStep = KasirCheckoutStep.CART
                            }
                        },
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                CatalogPane(
                    allProductsEmpty = products.isEmpty(),
                    filteredProducts = filteredProducts,
                    categoryColors = categoryColors,
                    categories = categories,
                    kasirState = kasirState,
                    bottomExtraPadding = if (totalItemCount > 0) 96.dp else 16.dp,
                    onSearchChange = onSearchChange,
                    onSelectCategory = onSelectCategory,
                    onSelectProductUnit = onSelectProductUnit,
                    onAddToCart = onAddToCart,
                    onNavigateToAddProduct = onNavigateToAddProduct,
                    onSeedStarterCatalog = onSeedStarterCatalog,
                    modifier = Modifier.fillMaxSize()
                )

                AnimatedVisibility(
                    visible = totalItemCount > 0,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Surface(
                        onClick = {
                            checkoutStep = KasirCheckoutStep.CART
                            showCheckoutSheet = true
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_cart_bar_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ShoppingBag,
                                        contentDescription = "Keranjang",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "$totalItemCount Item di Keranjang",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = "Lihat keranjang & lanjut bayar",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Text(
                                text = CurrencyFormatter.formatRupiah(subtotal),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCheckoutSheet && !isWideLayoutState) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                checkoutStep = KasirCheckoutStep.CART
                showCheckoutSheet = false
            },
            sheetState = sheetState
        ) {
            SeparatedCartAndPaymentFlow(
                step = checkoutStep,
                onStepChange = { checkoutStep = it },
                cartItems = cartItems,
                customers = customers,
                draft = kasirState.checkoutDraft,
                isCheckingOut = kasirState.isCheckingOut,
                onIncrementLine = { item ->
                    productsById[item.product.id]?.let { productWithUnits ->
                        onAddToCart(productWithUnits, item.unit)
                    }
                },
                onDecrementLine = { item ->
                    onDecrementFromCart(item.product.id, item.unit.id)
                },
                onRemoveLine = { item ->
                    onRemoveFromCart(item.product.id, item.unit.id)
                },
                onClearCart = {
                    onClearCart()
                    checkoutStep = KasirCheckoutStep.CART
                    showCheckoutSheet = false
                },
                onSelectCustomer = onSelectCustomer,
                onUpdateDraft = onUpdateDraft,
                onSetExactCash = onSetExactCash,
                onCompleteCheckout = {
                    onCompleteCheckout {
                        checkoutStep = KasirCheckoutStep.CART
                        showCheckoutSheet = false
                    }
                },
                modifier = Modifier
                    .dismissKeyboardOnTap()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp)
            )
        }
    }
}
