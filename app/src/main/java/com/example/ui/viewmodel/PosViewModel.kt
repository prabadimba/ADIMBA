package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AdimbaApplication
import com.example.data.model.AdimbaDestination
import com.example.data.model.AdminNotificationEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.CartItem
import com.example.data.model.CashierUserEntity
import com.example.data.model.CategoryColorEntity
import com.example.data.model.CheckoutStep
import com.example.data.model.CustomerEntity
import com.example.data.model.EditableTxLineInput
import com.example.data.model.ExpenseEntity
import com.example.data.model.LoginResult
import com.example.data.model.PaymentMethod
import com.example.data.model.PendingAccountSwitch
import com.example.data.model.ProductEntity
import com.example.data.model.ProductUnitEntity
import com.example.data.model.ProductUnitInput
import com.example.data.model.ProductWithUnits
import com.example.data.model.PurchaseLineInput
import com.example.data.model.PurchaseWithItems
import com.example.data.model.ReportPeriod
import com.example.data.model.SalesAnalytics
import com.example.data.model.StoreProfileEntity
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import com.example.data.model.destinationsForRole
import com.example.utils.calculateEffectiveDiscount
import com.example.utils.computeSalesAnalytics
import com.example.utils.exportProductsToXlsxStream
import com.example.utils.formatRupiah
import com.example.utils.importProductsFromXlsxUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PosViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = (application as AdimbaApplication).repository

    val storeProfile: StateFlow<StoreProfileEntity> = repository.storeProfile
        .stateIn(viewModelScope, SharingStarted.Eagerly, StoreProfileEntity())

    val productsWithUnits: StateFlow<List<ProductWithUnits>> = repository.productsWithUnits
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val managedCategories: StateFlow<List<CategoryColorEntity>> = repository.managedCategories
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val categoryColorsMap: StateFlow<Map<String, Int>> = managedCategories
        .map { list -> list.associate { it.categoryName.lowercase() to it.colorIndex } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val transactionsWithItems: StateFlow<List<TransactionWithItems>> = repository.transactionsWithItems
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val purchasesWithItems: StateFlow<List<PurchaseWithItems>> = repository.purchasesWithItems
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val cashierUsers: StateFlow<List<CashierUserEntity>> = repository.cashierUsers
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val adminNotifications: StateFlow<List<AdminNotificationEntity>> = repository.adminNotifications
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val unreadNotificationCount: StateFlow<Int> = adminNotifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val allowedDestinations: StateFlow<List<AdimbaDestination>> = storeProfile
        .map { destinationsForRole(UserRole.fromName(it.activeRole)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, destinationsForRole(UserRole.ADMIN))

    private val _activeDestination = MutableStateFlow(AdimbaDestination.KASIR)
    val activeDestination: StateFlow<AdimbaDestination> = _activeDestination.asStateFlow()

    private val _pendingSwitchAccount = MutableStateFlow<PendingAccountSwitch?>(null)
    val pendingSwitchAccount: StateFlow<PendingAccountSwitch?> = _pendingSwitchAccount.asStateFlow()

    // Kasir UI & Cart
    private val _kasirSearchQuery = MutableStateFlow("")
    val kasirSearchQuery: StateFlow<String> = _kasirSearchQuery.asStateFlow()

    private val _kasirCategoryFilter = MutableStateFlow("Semua")
    val kasirCategoryFilter: StateFlow<String> = _kasirCategoryFilter.asStateFlow()

    private val _kasirAlphabetFilter = MutableStateFlow("Semua")
    val kasirAlphabetFilter: StateFlow<String> = _kasirAlphabetFilter.asStateFlow()

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _checkoutStep = MutableStateFlow(CheckoutStep.CART)
    val checkoutStep: StateFlow<CheckoutStep> = _checkoutStep.asStateFlow()

    private val _discountText = MutableStateFlow("")
    val discountText: StateFlow<String> = _discountText.asStateFlow()

    private val _isTanpaPersenanDiscount = MutableStateFlow(false)
    val isTanpaPersenanDiscount: StateFlow<Boolean> = _isTanpaPersenanDiscount.asStateFlow()

    private val _paymentMethod = MutableStateFlow(PaymentMethod.TUNAI)
    val paymentMethod: StateFlow<PaymentMethod> = _paymentMethod.asStateFlow()

    private val _cashReceivedText = MutableStateFlow("")
    val cashReceivedText: StateFlow<String> = _cashReceivedText.asStateFlow()

    private val _selectedCustomerId = MutableStateFlow<Long?>(null)
    val selectedCustomerId: StateFlow<Long?> = _selectedCustomerId.asStateFlow()

    private val _customerNameText = MutableStateFlow("")
    val customerNameText: StateFlow<String> = _customerNameText.asStateFlow()

    private val _transactionNotes = MutableStateFlow("")
    val transactionNotes: StateFlow<String> = _transactionNotes.asStateFlow()

    val cartSubtotal: StateFlow<Long> = cartItems
        .map { list -> list.sumOf { it.selectedUnit.price * it.quantity.toLong() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    val cartDiscount: StateFlow<Long> = combine(
        cartSubtotal,
        discountText,
        isTanpaPersenanDiscount,
    ) { subtotal, rawDisc, tanpaPersenan ->
        val manual = rawDisc.filter { it.isDigit() }.toLongOrNull() ?: 0L
        calculateEffectiveDiscount(subtotal, manual, tanpaPersenan)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    val cartTotal: StateFlow<Long> = combine(cartSubtotal, cartDiscount) { sub, disc ->
        maxOf(0L, sub - disc)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    val cartTotalQty: StateFlow<Int> = cartItems
        .map { list -> list.sumOf { it.quantity } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    // Produk UI
    private val _produkSearchQuery = MutableStateFlow("")
    val produkSearchQuery: StateFlow<String> = _produkSearchQuery.asStateFlow()

    private val _produkCategoryFilter = MutableStateFlow("Semua")
    val produkCategoryFilter: StateFlow<String> = _produkCategoryFilter.asStateFlow()

    private val _pendingStockDeltas = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val pendingStockDeltas: StateFlow<Map<Long, Int>> = _pendingStockDeltas.asStateFlow()

    // Reports
    private val _selectedReportPeriod = MutableStateFlow(ReportPeriod.TODAY)
    val selectedReportPeriod: StateFlow<ReportPeriod> = _selectedReportPeriod.asStateFlow()

    val salesAnalytics: StateFlow<SalesAnalytics> = combine(
        transactionsWithItems,
        expenses,
        purchasesWithItems,
        productsWithUnits,
        selectedReportPeriod,
    ) { txs, exps, purchs, prods, period ->
        computeSalesAnalytics(txs, exps, purchs, prods, period)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        computeSalesAnalytics(emptyList(), emptyList(), emptyList(), emptyList(), ReportPeriod.TODAY),
    )

    // Dialogs & Snackbars
    private val _latestReceipt = MutableStateFlow<TransactionWithItems?>(null)
    val latestReceipt: StateFlow<TransactionWithItems?> = _latestReceipt.asStateFlow()

    private val _editingTransaction = MutableStateFlow<TransactionWithItems?>(null)
    val editingTransaction: StateFlow<TransactionWithItems?> = _editingTransaction.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        viewModelScope.launch {
            storeProfile.collect { profile ->
                val role = UserRole.fromName(profile.activeRole)
                val allowed = destinationsForRole(role)
                if (_activeDestination.value !in allowed) {
                    _activeDestination.value = defaultDestinationForRole(role)
                }
            }
        }
    }

    fun defaultDestinationForRole(role: UserRole): AdimbaDestination = when (role) {
        UserRole.SO -> AdimbaDestination.PRODUK
        else -> AdimbaDestination.KASIR
    }

    fun setActiveDestination(destination: AdimbaDestination) {
        if (destination in allowedDestinations.value) {
            _activeDestination.value = destination
        }
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    // Auth & Role Switching
    fun loginWithCredentials(username: String, pin: String): LoginResult {
        val cleanUser = username.trim().lowercase()
        val cleanPin = pin.trim()
        val profile = storeProfile.value

        if (cleanUser == profile.adminUsername.trim().lowercase()) {
            if (cleanPin == profile.adminPin.trim()) {
                _pendingSwitchAccount.value = null
                viewModelScope.launch {
                    repository.setActiveSessionUser(UserRole.ADMIN, "Admin", loggedIn = true)
                }
                _activeDestination.value = AdimbaDestination.KASIR
                return LoginResult.Success(UserRole.ADMIN, "Admin")
            }
            return LoginResult.Error("PIN Admin salah")
        }

        val matchedCashier = cashierUsers.value.firstOrNull {
            it.username.trim().lowercase() == cleanUser
        }
        if (matchedCashier != null) {
            if (cleanPin == matchedCashier.pin.trim()) {
                _pendingSwitchAccount.value = null
                viewModelScope.launch {
                    repository.setActiveSessionUser(UserRole.KASIR, matchedCashier.name, loggedIn = true)
                }
                _activeDestination.value = AdimbaDestination.KASIR
                return LoginResult.Success(UserRole.KASIR, matchedCashier.name)
            }
            return LoginResult.Error("PIN untuk ${matchedCashier.name} salah")
        }

        if (cleanUser == profile.kasirUsername.trim().lowercase()) {
            if (cleanPin == profile.kasirPin.trim()) {
                _pendingSwitchAccount.value = null
                viewModelScope.launch {
                    repository.setActiveSessionUser(UserRole.KASIR, "Kasir", loggedIn = true)
                }
                _activeDestination.value = AdimbaDestination.KASIR
                return LoginResult.Success(UserRole.KASIR, "Kasir")
            }
            return LoginResult.Error("PIN Kasir salah")
        }

        if (cleanUser == profile.soUsername.trim().lowercase()) {
            if (cleanPin == profile.soPin.trim()) {
                _pendingSwitchAccount.value = null
                viewModelScope.launch {
                    repository.setActiveSessionUser(UserRole.SO, UserRole.SO.label, loggedIn = true)
                }
                _activeDestination.value = AdimbaDestination.PRODUK
                return LoginResult.Success(UserRole.SO, UserRole.SO.label)
            }
            return LoginResult.Error("PIN SO / Gudang salah")
        }

        return LoginResult.Error("Username tidak dikenali")
    }

    fun requestSwitchAccount(role: UserRole, targetUsername: String? = null) {
        _pendingSwitchAccount.value = PendingAccountSwitch(role = role, targetUsername = targetUsername)
        viewModelScope.launch {
            repository.setLoggedIn(false)
        }
    }

    fun clearPendingSwitchAccount() {
        _pendingSwitchAccount.value = null
    }

    fun logout() {
        _pendingSwitchAccount.value = null
        viewModelScope.launch {
            repository.setLoggedIn(false)
        }
    }

    // Kasir & Cart
    fun setKasirSearchQuery(q: String) {
        _kasirSearchQuery.value = q
    }

    fun setKasirCategoryFilter(cat: String) {
        _kasirCategoryFilter.value = cat
    }

    fun setKasirAlphabetFilter(letter: String) {
        _kasirAlphabetFilter.value = letter
    }

    fun addProductToCart(pw: ProductWithUnits, unit: ProductUnitEntity) {
        _cartItems.update { current ->
            val idx = current.indexOfFirst {
                it.product.id == pw.product.id && it.selectedUnit.unitName == unit.unitName
            }
            if (idx >= 0) {
                current.mapIndexed { i, item ->
                    if (i == idx) item.copy(quantity = item.quantity + 1) else item
                }
            } else {
                current + CartItem(
                    product = pw.product,
                    selectedUnit = unit,
                    quantity = 1,
                    availableUnits = pw.units,
                    stockScale = maxOf(1, pw.product.stockScale),
                )
            }
        }
    }

    fun incrementCartItem(index: Int) {
        _cartItems.update { list ->
            list.mapIndexed { idx, item ->
                if (idx == index) item.copy(quantity = item.quantity + 1) else item
            }
        }
    }

    fun decrementCartItem(index: Int) {
        _cartItems.update { list ->
            val target = list.getOrNull(index) ?: return@update list
            if (target.quantity <= 1) {
                list.filterIndexed { i, _ -> i != index }
            } else {
                list.mapIndexed { i, item ->
                    if (i == index) item.copy(quantity = item.quantity - 1) else item
                }
            }
        }
    }

    fun changeCartItemUnit(index: Int, newUnit: ProductUnitEntity) {
        _cartItems.update { list ->
            list.mapIndexed { idx, item ->
                if (idx == index) item.copy(selectedUnit = newUnit) else item
            }
        }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _checkoutStep.value = CheckoutStep.CART
        _discountText.value = ""
        _isTanpaPersenanDiscount.value = false
        _cashReceivedText.value = ""
        _selectedCustomerId.value = null
        _customerNameText.value = ""
        _transactionNotes.value = ""
    }

    fun setCheckoutStep(step: CheckoutStep) {
        _checkoutStep.value = step
    }

    fun setDiscountText(text: String) {
        _discountText.value = text.filter { it.isDigit() }
    }

    fun setTanpaPersenanDiscount(enabled: Boolean) {
        _isTanpaPersenanDiscount.value = enabled
        if (enabled) {
            _discountText.value = ""
        }
    }

    fun setPaymentMethod(method: PaymentMethod) {
        _paymentMethod.value = method
    }

    fun setCashReceivedText(text: String) {
        _cashReceivedText.value = text.filter { it.isDigit() }
    }

    fun selectCustomerForCheckout(customerId: Long?) {
        _selectedCustomerId.value = customerId
        if (customerId != null) {
            val found = customers.value.firstOrNull { it.id == customerId }
            if (found != null) {
                _customerNameText.value = found.name
            }
        }
    }

    fun setCustomerNameText(text: String) {
        _customerNameText.value = text
    }

    fun setTransactionNotes(text: String) {
        _transactionNotes.value = text
    }

    fun submitCheckout(onSuccess: () -> Unit = {}) {
        val currentCart = cartItems.value
        if (currentCart.isEmpty()) {
            showSnackbar("Keranjang masih kosong")
            return
        }
        val method = paymentMethod.value
        val custId = selectedCustomerId.value
        if (method == PaymentMethod.KASBON && custId == null) {
            showSnackbar("Pilih pelanggan terdaftar untuk metode Kasbon")
            return
        }

        val total = cartTotal.value
        val cashInput = cashReceivedText.value.filter { it.isDigit() }.toLongOrNull()
        val cashReceived = if (method == PaymentMethod.TUNAI) {
            cashInput ?: total
        } else {
            total
        }
        if (method == PaymentMethod.TUNAI && cashReceived < total) {
            showSnackbar("Uang diterima kurang dari total belanja")
            return
        }

        val disc = cartDiscount.value
        val custName = customerNameText.value
        val notes = transactionNotes.value

        viewModelScope.launch {
            runCatching {
                val lines = currentCart.map { Triple(it.product, it.selectedUnit, it.quantity) }
                repository.completeCheckout(
                    lines = lines,
                    discountAmount = disc,
                    paymentMethod = method,
                    amountReceived = cashReceived,
                    customerId = custId,
                    customerName = custName,
                    notes = notes,
                )
            }.onSuccess { savedTx ->
                clearCart()
                _latestReceipt.value = savedTx
                showSnackbar(
                    if (method == PaymentMethod.KASBON) {
                        "Nota Kasbon disimpan (${savedTx.transaction.receiptNumber})"
                    } else {
                        "Transaksi berhasil (${savedTx.transaction.receiptNumber})"
                    }
                )
                onSuccess()
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menyelesaikan transaksi")
            }
        }
    }

    fun copyTransactionToCart(txWithItems: TransactionWithItems) {
        val prodsMap = productsWithUnits.value.associateBy { it.product.id }
        val rebuilt = mutableListOf<CartItem>()
        for (item in txWithItems.items) {
            val pw = prodsMap[item.productId]
            val unit = pw?.units?.firstOrNull {
                it.unitName.equals(item.unitName, ignoreCase = true)
            } ?: pw?.units?.firstOrNull() ?: ProductUnitEntity(
                id = 0L,
                productId = item.productId,
                unitName = item.unitName,
                price = item.unitPrice,
                purchasePrice = item.unitPurchasePrice,
                conversionFactor = maxOf(1, item.conversionFactor),
            )
            val prod = pw?.product ?: ProductEntity(
                id = item.productId,
                name = item.productName,
                sku = "",
                category = "Lainnya",
                price = item.unitPrice,
                purchasePrice = item.unitPurchasePrice,
                stock = 0,
                stockScale = maxOf(1, item.conversionFactor),
                minStock = 0,
                colorTagIndex = 0,
                imagePath = "",
                isActive = true,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            )
            rebuilt.add(
                CartItem(
                    product = prod,
                    selectedUnit = unit,
                    quantity = item.quantity,
                    availableUnits = pw?.units ?: listOf(unit),
                    stockScale = maxOf(1, prod.stockScale),
                )
            )
        }
        _cartItems.value = rebuilt
        _checkoutStep.value = CheckoutStep.CART
        _discountText.value = if (txWithItems.transaction.discountAmount > 0) {
            txWithItems.transaction.discountAmount.toString()
        } else {
            ""
        }
        _isTanpaPersenanDiscount.value = false
        _paymentMethod.value = PaymentMethod.fromName(txWithItems.transaction.paymentMethod)
        _selectedCustomerId.value = txWithItems.transaction.customerId
        _customerNameText.value = txWithItems.transaction.customerName
        _transactionNotes.value = txWithItems.transaction.notes
        _latestReceipt.value = null
        _activeDestination.value = AdimbaDestination.KASIR
        showSnackbar("Item dari nota ${txWithItems.transaction.receiptNumber} disalin ke Keranjang Kasir")
    }

    // Produk & Inventory
    fun setProdukSearchQuery(q: String) {
        _produkSearchQuery.value = q
    }

    fun setProdukCategoryFilter(cat: String) {
        _produkCategoryFilter.value = cat
    }

    fun stageQuickStockDelta(productId: Long, delta: Int) {
        _pendingStockDeltas.update { current ->
            val next = (current[productId] ?: 0) + delta
            if (next == 0) current - productId else current + (productId to next)
        }
    }

    fun discardPendingStockChanges() {
        _pendingStockDeltas.value = emptyMap()
    }

    fun commitPendingStockChanges() {
        val snapshot = _pendingStockDeltas.value
        if (snapshot.isEmpty()) return
        viewModelScope.launch {
            val count = repository.commitQuickStockChanges(snapshot)
            _pendingStockDeltas.value = emptyMap()
            showSnackbar("Stok $count produk berhasil disimpan")
        }
    }

    fun saveProduct(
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
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveProductWithUnits(
                    existingId = existingId,
                    name = name,
                    sku = sku,
                    category = category,
                    stock = stock,
                    minStock = minStock,
                    imagePath = imagePath,
                    colorTagIndex = colorTagIndex,
                    units = units,
                    stockScale = stockScale,
                )
            }.onSuccess {
                showSnackbar(if (existingId != null) "Produk diperbarui" else "Produk baru ditambahkan")
                onComplete()
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menyimpan produk")
            }
        }
    }

    fun archiveProduct(productId: Long) {
        viewModelScope.launch {
            repository.archiveProduct(productId)
            showSnackbar("Produk diarsipkan")
        }
    }

    fun seedStarterCatalog() {
        viewModelScope.launch {
            val count = repository.seedStarterCatalog()
            if (count > 0) {
                showSnackbar("$count produk contoh berhasil dimuat")
            } else {
                showSnackbar("Katalog produk sudah terisi")
            }
        }
    }

    fun exportCatalogToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val prods = productsWithUnits.value
                val catColors = categoryColorsMap.value
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        exportProductsToXlsxStream(out, prods, catColors)
                    } ?: throw IllegalStateException("Tidak dapat membuat file tujuan")
                }
            }.onSuccess {
                showSnackbar("Export Excel (.xlsx) berhasil")
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal export Excel")
            }
        }
    }

    fun importCatalogFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val rows = withContext(Dispatchers.IO) {
                    importProductsFromXlsxUri(appContext, uri)
                }
                if (rows.isEmpty()) {
                    throw IllegalStateException("Tidak ada baris produk valid pada file Excel (pastikan harga beli & jual > 0)")
                }
                repository.importProductsFromExcel(rows)
            }.onSuccess { summary ->
                showSnackbar(
                    "Import selesai: ${summary.insertedCount} baru, ${summary.updatedCount} diperbarui, ${summary.skippedCount} dilewati"
                )
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal membaca file Excel (.xlsx)")
            }
        }
    }

    // Categories
    fun saveCategory(oldName: String?, newName: String, colorIndex: Int) {
        viewModelScope.launch {
            runCatching {
                repository.saveCategory(oldName, newName, colorIndex)
            }.onSuccess {
                showSnackbar("Kategori disimpan")
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menyimpan kategori")
            }
        }
    }

    fun deleteCategory(categoryName: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryName)
            showSnackbar("Kategori \"$categoryName\" dihapus")
        }
    }

    // Customers
    fun saveCustomer(
        existingId: Long?,
        name: String,
        phone: String,
        address: String,
        kasbonBalance: Long,
        notes: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveCustomer(existingId, name, phone, address, kasbonBalance, notes)
            }.onSuccess {
                showSnackbar(if (existingId != null) "Data pelanggan diperbarui" else "Pelanggan ditambahkan")
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menyimpan pelanggan")
            }
        }
    }

    fun deleteCustomer(customerId: Long) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            showSnackbar("Pelanggan dihapus")
        }
    }

    fun payCustomerKasbon(customerId: Long, paidAmount: Long) {
        viewModelScope.launch {
            repository.payCustomerKasbon(customerId, paidAmount)
            showSnackbar("Pembayaran kasbon ${formatRupiah(paidAmount)} dicatat")
        }
    }

    fun seedStarterCustomers() {
        viewModelScope.launch {
            val added = repository.seedStarterCustomers()
            showSnackbar(
                if (added > 0) "$added pelanggan contoh ditambahkan" else "Daftar pelanggan sudah terisi"
            )
        }
    }

    // Transactions & History
    fun showReceipt(tx: TransactionWithItems) {
        _latestReceipt.value = tx
    }

    fun dismissReceipt() {
        _latestReceipt.value = null
    }

    fun setEditingTransaction(tx: TransactionWithItems?) {
        _editingTransaction.value = tx
    }

    fun openKasbonTransactionForEdit(tx: TransactionWithItems) {
        val role = UserRole.fromName(storeProfile.value.activeRole)
        val status = TransactionStatus.fromName(tx.transaction.status)
        if (role != UserRole.ADMIN && status != TransactionStatus.UNPAID) {
            showSnackbar("Kasir hanya dapat mengedit nota Kasbon Belum Lunas")
            return
        }
        _latestReceipt.value = null
        _editingTransaction.value = tx
    }

    fun voidTransaction(transactionId: Long) {
        val role = UserRole.fromName(storeProfile.value.activeRole)
        viewModelScope.launch {
            repository.voidTransaction(transactionId, role)
            showSnackbar("Transaksi dibatalkan & stok dikembalikan")
        }
    }

    fun deleteTransaction(transactionId: Long) {
        val role = UserRole.fromName(storeProfile.value.activeRole)
        viewModelScope.launch {
            repository.deleteTransaction(transactionId, role)
            showSnackbar("Riwayat transaksi dihapus")
        }
    }

    fun updateTransaction(
        transactionId: Long,
        lines: List<EditableTxLineInput>,
        discountAmount: Long,
        paymentMethod: PaymentMethod,
        amountReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        newCreatedAt: Long?,
        onComplete: () -> Unit = {},
    ) {
        val role = UserRole.fromName(storeProfile.value.activeRole)
        viewModelScope.launch {
            runCatching {
                val resolved = repository.resolveEditableLines(lines)
                repository.updateTransactionWithItems(
                    transactionId = transactionId,
                    newLines = resolved,
                    discountAmount = discountAmount,
                    paymentMethod = paymentMethod,
                    amountReceived = amountReceived,
                    customerId = customerId,
                    customerName = customerName,
                    notes = notes,
                    actorRole = role,
                    newCreatedAt = newCreatedAt,
                )
            }.onSuccess { updated ->
                _editingTransaction.value = null
                if (updated != null) {
                    _latestReceipt.value = updated
                }
                showSnackbar("Transaksi diperbarui")
                onComplete()
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal memperbarui transaksi")
            }
        }
    }

    fun addPastTransaction(
        lines: List<EditableTxLineInput>,
        discountAmount: Long,
        paymentMethod: PaymentMethod,
        amountReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        createdAt: Long,
        onComplete: () -> Unit = {},
    ) {
        val role = UserRole.fromName(storeProfile.value.activeRole)
        viewModelScope.launch {
            runCatching {
                val resolved = repository.resolveEditableLines(lines)
                repository.completeCheckout(
                    lines = resolved,
                    discountAmount = discountAmount,
                    paymentMethod = paymentMethod,
                    amountReceived = amountReceived,
                    customerId = customerId,
                    customerName = customerName,
                    notes = notes,
                    createdAt = createdAt,
                    addPastNotificationRole = role,
                )
            }.onSuccess { saved ->
                _latestReceipt.value = saved
                showSnackbar("Transaksi lampau ditambahkan (${saved.transaction.receiptNumber})")
                onComplete()
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menambah transaksi lampau")
            }
        }
    }

    // Expenses
    fun saveExpense(
        existingId: Long?,
        title: String,
        category: String,
        amount: Long,
        notes: String,
        createdAt: Long,
    ) {
        val role = UserRole.fromName(storeProfile.value.activeRole)
        viewModelScope.launch {
            runCatching {
                repository.saveExpense(existingId, title, category, amount, notes, createdAt, role)
            }.onSuccess {
                showSnackbar(if (existingId != null) "Pengeluaran diperbarui" else "Pengeluaran dicatat")
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menyimpan pengeluaran")
            }
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
            showSnackbar("Pengeluaran dihapus")
        }
    }

    // Purchases
    fun createPurchase(
        supplierName: String,
        createdAt: Long,
        notes: String,
        lines: List<PurchaseLineInput>,
        invoiceImagePath: String,
        onComplete: () -> Unit = {},
    ) {
        val role = UserRole.fromName(storeProfile.value.activeRole)
        viewModelScope.launch {
            runCatching {
                repository.createPurchase(supplierName, createdAt, notes, lines, invoiceImagePath, role)
            }.onSuccess {
                showSnackbar("Pembelian barang & restock stok berhasil disimpan")
                onComplete()
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menyimpan pembelian")
            }
        }
    }

    fun deletePurchase(purchaseId: Long) {
        viewModelScope.launch {
            repository.deletePurchase(purchaseId)
            showSnackbar("Catatan pembelian dihapus & stok disesuaikan")
        }
    }

    // Reports
    fun setSelectedReportPeriod(period: ReportPeriod) {
        _selectedReportPeriod.value = period
    }

    // Settings, Cashiers & Notifications
    fun saveStoreProfile(updated: StoreProfileEntity) {
        viewModelScope.launch {
            repository.saveStoreProfile(updated)
            showSnackbar("Pengaturan toko disimpan")
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.updateThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val current = AppThemeMode.fromName(storeProfile.value.themeMode)
        val next = when (current) {
            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.SYSTEM
        }
        updateThemeMode(next)
        showSnackbar("Tema: ${next.label}")
    }

    fun addCashierUser(name: String, username: String, pin: String) {
        viewModelScope.launch {
            runCatching {
                require(name.trim().isNotEmpty() && username.trim().isNotEmpty() && pin.trim().isNotEmpty()) {
                    "Nama, username, dan PIN wajib diisi"
                }
                repository.addCashierUser(name, username, pin)
            }.onSuccess {
                showSnackbar("Akun kasir ditambahkan")
            }.onFailure { err ->
                showSnackbar(err.message ?: "Gagal menambah kasir")
            }
        }
    }

    fun deleteCashierUser(id: Long) {
        viewModelScope.launch {
            repository.deleteCashierUser(id)
            showSnackbar("Akun kasir dihapus")
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead() }
    }

    fun deleteNotification(id: Long) {
        viewModelScope.launch { repository.deleteNotification(id) }
    }

    fun clearAllNotifications() {
        viewModelScope.launch { repository.clearAllNotifications() }
    }
}
