package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AdimbaDatabase
import com.example.data.local.entity.UserRole
import com.example.data.repository.PosRepository
import com.example.ui.PosViewModel
import com.example.ui.PosViewModelFactory
import com.example.ui.components.AdimbaTopBar
import com.example.ui.components.AdminInboxSheet
import com.example.ui.components.EditTransactionSheet
import com.example.ui.components.ReceiptDialog
import com.example.ui.components.RoleSwitcherDialog
import com.example.ui.components.StoreSettingsSheet
import com.example.ui.components.dismissKeyboardOnTap
import com.example.ui.navigation.AdimbaDestination
import com.example.ui.navigation.AdimbaRoutes
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.LaporanScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PelangganScreen
import com.example.ui.screens.PembelianScreen
import com.example.ui.screens.PengeluaranScreen
import com.example.ui.screens.ProdukScreen
import com.example.ui.screens.RiwayatScreen
import com.example.ui.theme.AdimbaTheme
import com.example.ui.theme.AppThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AdimbaDatabase.getInstance(applicationContext)
        val repository = PosRepository(database)

        setContent {
            val viewModel: PosViewModel = viewModel(
                factory = PosViewModelFactory(repository)
            )
            val storeProfile by viewModel.storeProfile.collectAsStateWithLifecycle()
            val cashierUsers by viewModel.cashierUsers.collectAsStateWithLifecycle()
            val preferredLoginRole by viewModel.preferredLoginRole.collectAsStateWithLifecycle()
            val preferredLoginUsername by viewModel.preferredLoginUsername.collectAsStateWithLifecycle()
            val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
            val loginError by viewModel.loginError.collectAsStateWithLifecycle()
            val themeMode = AppThemeMode.fromStorageKey(storeProfile.themeMode)

            AdimbaTheme(themeMode = themeMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .dismissKeyboardOnTap()
                ) {
                    if (!isLoggedIn) {
                        LoginScreen(
                            storeProfile = storeProfile,
                            cashierUsers = cashierUsers,
                            preferredRole = preferredLoginRole,
                            preferredUsername = preferredLoginUsername,
                            loginError = loginError,
                            onLogin = viewModel::login,
                            onClearError = viewModel::clearLoginError
                        )
                    } else {
                        AdimbaPosApp(
                            viewModel = viewModel,
                            themeMode = themeMode
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdimbaPosApp(
    viewModel: PosViewModel,
    themeMode: AppThemeMode
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AdimbaRoutes.ROUTE_KASIR

    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val categoryColors by viewModel.categoryColors.collectAsStateWithLifecycle()
    val managedCategories by viewModel.managedCategories.collectAsStateWithLifecycle()
    val cashierUsers by viewModel.cashierUsers.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val kasirState by viewModel.kasirState.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val storeProfile by viewModel.storeProfile.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val activeReceipt by viewModel.activeReceipt.collectAsStateWithLifecycle()
    val receiptFromCheckout by viewModel.receiptOpenedFromCheckout.collectAsStateWithLifecycle()
    val receiptAllowCopyEditDelete by viewModel.receiptAllowCopyEditDelete.collectAsStateWithLifecycle()
    val editingTransaction by viewModel.editingTransaction.collectAsStateWithLifecycle()
    val editingOverrideTimestamp by viewModel.editingTransactionOverrideTimestamp.collectAsStateWithLifecycle()
    val isAddingPastTransaction by viewModel.isAddingPastTransaction.collectAsStateWithLifecycle()
    val adminNotifications by viewModel.adminNotifications.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val openCartSignal by viewModel.openCartSignal.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val activeRole = remember(storeProfile.activeRole) {
        UserRole.fromStorageKey(storeProfile.activeRole)
    }
    val visibleDestinations = remember(activeRole) {
        AdimbaDestination.forRole(activeRole)
    }
    val allowedRoutes = remember(visibleDestinations) {
        visibleDestinations.map { it.route }.toSet()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var showStoreSettings by remember { mutableStateOf(false) }
    var showAdminInbox by remember { mutableStateOf(false) }
    var showRoleSwitcher by remember { mutableStateOf(false) }
    var pendingOpenAddProduct by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val navigateToDestination: (AdimbaDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Strict guard: enforce allowed tabs per role (Admin = all, Kasir = no Pembelian/Laporan, SO = Produk & Pembelian only)
    LaunchedEffect(activeRole, currentRoute, allowedRoutes) {
        if (currentRoute !in allowedRoutes) {
            val fallbackRoute = visibleDestinations.firstOrNull()?.route ?: AdimbaRoutes.ROUTE_KASIR
            navController.navigate(fallbackRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                AdimbaTopBar(
                    storeName = storeProfile.storeName,
                    activeRole = activeRole,
                    activeUserName = storeProfile.activeUserName,
                    unreadNotificationCount = unreadNotificationCount,
                    themeMode = themeMode,
                    onOpenRoleSwitcher = { showRoleSwitcher = true },
                    onOpenAdminInbox = { showAdminInbox = true },
                    onCycleThemeMode = {
                        val nextMode = when (themeMode) {
                            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                            AppThemeMode.LIGHT -> AppThemeMode.DARK
                            AppThemeMode.DARK -> AppThemeMode.SYSTEM
                        }
                        viewModel.updateThemeMode(nextMode.storageKey, nextMode.label)
                    },
                    onOpenStoreSettings = { showStoreSettings = true }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    if (visibleDestinations.size <= 5) {
                        NavigationBar {
                            visibleDestinations.forEach { destination ->
                                val selected = currentRoute == destination.route
                                val isCenterKasir = destination == AdimbaDestination.KASIR
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToDestination(destination) },
                                    icon = {
                                        DestinationNavIcon(
                                            destination = destination,
                                            selected = selected
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = destination.label,
                                            fontWeight = if (isCenterKasir || selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCenterKasir) MaterialTheme.colorScheme.primary else Color.Unspecified,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(destination.testTag)
                                )
                            }
                        }
                    } else {
                        ScrollableBottomNavigationBar(
                            destinations = visibleDestinations,
                            currentRoute = currentRoute,
                            onNavigate = navigateToDestination
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            visibleDestinations.forEach { destination ->
                                val selected = currentRoute == destination.route
                                val isCenterKasir = destination == AdimbaDestination.KASIR
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToDestination(destination) },
                                    icon = {
                                        DestinationNavIcon(
                                            destination = destination,
                                            selected = selected
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = destination.label,
                                            fontWeight = if (isCenterKasir || selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isCenterKasir) MaterialTheme.colorScheme.primary else Color.Unspecified
                                        )
                                    },
                                    modifier = Modifier.testTag(destination.testTag)
                                )
                            }
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AdimbaRoutes.ROUTE_KASIR,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AdimbaRoutes.ROUTE_KASIR) {
                        KasirScreen(
                            products = products,
                            customers = customers,
                            categoryColors = categoryColors,
                            categories = categories,
                            kasirState = kasirState,
                            cartItems = cartItems,
                            onSearchChange = viewModel::updateKasirSearch,
                            onSelectCategory = viewModel::selectKasirCategory,
                            onSelectProductUnit = viewModel::selectProductUnit,
                            onAddToCart = viewModel::addToCart,
                            onDecrementFromCart = viewModel::decrementFromCart,
                            onRemoveFromCart = viewModel::removeFromCart,
                            onClearCart = viewModel::clearCart,
                            onSelectCustomer = viewModel::selectCheckoutCustomer,
                            onUpdateDraft = viewModel::updateCheckoutDraft,
                            onSetExactCash = viewModel::setExactCash,
                            onCompleteCheckout = viewModel::completeCheckout,
                            onNavigateToAddProduct = {
                                pendingOpenAddProduct = true
                                navigateToDestination(AdimbaDestination.PRODUK)
                            },
                            onSeedStarterCatalog = viewModel::seedStarterCatalog,
                            openCartSignal = openCartSignal,
                            onConsumeOpenCart = viewModel::consumeOpenCartSignal
                        )
                    }

                    composable(AdimbaRoutes.ROUTE_PRODUK) {
                        val managedNames = remember(managedCategories) {
                            managedCategories.map { it.categoryName }
                        }
                        ProdukScreen(
                            products = products,
                            categoryColors = categoryColors,
                            managedCategoryNames = managedNames,
                            activeRole = activeRole,
                            openAddImmediately = pendingOpenAddProduct,
                            onConsumeOpenAdd = { pendingOpenAddProduct = false },
                            onSaveProduct = viewModel::saveProductWithUnits,
                            onCommitStockChanges = viewModel::commitQuickStockChanges,
                            onArchiveProduct = viewModel::archiveProduct,
                            onExportExcel = { uri -> viewModel.exportProductsExcel(context, uri) },
                            onImportExcel = { uri -> viewModel.importProductsExcel(context, uri) },
                            onSeedStarterCatalog = viewModel::seedStarterCatalog
                        )
                    }

                    composable(AdimbaRoutes.ROUTE_PELANGGAN) {
                        PelangganScreen(
                            customers = customers,
                            transactions = transactions,
                            activeRole = activeRole,
                            onSaveCustomer = viewModel::saveCustomer,
                            onDeleteCustomer = viewModel::deleteCustomer,
                            onPayKasbon = viewModel::payCustomerKasbon,
                            onSelectKasbonTransactionForEdit = { txWithItems ->
                                navigateToDestination(AdimbaDestination.RIWAYAT)
                                viewModel.openKasbonTransactionForEdit(txWithItems)
                            },
                            onSelectCustomerTransaction = viewModel::openCustomerHistoryReceipt,
                            onSeedStarterCustomers = viewModel::seedStarterCustomers
                        )
                    }

                    composable(AdimbaRoutes.ROUTE_RIWAYAT) {
                        RiwayatScreen(
                            transactions = transactions,
                            activeRole = activeRole,
                            unreadNotificationCount = unreadNotificationCount,
                            onOpenAdminInbox = { showAdminInbox = true },
                            onSelectTransaction = { txWithItems -> viewModel.openReceipt(txWithItems) },
                            onEditTransaction = viewModel::startEditTransaction,
                            onAddPastTransaction = viewModel::startAddPastTransaction,
                            onDeleteTransaction = viewModel::deleteTransaction,
                            onCopyVoidedToCart = { txWithItems ->
                                viewModel.copyTransactionToCart(txWithItems) {
                                    navigateToDestination(AdimbaDestination.KASIR)
                                }
                            }
                        )
                    }

                    composable(AdimbaRoutes.ROUTE_PENGELUARAN) {
                        PengeluaranScreen(
                            expenses = expenses,
                            onSaveExpense = viewModel::saveExpense,
                            onDeleteExpense = viewModel::deleteExpense
                        )
                    }

                    composable(AdimbaRoutes.ROUTE_PEMBELIAN) {
                        if (activeRole == UserRole.ADMIN || activeRole == UserRole.SO) {
                            PembelianScreen(
                                purchases = purchases,
                                catalogProducts = products,
                                onCreatePurchase = viewModel::createPurchase,
                                onDeletePurchase = viewModel::deletePurchase
                            )
                        }
                    }

                    composable(AdimbaRoutes.ROUTE_LAPORAN) {
                        if (activeRole == UserRole.ADMIN) {
                            LaporanScreen(
                                analytics = analytics,
                                storeProfile = storeProfile,
                                onSelectPeriod = viewModel::selectReportPeriod
                            )
                        }
                    }
                }
            }
        }
    }

    activeReceipt?.let { receipt ->
        ReceiptDialog(
            transactionWithItems = receipt,
            storeProfile = storeProfile,
            activeRole = activeRole,
            fromCheckout = receiptFromCheckout,
            allowCopyEditDelete = receiptAllowCopyEditDelete,
            onEditTransaction = viewModel::startEditTransaction,
            onDeleteTransaction = viewModel::deleteTransaction,
            onVoidTransaction = viewModel::voidTransaction,
            onCopyVoidedToCart = { txWithItems ->
                viewModel.copyTransactionToCart(txWithItems) {
                    navigateToDestination(AdimbaDestination.KASIR)
                }
            },
            onDismiss = viewModel::dismissReceipt
        )
    }

    if (editingTransaction != null || isAddingPastTransaction) {
        EditTransactionSheet(
            transactionWithItems = editingTransaction,
            overrideTimestampMillis = editingOverrideTimestamp,
            catalogProducts = products,
            customers = customers,
            onConfirmSaveEdit = viewModel::saveEditedTransaction,
            onConfirmAddPast = viewModel::savePastTransaction,
            onDismiss = viewModel::dismissTransactionEditor
        )
    }

    if (showAdminInbox) {
        AdminInboxSheet(
            notifications = adminNotifications,
            onMarkRead = viewModel::markNotificationRead,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onDeleteNotification = viewModel::deleteNotification,
            onClearAll = viewModel::clearAllNotifications,
            onDismiss = { showAdminInbox = false }
        )
    }

    if (showRoleSwitcher) {
        RoleSwitcherDialog(
            currentRole = activeRole,
            currentUserName = storeProfile.activeUserName,
            cashierUsers = cashierUsers,
            onSwitchViaLogin = viewModel::requestSwitchAccount,
            onLogout = viewModel::logout,
            onDismiss = { showRoleSwitcher = false }
        )
    }

    if (showStoreSettings) {
        StoreSettingsSheet(
            currentProfile = storeProfile,
            activeRole = activeRole,
            managedCategories = managedCategories,
            cashierUsers = cashierUsers,
            onSelectThemeMode = { mode ->
                viewModel.updateThemeMode(mode.storageKey, mode.label)
            },
            onSave = viewModel::saveStoreProfile,
            onSaveCategory = viewModel::saveCategory,
            onDeleteCategory = viewModel::deleteCategory,
            onAddCashierUser = viewModel::addCashierUser,
            onDeleteCashierUser = viewModel::deleteCashierUser,
            onDismiss = { showStoreSettings = false }
        )
    }
}

@Composable
private fun ScrollableBottomNavigationBar(
    destinations: List<AdimbaDestination>,
    currentRoute: String,
    onNavigate: (AdimbaDestination) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { destination ->
                val selected = currentRoute == destination.route
                val isCenterKasir = destination == AdimbaDestination.KASIR
                val tint = when {
                    isCenterKasir -> MaterialTheme.colorScheme.primary
                    selected -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 68.dp, minHeight = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigate(destination) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag(destination.testTag)
                ) {
                    if (isCenterKasir) {
                        DestinationNavIcon(
                            destination = destination,
                            selected = selected
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.secondaryContainer
                                    else Color.Transparent
                                )
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CompositionLocalProvider(LocalContentColor provides tint) {
                                DestinationNavIcon(
                                    destination = destination,
                                    selected = selected
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = destination.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected || isCenterKasir) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DestinationNavIcon(
    destination: AdimbaDestination,
    selected: Boolean
) {
    val iconVector = if (selected) destination.selectedIcon else destination.unselectedIcon
    if (destination == AdimbaDestination.KASIR) {
        Surface(
            shape = CircleShape,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            border = if (selected) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            shadowElevation = if (selected) 4.dp else 1.dp,
            modifier = Modifier.size(width = 48.dp, height = 34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = destination.label,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    } else {
        Icon(
            imageVector = iconVector,
            contentDescription = destination.label
        )
    }
}
