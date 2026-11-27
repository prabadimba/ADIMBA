package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.data.local.entity.AdminNotificationEntity
import com.example.data.local.entity.CashierUserEntity
import com.example.data.local.entity.CategoryColorEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.data.local.entity.PurchaseWithItems
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import com.example.data.repository.CheckoutLineInput
import com.example.data.repository.PosRepository
import com.example.data.repository.ProductUnitInput
import com.example.data.repository.PurchaseLineInput
import com.example.util.CurrencyFormatter
import com.example.util.DiscountCalculator
import com.example.util.ProductExcelHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CartLineKey(
    val productId: Long,
    val unitId: Long
)

data class CartItem(
    val product: ProductEntity,
    val unit: ProductUnitEntity,
    val quantity: Int
) {
    val key: CartLineKey get() = CartLineKey(product.id, unit.id)
    val lineTotal: Long get() = unit.price * quantity
    val baseUnitsUsed: Int get() = quantity * unit.conversionFactor.coerceAtLeast(1)
}

data class CheckoutDraft(
    val discountText: String = "",
    val isTanpaPersenan: Boolean = false,
    val selectedCustomerId: Long? = null,
    val customerName: String = "",
    val notes: String = "",
    val paymentMethod: String = PaymentMethods.TUNAI,
    val cashReceivedText: String = ""
) {
    val discountAmount: Long get() = discountText.filter(Char::isDigit).toLongOrNull() ?: 0L
    val cashReceivedAmount: Long get() = cashReceivedText.filter(Char::isDigit).toLongOrNull() ?: 0L

    fun effectiveDiscount(subtotal: Long): Long = DiscountCalculator.calculateEffectiveDiscount(
        subtotal = subtotal,
        manualDiscount = discountAmount,
        isTanpaPersenan = isTanpaPersenan
    )
}

data class KasirUiState(
    val searchQuery: String = "",
    val selectedCategory: String = "Semua",
    val selectedUnitByProduct: Map<Long, Long> = emptyMap(),
    val cartQuantities: Map<CartLineKey, Int> = emptyMap(),
    val checkoutDraft: CheckoutDraft = CheckoutDraft(),
    val isCheckingOut: Boolean = false
)

class PosViewModel(
    private val repository: PosRepository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    companion object {
        private const val KEY_IS_LOGGED_IN = "adimba_is_logged_in"
    }

    init {
        viewModelScope.launch {
            repository.initializeDefaultsIfNeeded()
        }
    }

    val isLoggedIn: StateFlow<Boolean> = savedStateHandle.getStateFlow(KEY_IS_LOGGED_IN, false)

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    val products: StateFlow<List<ProductWithUnits>> = repository.activeProductsWithUnits
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val categoryColors: StateFlow<Map<String, Int>> = repository.categoryColors
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val managedCategories: StateFlow<List<CategoryColorEntity>> = repository.managedCategories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val cashierUsers: StateFlow<List<CashierUserEntity>> = repository.cashierUsers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val transactions: StateFlow<List<TransactionWithItems>> = repository.transactionsWithItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expenses
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val purchases: StateFlow<List<PurchaseWithItems>> = repository.purchasesWithItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val storeProfile: StateFlow<StoreProfileEntity> = repository.storeProfile
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StoreProfileEntity()
        )

    val adminNotifications: StateFlow<List<AdminNotificationEntity>> = repository.adminNotifications
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val unreadNotificationCount: StateFlow<Int> = repository.unreadAdminNotificationCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    private val _kasirState = MutableStateFlow(KasirUiState())
    val kasirState: StateFlow<KasirUiState> = _kasirState.asStateFlow()

    private val _selectedReportPeriod = MutableStateFlow(ReportPeriod.TODAY)
    val selectedReportPeriod: StateFlow<ReportPeriod> = _selectedReportPeriod.asStateFlow()

    private val _activeReceipt = MutableStateFlow<TransactionWithItems?>(null)
    val activeReceipt: StateFlow<TransactionWithItems?> = _activeReceipt.asStateFlow()

    private val _receiptOpenedFromCheckout = MutableStateFlow(false)
    val receiptOpenedFromCheckout: StateFlow<Boolean> = _receiptOpenedFromCheckout.asStateFlow()

    private val _receiptAllowCopyEditDelete = MutableStateFlow(true)
    val receiptAllowCopyEditDelete: StateFlow<Boolean> = _receiptAllowCopyEditDelete.asStateFlow()

    private val _preferredLoginRole = MutableStateFlow<UserRole?>(null)
    val preferredLoginRole: StateFlow<UserRole?> = _preferredLoginRole.asStateFlow()

    private val _preferredLoginUsername = MutableStateFlow<String?>(null)
    val preferredLoginUsername: StateFlow<String?> = _preferredLoginUsername.asStateFlow()

    private val _editingTransaction = MutableStateFlow<TransactionWithItems?>(null)
    val editingTransaction: StateFlow<TransactionWithItems?> = _editingTransaction.asStateFlow()

    private val _editingTransactionOverrideTimestamp = MutableStateFlow<Long?>(null)
    val editingTransactionOverrideTimestamp: StateFlow<Long?> = _editingTransactionOverrideTimestamp.asStateFlow()

    private val _isAddingPastTransaction = MutableStateFlow(false)
    val isAddingPastTransaction: StateFlow<Boolean> = _isAddingPastTransaction.asStateFlow()

    private val _openCartSignal = MutableStateFlow(0)
    val openCartSignal: StateFlow<Int> = _openCartSignal.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val cartItems: StateFlow<List<CartItem>> = combine(products, _kasirState) { productList, state ->
        val productMap = productList.associateBy { it.product.id }
        state.cartQuantities.mapNotNull { (key, qty) ->
            val productWithUnits = productMap[key.productId] ?: return@mapNotNull null
            val unit = productWithUnits.units.firstOrNull { it.id == key.unitId }
                ?: productWithUnits.defaultUnit
            if (qty <= 0) null else CartItem(
                product = productWithUnits.product,
                unit = unit,
                quantity = qty
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val categories: StateFlow<List<String>> = combine(products, managedCategories) { list, managed ->
        val dynamic = (managed.map { it.categoryName } + list.map { it.product.category })
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sorted()
        listOf("Semua") + dynamic
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = listOf("Semua")
    )

    val analytics: StateFlow<SalesAnalytics> = combine(
        transactions,
        expenses,
        purchases,
        products,
        _selectedReportPeriod
    ) { allTx, allExpenses, allPurchases, allProducts, period ->
        SalesAnalyticsCalculator.compute(allTx, allExpenses, allPurchases, allProducts, period)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SalesAnalyticsCalculator.empty(ReportPeriod.TODAY)
        )

    // ---- AUTHENTICATION & SESSION ----

    fun clearLoginError() {
        _loginError.value = null
    }

    fun login(username: String, pin: String) {
        val cleanUser = username.trim()
        val cleanPin = pin.trim()
        viewModelScope.launch {
            repository.initializeDefaultsIfNeeded()
            val profile = repository.getStoreProfileSnapshot()
            val kasirList = repository.getAllCashierUsers()

            val matchesAdmin = cleanUser.equals(profile.adminUsername, ignoreCase = true) &&
                (profile.adminPin.isBlank() || cleanPin == profile.adminPin)
            val matchedKasir = kasirList.firstOrNull { kasir ->
                cleanUser.equals(kasir.username, ignoreCase = true) &&
                    (kasir.pin.isBlank() || cleanPin == kasir.pin)
            }
            val matchesSo = cleanUser.equals(profile.soUsername, ignoreCase = true) &&
                (profile.soPin.isBlank() || cleanPin == profile.soPin)

            when {
                matchesAdmin -> {
                    repository.updateActiveSession(UserRole.ADMIN, "Admin")
                    _loginError.value = null
                    _preferredLoginRole.value = null
                    _preferredLoginUsername.value = null
                    savedStateHandle[KEY_IS_LOGGED_IN] = true
                }
                matchedKasir != null -> {
                    repository.updateActiveSession(
                        UserRole.KASIR,
                        matchedKasir.name.ifBlank { matchedKasir.username }
                    )
                    _loginError.value = null
                    _preferredLoginRole.value = null
                    _preferredLoginUsername.value = null
                    savedStateHandle[KEY_IS_LOGGED_IN] = true
                }
                matchesSo -> {
                    repository.updateActiveSession(UserRole.SO, "SO")
                    _loginError.value = null
                    _preferredLoginRole.value = null
                    _preferredLoginUsername.value = null
                    savedStateHandle[KEY_IS_LOGGED_IN] = true
                }
                else -> {
                    _loginError.value = "Username atau PIN tidak sesuai"
                }
            }
        }
    }

    fun logout() {
        _activeReceipt.value = null
        _receiptAllowCopyEditDelete.value = true
        _editingTransaction.value = null
        _editingTransactionOverrideTimestamp.value = null
        _isAddingPastTransaction.value = false
        _loginError.value = null
        savedStateHandle[KEY_IS_LOGGED_IN] = false
    }

    fun requestSwitchAccount(targetRole: UserRole? = null, targetUsername: String? = null) {
        _preferredLoginRole.value = targetRole
        _preferredLoginUsername.value = targetUsername?.takeIf { it.isNotBlank() }
        logout()
    }

    // ---- KASIR & CHECKOUT ----

    fun updateKasirSearch(query: String) {
        _kasirState.update { it.copy(searchQuery = query) }
    }

    fun selectKasirCategory(category: String) {
        _kasirState.update { it.copy(selectedCategory = category) }
    }

    fun selectProductUnit(productId: Long, unitId: Long) {
        _kasirState.update { state ->
            val updated = state.selectedUnitByProduct.toMutableMap()
            updated[productId] = unitId
            state.copy(selectedUnitByProduct = updated)
        }
    }

    fun addToCart(productWithUnits: ProductWithUnits, unit: ProductUnitEntity) {
        val product = productWithUnits.product
        val factor = unit.conversionFactor.coerceAtLeast(1)
        val defaultUnitName = productWithUnits.defaultUnit.unitName
        val availInDefault = CurrencyFormatter.formatStockAmount(product.stock, product.stockScale)
        if (product.stock < factor) {
            _snackbarMessage.value = if (product.stock <= 0) {
                "Stok ${product.name} sedang habis"
            } else {
                "Stok ${product.name} ($availInDefault $defaultUnitName) tidak cukup untuk 1 ${unit.unitName}"
            }
            return
        }

        _kasirState.update { state ->
            val usedBaseUnits = state.cartQuantities.entries
                .filter { it.key.productId == product.id }
                .sumOf { entry ->
                    val entryUnit = productWithUnits.units.firstOrNull { it.id == entry.key.unitId }
                        ?: productWithUnits.defaultUnit
                    entry.value * entryUnit.conversionFactor.coerceAtLeast(1)
                }

            if (usedBaseUnits + factor > product.stock) {
                _snackbarMessage.value = "Stok maksimal ${product.name} ($availInDefault $defaultUnitName) tercapai"
                return@update state
            }

            val key = CartLineKey(product.id, unit.id)
            val currentQty = state.cartQuantities[key] ?: 0
            val updated = state.cartQuantities.toMutableMap()
            updated[key] = currentQty + 1
            state.copy(cartQuantities = updated)
        }
    }

    fun decrementFromCart(productId: Long, unitId: Long) {
        _kasirState.update { state ->
            val key = CartLineKey(productId, unitId)
            val currentQty = state.cartQuantities[key] ?: return@update state
            val updated = state.cartQuantities.toMutableMap()
            if (currentQty <= 1) {
                updated.remove(key)
            } else {
                updated[key] = currentQty - 1
            }
            state.copy(cartQuantities = updated)
        }
    }

    fun removeFromCart(productId: Long, unitId: Long) {
        _kasirState.update { state ->
            val updated = state.cartQuantities.toMutableMap()
            updated.remove(CartLineKey(productId, unitId))
            state.copy(cartQuantities = updated)
        }
    }

    fun clearCart() {
        _kasirState.update {
            it.copy(
                cartQuantities = emptyMap(),
                checkoutDraft = CheckoutDraft()
            )
        }
    }

    fun updateCheckoutDraft(transform: (CheckoutDraft) -> CheckoutDraft) {
        _kasirState.update { it.copy(checkoutDraft = transform(it.checkoutDraft)) }
    }

    fun selectCheckoutCustomer(customer: CustomerEntity?) {
        _kasirState.update { state ->
            state.copy(
                checkoutDraft = state.checkoutDraft.copy(
                    selectedCustomerId = customer?.id,
                    customerName = customer?.name ?: ""
                )
            )
        }
    }

    fun setExactCash(total: Long) {
        _kasirState.update {
            it.copy(checkoutDraft = it.checkoutDraft.copy(cashReceivedText = total.toString()))
        }
    }

    fun completeCheckout(onSuccess: () -> Unit) {
        val currentItems = cartItems.value
        if (currentItems.isEmpty()) {
            _snackbarMessage.value = "Keranjang masih kosong"
            return
        }
        val draft = _kasirState.value.checkoutDraft
        val subtotal = currentItems.sumOf { it.lineTotal }
        val discount = draft.effectiveDiscount(subtotal)
        val total = (subtotal - discount).coerceAtLeast(0L)

        if (draft.paymentMethod == PaymentMethods.KASBON && draft.selectedCustomerId == null) {
            _snackbarMessage.value = "Metode Kasbon wajib memilih pelanggan dari data Pelanggan"
            return
        }

        if (draft.paymentMethod == PaymentMethods.TUNAI && draft.cashReceivedAmount < total) {
            _snackbarMessage.value = "Uang tunai kurang dari total tagihan"
            return
        }

        viewModelScope.launch {
            _kasirState.update { it.copy(isCheckingOut = true) }
            try {
                val receipt = repository.completeCheckout(
                    lines = currentItems.map { CheckoutLineInput(it.product, it.unit, it.quantity) },
                    discountAmount = discount,
                    paymentMethod = draft.paymentMethod,
                    cashReceived = if (draft.paymentMethod == PaymentMethods.TUNAI) {
                        draft.cashReceivedAmount
                    } else if (draft.paymentMethod == PaymentMethods.KASBON) {
                        0L
                    } else {
                        total
                    },
                    customerId = draft.selectedCustomerId,
                    customerName = draft.customerName,
                    notes = draft.notes
                )
                _kasirState.update {
                    it.copy(
                        cartQuantities = emptyMap(),
                        checkoutDraft = CheckoutDraft(),
                        isCheckingOut = false
                    )
                }
                _receiptOpenedFromCheckout.value = true
                _receiptAllowCopyEditDelete.value = true
                _activeReceipt.value = receipt
                onSuccess()
            } catch (e: Exception) {
                _kasirState.update { it.copy(isCheckingOut = false) }
                _snackbarMessage.value = e.message ?: "Gagal menyimpan transaksi"
            }
        }
    }

    // ---- RECEIPT, EDIT & PAST TRANSACTION (ADMIN) ----

    fun openReceipt(transactionWithItems: TransactionWithItems, allowCopyEditDelete: Boolean = true) {
        _receiptOpenedFromCheckout.value = false
        _receiptAllowCopyEditDelete.value = allowCopyEditDelete
        _activeReceipt.value = transactionWithItems
    }

    fun openCustomerHistoryReceipt(transactionWithItems: TransactionWithItems) {
        openReceipt(transactionWithItems, allowCopyEditDelete = false)
    }

    fun dismissReceipt() {
        _activeReceipt.value = null
        _receiptAllowCopyEditDelete.value = true
    }

    fun startEditTransaction(transactionWithItems: TransactionWithItems) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        val canEdit = currentRole == UserRole.ADMIN ||
            (currentRole == UserRole.KASIR && transactionWithItems.transaction.isCustomerKasbon())
        if (!canEdit) {
            _snackbarMessage.value = "Hanya Admin yang berwenang mengedit riwayat transaksi non-Kasbon"
            return
        }
        _activeReceipt.value = null
        _isAddingPastTransaction.value = false
        _editingTransactionOverrideTimestamp.value = null
        _editingTransaction.value = transactionWithItems
    }

    fun openKasbonTransactionForEdit(transactionWithItems: TransactionWithItems) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        _isAddingPastTransaction.value = false
        if (currentRole == UserRole.ADMIN || currentRole == UserRole.KASIR) {
            _activeReceipt.value = null
            _editingTransactionOverrideTimestamp.value = System.currentTimeMillis()
            _editingTransaction.value = transactionWithItems
        } else {
            _editingTransaction.value = null
            _editingTransactionOverrideTimestamp.value = null
            _receiptOpenedFromCheckout.value = false
            _receiptAllowCopyEditDelete.value = true
            _activeReceipt.value = transactionWithItems
            _snackbarMessage.value = "Detail transaksi Kasbon dibuka"
        }
    }

    fun startAddPastTransaction() {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN) {
            _snackbarMessage.value = "Hanya Admin yang dapat menambahkan transaksi lampau"
            return
        }
        _editingTransactionOverrideTimestamp.value = null
        _editingTransaction.value = null
        _isAddingPastTransaction.value = true
    }

    fun dismissTransactionEditor() {
        _editingTransaction.value = null
        _editingTransactionOverrideTimestamp.value = null
        _isAddingPastTransaction.value = false
    }

    fun saveEditedTransaction(
        transactionId: Long,
        newLines: List<CheckoutLineInput>,
        discountAmount: Long,
        paymentMethod: String,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        newCreatedAt: Long
    ) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN && currentRole != UserRole.KASIR) {
            _snackbarMessage.value = "Anda tidak berwenang menyimpan perubahan transaksi"
            return
        }
        viewModelScope.launch {
            val canSave = currentRole == UserRole.ADMIN ||
                (_editingTransaction.value?.transaction?.let {
                    it.id == transactionId && it.isCustomerKasbon()
                } == true) ||
                repository.isKasbonTransaction(transactionId)
            if (!canSave) {
                _snackbarMessage.value = "Hanya Admin yang berwenang menyimpan perubahan transaksi non-Kasbon"
                return@launch
            }
            try {
                val updated = repository.updateTransactionWithItems(
                    transactionId = transactionId,
                    newLines = newLines,
                    discountAmount = discountAmount,
                    paymentMethod = paymentMethod,
                    cashReceived = cashReceived,
                    customerId = customerId,
                    customerName = customerName,
                    notes = notes,
                    actorRole = currentRole,
                    newCreatedAt = newCreatedAt
                )
                _editingTransaction.value = null
                _editingTransactionOverrideTimestamp.value = null
                if (updated != null) {
                    _receiptOpenedFromCheckout.value = false
                    _receiptAllowCopyEditDelete.value = true
                    _activeReceipt.value = updated
                }
                _snackbarMessage.value = "Perubahan transaksi disimpan & stok disinkronkan"
            } catch (e: Exception) {
                _snackbarMessage.value = e.message ?: "Gagal memperbarui transaksi"
            }
        }
    }

    fun savePastTransaction(
        newLines: List<CheckoutLineInput>,
        discountAmount: Long,
        paymentMethod: String,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        createdAt: Long
    ) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN) {
            _snackbarMessage.value = "Hanya Admin yang dapat menambahkan transaksi lampau"
            return
        }
        viewModelScope.launch {
            try {
                val added = repository.addPastTransaction(
                    lines = newLines,
                    discountAmount = discountAmount,
                    paymentMethod = paymentMethod,
                    cashReceived = cashReceived,
                    customerId = customerId,
                    customerName = customerName,
                    notes = notes,
                    createdAt = createdAt,
                    actorRole = currentRole
                )
                _isAddingPastTransaction.value = false
                _receiptOpenedFromCheckout.value = false
                _receiptAllowCopyEditDelete.value = true
                _activeReceipt.value = added
                _snackbarMessage.value = "Transaksi lampau ditambahkan (${added.transaction.receiptNumber})"
            } catch (e: Exception) {
                _snackbarMessage.value = e.message ?: "Gagal menambahkan transaksi"
            }
        }
    }

    fun deleteTransaction(transactionId: Long) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN && currentRole != UserRole.KASIR) {
            _snackbarMessage.value = "Anda tidak berwenang menghapus riwayat transaksi"
            return
        }
        viewModelScope.launch {
            val canDelete = currentRole == UserRole.ADMIN ||
                repository.isKasbonTransaction(transactionId)
            if (!canDelete) {
                _snackbarMessage.value = "Hanya Admin yang berwenang menghapus riwayat transaksi non-Kasbon"
                return@launch
            }
            repository.deleteTransaction(transactionId, currentRole)
            if (_activeReceipt.value?.transaction?.id == transactionId) {
                _activeReceipt.value = null
            }
            _snackbarMessage.value = "Riwayat transaksi dihapus & stok disesuaikan"
        }
    }

    fun consumeOpenCartSignal() {
        _openCartSignal.value = 0
    }

    fun copyVoidedTransactionToCart(
        transactionWithItems: TransactionWithItems,
        onNavigateToKasir: () -> Unit = {}
    ) {
        copyTransactionToCart(transactionWithItems, onNavigateToKasir)
    }

    fun copyTransactionToCart(
        transactionWithItems: TransactionWithItems,
        onNavigateToKasir: () -> Unit = {}
    ) {
        val tx = transactionWithItems.transaction
        val activeList = products.value
        val newCart = mutableMapOf<CartLineKey, Int>()
        val updatedSelectedUnits = _kasirState.value.selectedUnitByProduct.toMutableMap()
        val usedBaseUnitsByProduct = mutableMapOf<Long, Int>()
        var copiedLineCount = 0
        var partialOrMissingCount = 0

        transactionWithItems.items.forEach { oldItem ->
            val targetProduct = activeList.firstOrNull { it.product.id == oldItem.productId }
                ?: activeList.firstOrNull { it.product.name.equals(oldItem.productName, ignoreCase = true) }
            if (targetProduct == null) {
                partialOrMissingCount++
                return@forEach
            }
            val unit = targetProduct.units.firstOrNull { it.unitName.equals(oldItem.unitName, ignoreCase = true) }
                ?: targetProduct.defaultUnit
            val factor = unit.conversionFactor.coerceAtLeast(1)
            val alreadyUsed = usedBaseUnitsByProduct[targetProduct.product.id] ?: 0
            val availableBase = (targetProduct.product.stock - alreadyUsed).coerceAtLeast(0)
            val maxQty = availableBase / factor
            val qtyToAdd = oldItem.quantity.coerceAtMost(maxQty)
            if (qtyToAdd <= 0) {
                partialOrMissingCount++
                return@forEach
            }
            if (qtyToAdd < oldItem.quantity) {
                partialOrMissingCount++
            }
            val key = CartLineKey(targetProduct.product.id, unit.id)
            newCart[key] = (newCart[key] ?: 0) + qtyToAdd
            updatedSelectedUnits[targetProduct.product.id] = unit.id
            usedBaseUnitsByProduct[targetProduct.product.id] = alreadyUsed + (qtyToAdd * factor)
            copiedLineCount++
        }

        if (newCart.isEmpty()) {
            _snackbarMessage.value = "Produk dari nota ${tx.receiptNumber} tidak tersedia atau stok habis"
            return
        }

        val matchedCustomer = tx.customerId?.let { cid ->
            customers.value.firstOrNull { it.id == cid }
        }
        val nextDraft = CheckoutDraft(
            selectedCustomerId = matchedCustomer?.id,
            customerName = matchedCustomer?.name
                ?: tx.customerName.takeIf { !it.equals("Pelanggan Umum", ignoreCase = true) }.orEmpty()
        )

        _kasirState.update { state ->
            state.copy(
                cartQuantities = newCart,
                selectedUnitByProduct = updatedSelectedUnits,
                checkoutDraft = nextDraft
            )
        }
        _activeReceipt.value = null
        _openCartSignal.update { it + 1 }
        onNavigateToKasir()

        _snackbarMessage.value = if (partialOrMissingCount > 0) {
            "$copiedLineCount jenis barang dari ${tx.receiptNumber} disalin ke Keranjang (sebagian disesuaikan stok)"
        } else {
            "Daftar produk dari ${tx.receiptNumber} disalin ke Keranjang"
        }
    }

    fun voidTransaction(transactionId: Long) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        viewModelScope.launch {
            repository.voidTransaction(transactionId, currentRole)
            val current = _activeReceipt.value
            if (current?.transaction?.id == transactionId) {
                _activeReceipt.value = current.copy(
                    transaction = current.transaction.copy(status = TransactionStatus.VOIDED)
                )
            }
            _snackbarMessage.value = if (currentRole == UserRole.KASIR) {
                "Transaksi dibatalkan, stok dikembalikan, & pemberitahuan dikirim ke Admin"
            } else {
                "Transaksi dibatalkan & stok dikembalikan"
            }
        }
    }

    // ---- PRODUCTS ----

    fun saveProductWithUnits(
        existingId: Long?,
        name: String,
        sku: String,
        category: String,
        purchasePrice: Long = 0L,
        stock: Int,
        minStock: Int,
        imagePath: String,
        colorTagIndex: Int,
        units: List<ProductUnitInput>,
        stockScale: Int = 1
    ) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang menambah atau mengedit produk"
            return
        }
        viewModelScope.launch {
            repository.saveProductWithUnits(
                existingId = existingId,
                name = name,
                sku = sku,
                category = category,
                purchasePrice = purchasePrice,
                stock = stock,
                minStock = minStock,
                imagePath = imagePath,
                colorTagIndex = colorTagIndex,
                units = units,
                stockScale = stockScale
            )
            _snackbarMessage.value = if (existingId == null) {
                "Produk \"$name\" ditambahkan"
            } else {
                "Produk \"$name\" diperbarui"
            }
        }
    }

    fun adjustStock(productId: Long, delta: Int) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang mengubah stok produk"
            return
        }
        viewModelScope.launch {
            repository.adjustProductStock(productId, delta)
        }
    }

    fun commitQuickStockChanges(deltas: Map<Long, Int>) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang mengubah stok produk"
            return
        }
        viewModelScope.launch {
            val count = repository.commitQuickStockChanges(deltas)
            if (count > 0) {
                _snackbarMessage.value = "Perubahan stok untuk $count produk disimpan"
            }
        }
    }

    fun archiveProduct(product: ProductEntity) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang menghapus produk"
            return
        }
        viewModelScope.launch {
            _kasirState.update { state ->
                val updatedCart = state.cartQuantities.filterKeys { it.productId != product.id }
                val updatedUnits = state.selectedUnitByProduct - product.id
                state.copy(
                    cartQuantities = updatedCart,
                    selectedUnitByProduct = updatedUnits
                )
            }
            repository.archiveProduct(product.id)
            _snackbarMessage.value = "Produk \"${product.name}\" dihapus dari katalog"
        }
    }

    fun exportProductsExcel(context: Context, destinationUri: Uri) {
        viewModelScope.launch {
            try {
                val productSnapshot = products.value
                val colorSnapshot = categoryColors.value
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        ProductExcelHelper.exportProductsToXlsx(
                            products = productSnapshot,
                            categoryColors = colorSnapshot,
                            outputStream = out
                        )
                    } ?: throw IllegalStateException("Tidak dapat membuka file tujuan")
                }
                _snackbarMessage.value = "Ekspor Excel (.xlsx) berhasil (${productSnapshot.size} produk)"
            } catch (e: Exception) {
                _snackbarMessage.value = "Gagal ekspor Excel: ${e.message ?: "kesalahan berkas"}"
            }
        }
    }

    fun importProductsExcel(context: Context, sourceUri: Uri) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang mengimpor data produk"
            return
        }
        viewModelScope.launch {
            try {
                val parsedRows = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        ProductExcelHelper.importProductsFromXlsx(input)
                    } ?: throw IllegalStateException("Tidak dapat membaca file Excel")
                }
                if (parsedRows.isEmpty()) {
                    _snackbarMessage.value = "Tidak ada data produk valid pada berkas Excel (.xlsx)"
                    return@launch
                }
                val result = repository.importProductsFromExcel(parsedRows)
                _snackbarMessage.value =
                    "Impor Excel: ${result.insertedCount} baru, ${result.updatedCount} diperbarui"
            } catch (e: Exception) {
                _snackbarMessage.value = "Gagal impor Excel: ${e.message ?: "format tidak didukung"}"
            }
        }
    }

    fun seedStarterCatalog() {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang menambahkan contoh produk"
            return
        }
        viewModelScope.launch {
            val inserted = repository.seedStarterCatalog()
            _snackbarMessage.value = if (inserted > 0) {
                "$inserted contoh produk retail multi-satuan dimuat"
            } else {
                "Katalog produk sudah terisi"
            }
        }
    }

    // ---- CUSTOMERS & KASBON ----

    fun saveCustomer(
        existingId: Long?,
        name: String,
        phone: String,
        address: String,
        kasbonBalance: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveCustomer(existingId, name, phone, address, kasbonBalance, notes)
            _snackbarMessage.value = if (existingId == null) {
                "Pelanggan \"$name\" ditambahkan"
            } else {
                "Data pelanggan \"$name\" diperbarui"
            }
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang menghapus data pelanggan"
            return
        }
        viewModelScope.launch {
            repository.deleteCustomer(customer.id)
            if (_kasirState.value.checkoutDraft.selectedCustomerId == customer.id) {
                selectCheckoutCustomer(null)
            }
            _snackbarMessage.value = "Pelanggan \"${customer.name}\" dihapus"
        }
    }

    fun payCustomerKasbon(customer: CustomerEntity, amount: Long) {
        viewModelScope.launch {
            repository.payCustomerKasbon(customer.id, amount)
            _snackbarMessage.value = "Pembayaran Kasbon ${customer.name} dicatat"
        }
    }

    fun seedStarterCustomers() {
        viewModelScope.launch {
            val count = repository.seedStarterCustomers()
            _snackbarMessage.value = if (count > 0) "$count contoh pelanggan dimuat" else "Data pelanggan sudah ada"
        }
    }

    // ---- EXPENSES ----

    fun saveExpense(
        existingId: Long?,
        title: String,
        category: String,
        amount: Long,
        notes: String,
        createdAt: Long
    ) {
        val actor = UserRole.fromStorageKey(storeProfile.value.activeRole)
        viewModelScope.launch {
            repository.saveExpense(existingId, title, category, amount, notes, createdAt, actor)
            _snackbarMessage.value = if (existingId == null) {
                "Pengeluaran \"$title\" dicatat"
            } else {
                "Pengeluaran diperbarui"
            }
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense.id)
            _snackbarMessage.value = "Pengeluaran \"${expense.title}\" dihapus"
        }
    }

    // ---- PURCHASES (RESTOCK ADMIN) ----

    fun createPurchase(
        supplierName: String,
        createdAt: Long,
        notes: String,
        lines: List<PurchaseLineInput>,
        invoiceImagePath: String = ""
    ) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN && currentRole != UserRole.SO) {
            _snackbarMessage.value = "Hanya Admin atau user SO yang dapat mencatat pembelian restock"
            return
        }
        viewModelScope.launch {
            try {
                val created = repository.createPurchase(
                    supplierName = supplierName,
                    createdAt = createdAt,
                    notes = notes,
                    lines = lines,
                    invoiceImagePath = invoiceImagePath
                )
                _snackbarMessage.value = "Restock ${created.purchase.purchaseNumber} tersimpan & stok bertambah"
            } catch (e: Exception) {
                _snackbarMessage.value = e.message ?: "Gagal menyimpan pembelian"
            }
        }
    }

    fun deletePurchase(purchaseId: Long) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN && currentRole != UserRole.SO) {
            _snackbarMessage.value = "Hanya Admin atau user SO yang dapat menghapus data pembelian"
            return
        }
        viewModelScope.launch {
            repository.deletePurchase(purchaseId)
            _snackbarMessage.value = "Data pembelian dihapus & stok disesuaikan"
        }
    }

    // ---- CATEGORY & CASHIER MANAGEMENT + SETTINGS & NOTIFICATIONS ----

    fun saveCategory(oldName: String?, newName: String, colorIndex: Int) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang mengatur kategori"
            return
        }
        viewModelScope.launch {
            try {
                repository.saveCategory(oldName, newName, colorIndex)
                _snackbarMessage.value = "Kategori \"${newName.trim()}\" disimpan"
            } catch (e: Exception) {
                _snackbarMessage.value = e.message ?: "Gagal menyimpan kategori"
            }
        }
    }

    fun deleteCategory(categoryName: String) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir tidak berwenang menghapus kategori"
            return
        }
        viewModelScope.launch {
            repository.deleteCategory(categoryName)
            _snackbarMessage.value = "Kategori \"$categoryName\" dihapus"
        }
    }

    fun addCashierUser(name: String, username: String, pin: String) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN) {
            _snackbarMessage.value = "Hanya Admin yang dapat menambah user Kasir"
            return
        }
        viewModelScope.launch {
            try {
                repository.addCashierUser(name, username, pin)
                _snackbarMessage.value = "User Kasir \"${name.trim()}\" ditambahkan"
            } catch (e: Exception) {
                _snackbarMessage.value = e.message ?: "Gagal menambahkan user Kasir"
            }
        }
    }

    fun deleteCashierUser(user: CashierUserEntity) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole != UserRole.ADMIN) {
            _snackbarMessage.value = "Hanya Admin yang dapat menghapus user Kasir"
            return
        }
        viewModelScope.launch {
            repository.deleteCashierUser(user.id)
            _snackbarMessage.value = "User Kasir \"${user.name}\" dihapus"
        }
    }

    fun saveStoreProfile(profile: StoreProfileEntity) {
        val currentRole = UserRole.fromStorageKey(storeProfile.value.activeRole)
        if (currentRole == UserRole.KASIR) {
            _snackbarMessage.value = "Kasir hanya berwenang mengubah Tampilan Aplikasi"
            return
        }
        viewModelScope.launch {
            repository.saveStoreProfile(profile)
            _snackbarMessage.value = "Profil toko & akun tersimpan di perangkat"
        }
    }

    fun updateThemeMode(modeName: String, label: String) {
        viewModelScope.launch {
            repository.updateThemeMode(modeName)
            _snackbarMessage.value = "Tema tampilan: $label"
        }
    }

    fun switchRole(targetRole: UserRole) {
        requestSwitchAccount(targetRole = targetRole, targetUsername = null)
    }

    fun switchRole(targetRole: UserRole, userUsernameOrName: String) {
        requestSwitchAccount(targetRole = targetRole, targetUsername = userUsernameOrName)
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

    fun selectReportPeriod(period: ReportPeriod) {
        _selectedReportPeriod.value = period
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }
}

class PosViewModelFactory(private val repository: PosRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        if (modelClass.isAssignableFrom(PosViewModel::class.java)) {
            val savedStateHandle = extras.createSavedStateHandle()
            return PosViewModel(repository, savedStateHandle) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
