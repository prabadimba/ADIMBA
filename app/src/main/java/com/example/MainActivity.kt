package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdimbaDestination
import com.example.data.model.AppThemeMode
import com.example.data.model.UserRole
import com.example.ui.components.AdimbaTopBar
import com.example.ui.components.AdminInboxSheet
import com.example.ui.components.EditTransactionSheet
import com.example.ui.components.ReceiptDialog
import com.example.ui.components.RoleSwitcherDialog
import com.example.ui.components.StoreSettingsSheet
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.LaporanScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PelangganScreen
import com.example.ui.screens.PembelianScreen
import com.example.ui.screens.PengeluaranScreen
import com.example.ui.screens.ProdukScreen
import com.example.ui.screens.RiwayatScreen
import com.example.ui.theme.AdimbaTheme
import com.example.ui.viewmodel.PosViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: PosViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val storeProfile by viewModel.storeProfile.collectAsStateWithLifecycle()
            val themeMode = AppThemeMode.fromName(storeProfile.themeMode)

            AdimbaTheme(themeMode = themeMode) {
                AdimbaAppRoot(
                    viewModel = viewModel,
                    widthSizeClass = windowSizeClass.widthSizeClass,
                )
            }
        }
    }
}

private fun destinationIcon(destination: AdimbaDestination): ImageVector = when (destination) {
    AdimbaDestination.PELANGGAN -> Icons.Filled.People
    AdimbaDestination.PRODUK -> Icons.Filled.Inventory2
    AdimbaDestination.RIWAYAT -> Icons.Filled.ReceiptLong
    AdimbaDestination.KASIR -> Icons.Filled.Calculate
    AdimbaDestination.PENGELUARAN -> Icons.Filled.Wallet
    AdimbaDestination.PEMBELIAN -> Icons.Filled.LocalShipping
    AdimbaDestination.LAPORAN -> Icons.Filled.BarChart
}

@Composable
private fun AdimbaAppRoot(
    viewModel: PosViewModel,
    widthSizeClass: WindowWidthSizeClass,
) {
    val storeProfile by viewModel.storeProfile.collectAsStateWithLifecycle()
    val productsWithUnits by viewModel.productsWithUnits.collectAsStateWithLifecycle()
    val managedCategories by viewModel.managedCategories.collectAsStateWithLifecycle()
    val categoryColorsMap by viewModel.categoryColorsMap.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val transactionsWithItems by viewModel.transactionsWithItems.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val purchasesWithItems by viewModel.purchasesWithItems.collectAsStateWithLifecycle()
    val cashierUsers by viewModel.cashierUsers.collectAsStateWithLifecycle()
    val adminNotifications by viewModel.adminNotifications.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()

    val allowedDestinations by viewModel.allowedDestinations.collectAsStateWithLifecycle()
    val activeDestination by viewModel.activeDestination.collectAsStateWithLifecycle()
    val pendingSwitch by viewModel.pendingSwitchAccount.collectAsStateWithLifecycle()

    // Kasir state
    val kasirSearchQuery by viewModel.kasirSearchQuery.collectAsStateWithLifecycle()
    val kasirCategoryFilter by viewModel.kasirCategoryFilter.collectAsStateWithLifecycle()
    val kasirAlphabetFilter by viewModel.kasirAlphabetFilter.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val checkoutStep by viewModel.checkoutStep.collectAsStateWithLifecycle()
    val cartSubtotal by viewModel.cartSubtotal.collectAsStateWithLifecycle()
    val cartDiscount by viewModel.cartDiscount.collectAsStateWithLifecycle()
    val cartTotal by viewModel.cartTotal.collectAsStateWithLifecycle()
    val cartTotalQty by viewModel.cartTotalQty.collectAsStateWithLifecycle()
    val discountText by viewModel.discountText.collectAsStateWithLifecycle()
    val isTanpaPersenan by viewModel.isTanpaPersenanDiscount.collectAsStateWithLifecycle()
    val paymentMethod by viewModel.paymentMethod.collectAsStateWithLifecycle()
    val cashReceivedText by viewModel.cashReceivedText.collectAsStateWithLifecycle()
    val selectedCustomerId by viewModel.selectedCustomerId.collectAsStateWithLifecycle()
    val customerNameText by viewModel.customerNameText.collectAsStateWithLifecycle()
    val transactionNotes by viewModel.transactionNotes.collectAsStateWithLifecycle()

    // Produk state
    val produkSearchQuery by viewModel.produkSearchQuery.collectAsStateWithLifecycle()
    val produkCategoryFilter by viewModel.produkCategoryFilter.collectAsStateWithLifecycle()
    val pendingStockDeltas by viewModel.pendingStockDeltas.collectAsStateWithLifecycle()

    // Report & Dialog state
    val salesAnalytics by viewModel.salesAnalytics.collectAsStateWithLifecycle()
    val latestReceipt by viewModel.latestReceipt.collectAsStateWithLifecycle()
    val editingTransaction by viewModel.editingTransaction.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    var roleSwitcherOpen by remember { mutableStateOf(false) }
    var inboxOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }

    val activeRole = UserRole.fromName(storeProfile.activeRole)
    val defaultDest = viewModel.defaultDestinationForRole(activeRole)

    if (!storeProfile.isLoggedIn) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                LoginScreen(
                    storeProfile = storeProfile,
                    cashierUsers = cashierUsers,
                    pendingSwitch = pendingSwitch,
                    onLogin = viewModel::loginWithCredentials,
                    onClearPendingSwitch = viewModel::clearPendingSwitchAccount,
                )
            }
        }
        return
    }

    BackHandler(enabled = activeDestination != defaultDest) {
        viewModel.setActiveDestination(defaultDest)
    }

    val useNavigationRail = widthSizeClass != WindowWidthSizeClass.Compact

    Scaffold(
        topBar = {
            AdimbaTopBar(
                storeProfile = storeProfile,
                unreadNotificationCount = unreadNotificationCount,
                onOpenRoleSwitcher = { roleSwitcherOpen = true },
                onOpenInbox = { inboxOpen = true },
                onCycleTheme = viewModel::cycleThemeMode,
                onOpenSettings = { settingsOpen = true },
            )
        },
        bottomBar = {
            if (!useNavigationRail) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            // On compact width, keep scrollable or concise icons when Admin has 7 tabs
                            allowedDestinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = activeDestination == dest,
                                    onClick = { viewModel.setActiveDestination(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = destinationIcon(dest),
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    alwaysShowLabel = allowedDestinations.size <= 5,
                                    modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (useNavigationRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    allowedDestinations.forEach { dest ->
                        NavigationRailItem(
                            selected = activeDestination == dest,
                            onClick = { viewModel.setActiveDestination(dest) },
                            icon = {
                                Icon(
                                    imageVector = destinationIcon(dest),
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label, maxLines = 1) },
                            modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (activeDestination) {
                    AdimbaDestination.KASIR -> KasirScreen(
                        productsWithUnits = productsWithUnits,
                        managedCategories = managedCategories,
                        categoryColorsMap = categoryColorsMap,
                        customers = customers,
                        searchQuery = kasirSearchQuery,
                        categoryFilter = kasirCategoryFilter,
                        alphabetFilter = kasirAlphabetFilter,
                        cartItems = cartItems,
                        checkoutStep = checkoutStep,
                        cartSubtotal = cartSubtotal,
                        cartDiscount = cartDiscount,
                        cartTotal = cartTotal,
                        cartTotalQty = cartTotalQty,
                        discountText = discountText,
                        isTanpaPersenan = isTanpaPersenan,
                        paymentMethod = paymentMethod,
                        cashReceivedText = cashReceivedText,
                        selectedCustomerId = selectedCustomerId,
                        customerNameText = customerNameText,
                        transactionNotes = transactionNotes,
                        onSearchQueryChange = viewModel::setKasirSearchQuery,
                        onCategoryFilterChange = viewModel::setKasirCategoryFilter,
                        onAlphabetFilterChange = viewModel::setKasirAlphabetFilter,
                        onAddToCart = viewModel::addProductToCart,
                        onIncrementCartItem = viewModel::incrementCartItem,
                        onDecrementCartItem = viewModel::decrementCartItem,
                        onChangeCartItemUnit = viewModel::changeCartItemUnit,
                        onClearCart = viewModel::clearCart,
                        onSetCheckoutStep = viewModel::setCheckoutStep,
                        onDiscountTextChange = viewModel::setDiscountText,
                        onToggleTanpaPersenan = viewModel::setTanpaPersenanDiscount,
                        onPaymentMethodChange = viewModel::setPaymentMethod,
                        onCashReceivedChange = viewModel::setCashReceivedText,
                        onSelectCustomer = viewModel::selectCustomerForCheckout,
                        onCustomerNameChange = viewModel::setCustomerNameText,
                        onNotesChange = viewModel::setTransactionNotes,
                        onSubmitCheckout = viewModel::submitCheckout,
                        onSeedStarterCatalog = viewModel::seedStarterCatalog,
                    )
                    AdimbaDestination.PRODUK -> ProdukScreen(
                        activeRole = activeRole,
                        productsWithUnits = productsWithUnits,
                        managedCategories = managedCategories,
                        categoryColorsMap = categoryColorsMap,
                        searchQuery = produkSearchQuery,
                        categoryFilter = produkCategoryFilter,
                        pendingStockDeltas = pendingStockDeltas,
                        onSearchQueryChange = viewModel::setProdukSearchQuery,
                        onCategoryFilterChange = viewModel::setProdukCategoryFilter,
                        onStageStockDelta = viewModel::stageQuickStockDelta,
                        onDiscardStockChanges = viewModel::discardPendingStockChanges,
                        onCommitStockChanges = viewModel::commitPendingStockChanges,
                        onSaveProduct = viewModel::saveProduct,
                        onArchiveProduct = viewModel::archiveProduct,
                        onSeedStarterCatalog = viewModel::seedStarterCatalog,
                        onExportExcelUri = viewModel::exportCatalogToUri,
                        onImportExcelUri = viewModel::importCatalogFromUri,
                    )
                    AdimbaDestination.PELANGGAN -> PelangganScreen(
                        activeRole = activeRole,
                        customers = customers,
                        transactionsWithItems = transactionsWithItems,
                        onSaveCustomer = viewModel::saveCustomer,
                        onDeleteCustomer = viewModel::deleteCustomer,
                        onPayKasbon = viewModel::payCustomerKasbon,
                        onSeedStarterCustomers = viewModel::seedStarterCustomers,
                        onShowReceipt = viewModel::showReceipt,
                    )
                    AdimbaDestination.RIWAYAT -> RiwayatScreen(
                        activeRole = activeRole,
                        transactionsWithItems = transactionsWithItems,
                        productsWithUnits = productsWithUnits,
                        customers = customers,
                        onShowReceipt = viewModel::showReceipt,
                        onCopyToCart = viewModel::copyTransactionToCart,
                        onEditTransaction = viewModel::openKasbonTransactionForEdit,
                        onVoidTransaction = viewModel::voidTransaction,
                        onDeleteTransaction = viewModel::deleteTransaction,
                        onAddPastTransaction = { lines, disc, method, cash, custId, custName, notes, createdAt ->
                            viewModel.addPastTransaction(lines, disc, method, cash, custId, custName, notes, createdAt)
                        },
                    )
                    AdimbaDestination.PENGELUARAN -> PengeluaranScreen(
                        expenses = expenses,
                        onSaveExpense = viewModel::saveExpense,
                        onDeleteExpense = viewModel::deleteExpense,
                    )
                    AdimbaDestination.PEMBELIAN -> PembelianScreen(
                        purchasesWithItems = purchasesWithItems,
                        productsWithUnits = productsWithUnits,
                        onCreatePurchase = viewModel::createPurchase,
                        onDeletePurchase = viewModel::deletePurchase,
                    )
                    AdimbaDestination.LAPORAN -> LaporanScreen(
                        analytics = salesAnalytics,
                        storeProfile = storeProfile,
                        onSelectPeriod = viewModel::setSelectedReportPeriod,
                        onShowMessage = viewModel::showSnackbar,
                    )
                }
            }
        }
    }

    if (latestReceipt != null) {
        val receipt = latestReceipt!!
        ReceiptDialog(
            txWithItems = receipt,
            storeProfile = storeProfile,
            onCopyToCart = { viewModel.copyTransactionToCart(receipt) },
            onEditTransaction = { viewModel.openKasbonTransactionForEdit(receipt) },
            onShowMessage = viewModel::showSnackbar,
            onDismiss = viewModel::dismissReceipt,
        )
    }

    if (editingTransaction != null) {
        EditTransactionSheet(
            existingTx = editingTransaction,
            activeRole = activeRole,
            productsWithUnits = productsWithUnits,
            customers = customers,
            onSaveEdit = { txId, lines, disc, method, cash, custId, custName, notes, newCreatedAt ->
                viewModel.updateTransaction(
                    txId,
                    lines,
                    disc,
                    method,
                    cash,
                    custId,
                    custName,
                    notes,
                    newCreatedAt,
                )
            },
            onAddPastTransaction = { _, _, _, _, _, _, _, _ -> },
            onDismiss = { viewModel.setEditingTransaction(null) },
        )
    }

    if (roleSwitcherOpen) {
        RoleSwitcherDialog(
            storeProfile = storeProfile,
            cashierUsers = cashierUsers,
            onRequestSwitchAccount = viewModel::requestSwitchAccount,
            onLogout = viewModel::logout,
            onDismiss = { roleSwitcherOpen = false },
        )
    }

    if (inboxOpen) {
        AdminInboxSheet(
            notifications = adminNotifications,
            onMarkRead = viewModel::markNotificationRead,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onDeleteNotification = viewModel::deleteNotification,
            onClearAll = viewModel::clearAllNotifications,
            onDismiss = { inboxOpen = false },
        )
    }

    if (settingsOpen) {
        StoreSettingsSheet(
            storeProfile = storeProfile,
            categories = managedCategories,
            cashierUsers = cashierUsers,
            onUpdateTheme = viewModel::updateThemeMode,
            onSaveProfile = viewModel::saveStoreProfile,
            onSaveCategory = viewModel::saveCategory,
            onDeleteCategory = viewModel::deleteCategory,
            onAddCashier = viewModel::addCashierUser,
            onDeleteCashier = viewModel::deleteCashierUser,
            onDismiss = { settingsOpen = false },
        )
    }
}
