package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AdimbaDatabase
import com.example.data.local.entity.AdminNotificationEntity
import com.example.data.local.entity.AdminNotificationTypes
import com.example.data.local.entity.CashierUserEntity
import com.example.data.local.entity.CategoryColorEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.ProductWithUnits
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseWithItems
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionItemEntity
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionWithItems
import com.example.data.local.entity.UserRole
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar
import java.util.Locale

data class ProductUnitInput(
    val unitName: String,
    val price: Long,
    val conversionFactor: Int = 1
)

data class CheckoutLineInput(
    val product: ProductEntity,
    val unit: ProductUnitEntity,
    val quantity: Int
)

data class PurchaseLineInput(
    val product: ProductEntity,
    val unitName: String,
    val conversionFactor: Int,
    val unitCost: Long,
    val quantity: Int
)

data class ImportedProductRow(
    val sku: String,
    val name: String,
    val category: String,
    val categoryColorIndex: Int,
    val purchasePrice: Long = 0L,
    val stock: Int,
    val stockScale: Int = 1,
    val minStock: Int,
    val units: List<ProductUnitInput>
)

data class ImportExcelResult(
    val insertedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int
)

class PosRepository(private val database: AdimbaDatabase) {
    private val productDao = database.productDao()
    private val categoryColorDao = database.categoryColorDao()
    private val transactionDao = database.transactionDao()
    private val storeProfileDao = database.storeProfileDao()
    private val adminNotificationDao = database.adminNotificationDao()
    private val customerDao = database.customerDao()
    private val expenseDao = database.expenseDao()
    private val purchaseDao = database.purchaseDao()
    private val cashierUserDao = database.cashierUserDao()

    val activeProductsWithUnits: Flow<List<ProductWithUnits>> =
        productDao.observeActiveProductsWithUnits()

    val categoryColors: Flow<Map<String, Int>> =
        categoryColorDao.observeCategoryColors().map { list ->
            list.associate { it.categoryName.lowercase(Locale.getDefault()) to it.colorIndex }
        }

    val managedCategories: Flow<List<CategoryColorEntity>> =
        categoryColorDao.observeCategoryColors()

    val cashierUsers: Flow<List<CashierUserEntity>> =
        cashierUserDao.observeCashierUsers()

    val transactionsWithItems: Flow<List<TransactionWithItems>> =
        transactionDao.observeTransactionsWithItems()

    val storeProfile: Flow<StoreProfileEntity> =
        storeProfileDao.observeStoreProfile().map { it ?: StoreProfileEntity() }

    val adminNotifications: Flow<List<AdminNotificationEntity>> =
        adminNotificationDao.observeNotifications()

    val unreadAdminNotificationCount: Flow<Int> =
        adminNotificationDao.observeUnreadCount()

    val customers: Flow<List<CustomerEntity>> =
        customerDao.observeCustomers()

    val expenses: Flow<List<ExpenseEntity>> =
        expenseDao.observeExpenses()

    val purchasesWithItems: Flow<List<PurchaseWithItems>> =
        purchaseDao.observePurchasesWithItems()

    suspend fun getStoreProfileSnapshot(): StoreProfileEntity {
        return storeProfileDao.getStoreProfile() ?: StoreProfileEntity()
    }

    suspend fun initializeDefaultsIfNeeded() {
        database.withTransaction {
            val current = storeProfileDao.getStoreProfile() ?: StoreProfileEntity()
            if (current.defaultsInitialized) return@withTransaction

            if (cashierUserDao.countCashierUsers() == 0) {
                cashierUserDao.insertCashierUser(
                    CashierUserEntity(
                        name = "Kasir",
                        username = current.kasirUsername.ifBlank { "kasir" },
                        pin = current.kasirPin.ifBlank { "1234" }
                    )
                )
            }
            if (categoryColorDao.getAllCategoryColors().isEmpty()) {
                listOf(
                    CategoryColorEntity("Sembako", 0),
                    CategoryColorEntity("Minuman", 2),
                    CategoryColorEntity("Snack", 1),
                    CategoryColorEntity("Kebutuhan", 3),
                    CategoryColorEntity("Lainnya", 4)
                ).forEach { categoryColorDao.upsertCategoryColor(it) }
            }
            storeProfileDao.upsertStoreProfile(current.copy(id = 1, defaultsInitialized = true))
        }
    }

    suspend fun getAllCashierUsers(): List<CashierUserEntity> {
        return cashierUserDao.getAllCashierUsers()
    }

    suspend fun addCashierUser(name: String, username: String, pin: String): Long {
        val cleanName = name.trim()
        val cleanUsername = username.trim()
        val cleanPin = pin.trim()
        require(cleanName.isNotBlank()) { "Nama kasir wajib diisi" }
        require(cleanUsername.isNotBlank()) { "Username kasir wajib diisi" }
        val profile = getStoreProfileSnapshot()
        require(
            !cleanUsername.equals(profile.adminUsername, ignoreCase = true) &&
                !cleanUsername.equals(profile.soUsername, ignoreCase = true)
        ) {
            "Username \"$cleanUsername\" sudah digunakan oleh akun Admin atau SO"
        }
        val existing = cashierUserDao.findByUsernameIgnoreCase(cleanUsername)
        require(existing == null) { "Username kasir \"$cleanUsername\" sudah terdaftar" }
        return cashierUserDao.insertCashierUser(
            CashierUserEntity(
                name = cleanName,
                username = cleanUsername,
                pin = cleanPin
            )
        )
    }

    suspend fun deleteCashierUser(userId: Long) {
        cashierUserDao.deleteCashierUserById(userId)
    }

    suspend fun saveCategory(oldName: String?, newName: String, colorIndex: Int) {
        val cleanNew = newName.trim()
        require(cleanNew.isNotBlank()) { "Nama kategori wajib diisi" }
        database.withTransaction {
            val lookupForConflict = oldName?.trim()?.takeIf { it.isNotBlank() } ?: cleanNew
            val allExisting = categoryColorDao.getAllCategoryColors()
            val usedByOthers = allExisting
                .filter {
                    !it.categoryName.equals(lookupForConflict, ignoreCase = true) &&
                        !it.categoryName.equals(cleanNew, ignoreCase = true)
                }
                .map { it.colorIndex.mod(CATEGORY_COLOR_PALETTE_SIZE) }
                .toSet()
            val normalizedRequested = colorIndex.mod(CATEGORY_COLOR_PALETTE_SIZE)
            val finalColor = if (normalizedRequested !in usedByOthers) {
                normalizedRequested
            } else {
                (0 until CATEGORY_COLOR_PALETTE_SIZE).firstOrNull { it !in usedByOthers } ?: normalizedRequested
            }
            val cleanOld = oldName?.trim()?.takeIf { it.isNotBlank() }
            if (cleanOld != null && !cleanOld.equals(cleanNew, ignoreCase = true)) {
                categoryColorDao.deleteCategoryByName(cleanOld)
                productDao.renameCategoryForProducts(cleanOld, cleanNew, finalColor)
            } else {
                productDao.updateCategoryColorForProducts(cleanNew, finalColor)
            }
            categoryColorDao.upsertCategoryColor(
                CategoryColorEntity(categoryName = cleanNew, colorIndex = finalColor)
            )
        }
    }

    suspend fun deleteCategory(categoryName: String) {
        val cleanTarget = categoryName.trim()
        if (cleanTarget.isBlank()) return
        database.withTransaction {
            categoryColorDao.deleteCategoryByName(cleanTarget)
            val fallbackName = "Lainnya"
            if (!cleanTarget.equals(fallbackName, ignoreCase = true)) {
                val existingFallback = categoryColorDao.getCategoryColor(fallbackName)
                val fallbackColor = existingFallback?.colorIndex
                    ?: resolveUniqueCategoryColor(fallbackName, 4)
                if (existingFallback == null) {
                    categoryColorDao.upsertCategoryColor(
                        CategoryColorEntity(categoryName = fallbackName, colorIndex = fallbackColor)
                    )
                }
                productDao.renameCategoryForProducts(cleanTarget, fallbackName, fallbackColor)
            }
        }
    }

    suspend fun saveProductWithUnits(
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
    ): Long {
        val safeScale = stockScale.coerceAtLeast(1)
        val cleanedCategory = category.trim().ifBlank { "Lainnya" }
        val cleanedUnits = units
            .filter { it.unitName.isNotBlank() && it.price > 0L }
            .ifEmpty { listOf(ProductUnitInput(unitName = "Pcs", price = 1000L, conversionFactor = safeScale)) }
            .mapIndexed { index, input ->
                // Satuan #1 (Default) selalu menjadi nilai stok dasar (= 1 * safeScale)
                val normalizedFactor = if (index == 0) safeScale else input.conversionFactor.coerceAtLeast(1)
                input.copy(conversionFactor = normalizedFactor)
            }

        val defaultPrice = cleanedUnits.first().price
        val now = System.currentTimeMillis()

        return database.withTransaction {
            val normalizedCatKey = cleanedCategory.trim()
            val existingCategory = categoryColorDao.getCategoryColor(normalizedCatKey)
            val resolvedCatColorIdx = if (existingCategory != null) {
                // Warna kategori hanya diatur melalui Pengaturan
                existingCategory.colorIndex
            } else {
                val uniqueIdx = resolveUniqueCategoryColor(normalizedCatKey, colorTagIndex)
                categoryColorDao.upsertCategoryColor(
                    CategoryColorEntity(
                        categoryName = normalizedCatKey,
                        colorIndex = uniqueIdx
                    )
                )
                uniqueIdx
            }

            val productId = productDao.insertProduct(
                ProductEntity(
                    id = existingId ?: 0L,
                    name = name.trim(),
                    sku = sku.trim().uppercase(Locale.getDefault()),
                    category = normalizedCatKey,
                    price = defaultPrice,
                    purchasePrice = purchasePrice.coerceAtLeast(0L),
                    stock = stock.coerceAtLeast(0),
                    stockScale = safeScale,
                    minStock = minStock.coerceAtLeast(0),
                    imagePath = imagePath.trim(),
                    colorTagIndex = resolvedCatColorIdx,
                    isActive = true,
                    updatedAt = now,
                    lastModifiedAt = now
                )
            )
            productDao.deleteUnitsForProduct(productId)
            val unitEntities = cleanedUnits.mapIndexed { index, input ->
                ProductUnitEntity(
                    productId = productId,
                    unitName = input.unitName.trim(),
                    price = input.price,
                    conversionFactor = input.conversionFactor,
                    sortOrder = index
                )
            }
            productDao.insertProductUnits(unitEntities)
            productId
        }
    }

    suspend fun adjustProductStock(productId: Long, deltaDefaultUnits: Int) {
        val current = productDao.getProductById(productId) ?: return
        val scaledDelta = deltaDefaultUnits * current.stockScale.coerceAtLeast(1)
        val nextStock = (current.stock + scaledDelta).coerceAtLeast(0)
        val now = System.currentTimeMillis()
        productDao.updateStockAndLastModified(
            productId = productId,
            stock = nextStock,
            updatedAt = now,
            lastModifiedAt = now
        )
    }

    suspend fun commitQuickStockChanges(deltasByProductId: Map<Long, Int>): Int {
        val nonZero = deltasByProductId.filterValues { it != 0 }
        if (nonZero.isEmpty()) return 0
        val now = System.currentTimeMillis()
        var updatedCount = 0
        database.withTransaction {
            nonZero.forEach { (productId, deltaDefaultUnits) ->
                val current = productDao.getProductById(productId) ?: return@forEach
                val scaledDelta = deltaDefaultUnits * current.stockScale.coerceAtLeast(1)
                val nextStock = (current.stock + scaledDelta).coerceAtLeast(0)
                if (nextStock != current.stock) {
                    productDao.updateStockAndLastModified(
                        productId = productId,
                        stock = nextStock,
                        updatedAt = now,
                        lastModifiedAt = now
                    )
                    updatedCount++
                }
            }
        }
        return updatedCount
    }

    suspend fun archiveProduct(productId: Long) {
        productDao.archiveProduct(productId)
    }

    suspend fun importProductsFromExcel(rows: List<ImportedProductRow>): ImportExcelResult {
        var inserted = 0
        var updated = 0
        var skipped = 0
        val now = System.currentTimeMillis()

        database.withTransaction {
            rows.forEach { row ->
                val cleanName = row.name.trim()
                val cleanUnits = row.units.filter { it.unitName.isNotBlank() && it.price > 0L }
                if (cleanName.isBlank() || cleanUnits.isEmpty()) {
                    skipped++
                    return@forEach
                }

                val cleanCategory = row.category.trim().ifBlank { "Lainnya" }
                val cleanSku = row.sku.trim().uppercase(Locale.getDefault())
                val safeScale = row.stockScale.coerceAtLeast(1)
                val normalizedUnits = cleanUnits.mapIndexed { index, u ->
                    u.copy(
                        conversionFactor = if (index == 0) safeScale else u.conversionFactor.coerceAtLeast(1)
                    )
                }

                val existingCat = categoryColorDao.getCategoryColor(cleanCategory)
                val resolvedColorIdx = if (existingCat != null) {
                    existingCat.colorIndex
                } else {
                    val uniqueColorIdx = resolveUniqueCategoryColor(cleanCategory, row.categoryColorIndex)
                    categoryColorDao.upsertCategoryColor(
                        CategoryColorEntity(
                            categoryName = cleanCategory,
                            colorIndex = uniqueColorIdx
                        )
                    )
                    uniqueColorIdx
                }

                val existing = (if (cleanSku.isNotBlank()) productDao.findActiveBySku(cleanSku) else null)
                    ?: productDao.findActiveByName(cleanName)

                val savedId = if (existing != null) {
                    updated++
                    productDao.insertProduct(
                        existing.copy(
                            name = cleanName,
                            sku = cleanSku.ifBlank { existing.sku },
                            category = cleanCategory,
                            price = normalizedUnits.first().price,
                            purchasePrice = if (row.purchasePrice > 0L) row.purchasePrice else existing.purchasePrice,
                            stock = row.stock.coerceAtLeast(0),
                            stockScale = safeScale,
                            minStock = row.minStock.coerceAtLeast(0),
                            colorTagIndex = resolvedColorIdx,
                            updatedAt = now,
                            lastModifiedAt = now
                        )
                    )
                } else {
                    inserted++
                    productDao.insertProduct(
                        ProductEntity(
                            name = cleanName,
                            sku = cleanSku,
                            category = cleanCategory,
                            price = normalizedUnits.first().price,
                            purchasePrice = row.purchasePrice.coerceAtLeast(0L),
                            stock = row.stock.coerceAtLeast(0),
                            stockScale = safeScale,
                            minStock = row.minStock.coerceAtLeast(0),
                            colorTagIndex = resolvedColorIdx,
                            isActive = true,
                            updatedAt = now,
                            lastModifiedAt = now
                        )
                    )
                }

                productDao.deleteUnitsForProduct(savedId)
                productDao.insertProductUnits(
                    normalizedUnits.mapIndexed { index, input ->
                        ProductUnitEntity(
                            productId = savedId,
                            unitName = input.unitName.trim(),
                            price = input.price,
                            conversionFactor = input.conversionFactor,
                            sortOrder = index
                        )
                    }
                )
            }
        }
        return ImportExcelResult(insertedCount = inserted, updatedCount = updated, skippedCount = skipped)
    }

    suspend fun saveStoreProfile(profile: StoreProfileEntity) {
        storeProfileDao.upsertStoreProfile(
            profile.copy(
                id = 1,
                storeName = profile.storeName.trim().ifBlank { "ADIMBA Retail" },
                storeAddress = profile.storeAddress.trim(),
                storePhone = profile.storePhone.trim(),
                receiptFooter = profile.receiptFooter.trim().ifBlank { "Terima kasih telah berbelanja!" },
                receiptPrefix = profile.receiptPrefix.trim()
                    .uppercase(Locale.getDefault())
                    .take(5)
                    .ifBlank { "ADM" },
                themeMode = profile.themeMode.ifBlank { "SYSTEM" },
                activeRole = profile.activeRole.ifBlank { UserRole.ADMIN.storageKey },
                activeUserName = profile.activeUserName.trim().ifBlank { "Admin" },
                adminUsername = profile.adminUsername.trim().ifBlank { "admin" },
                adminPin = profile.adminPin.trim(),
                kasirUsername = profile.kasirUsername.trim().ifBlank { "kasir" },
                kasirPin = profile.kasirPin.trim(),
                soUsername = profile.soUsername.trim().ifBlank { "so" },
                soPin = profile.soPin.trim()
            )
        )
    }

    suspend fun updateThemeMode(themeMode: String) {
        val current = storeProfileDao.getStoreProfile() ?: StoreProfileEntity()
        storeProfileDao.upsertStoreProfile(current.copy(id = 1, themeMode = themeMode))
    }

    suspend fun updateActiveRole(role: UserRole) {
        updateActiveSession(role = role, activeUserName = role.label)
    }

    suspend fun updateActiveSession(role: UserRole, activeUserName: String) {
        val current = storeProfileDao.getStoreProfile() ?: StoreProfileEntity()
        storeProfileDao.upsertStoreProfile(
            current.copy(
                id = 1,
                activeRole = role.storageKey,
                activeUserName = activeUserName.trim().ifBlank { role.label }
            )
        )
    }

    // ---- CUSTOMERS & KASBON ----

    suspend fun saveCustomer(
        existingId: Long?,
        name: String,
        phone: String,
        address: String,
        kasbonBalance: Long,
        notes: String
    ): Long {
        val now = System.currentTimeMillis()
        val existing = existingId?.let { customerDao.getCustomerById(it) }
        return customerDao.insertCustomer(
            CustomerEntity(
                id = existingId ?: 0L,
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                kasbonBalance = kasbonBalance.coerceAtLeast(0L),
                notes = notes.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteCustomer(customerId: Long) {
        customerDao.deleteCustomerById(customerId)
    }

    suspend fun payCustomerKasbon(customerId: Long, paidAmount: Long) {
        if (paidAmount <= 0L) return
        database.withTransaction {
            val customer = customerDao.getCustomerById(customerId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            val nextBalance = (customer.kasbonBalance - paidAmount).coerceAtLeast(0L)
            customerDao.updateCustomer(
                customer.copy(kasbonBalance = nextBalance, updatedAt = now)
            )
            if (nextBalance == 0L) {
                transactionDao.markAllUnpaidPaidForCustomer(customerId)
            }
        }
    }

    suspend fun markTransactionKasbonPaid(transactionId: Long) {
        database.withTransaction {
            val existing = transactionDao.getTransactionWithItems(transactionId) ?: return@withTransaction
            val tx = existing.transaction
            if (tx.status != TransactionStatus.UNPAID) return@withTransaction

            val now = System.currentTimeMillis()
            transactionDao.updateTransaction(
                tx.copy(
                    status = TransactionStatus.COMPLETED,
                    cashReceived = tx.totalAmount,
                    changeAmount = 0L
                )
            )
            tx.customerId?.let { cid ->
                customerDao.adjustKasbonBalance(cid, -tx.totalAmount, now)
            }
        }
    }

    suspend fun seedStarterCustomers(): Int {
        if (customerDao.countCustomers() > 0) return 0
        val now = System.currentTimeMillis()
        val list = listOf(
            CustomerEntity(
                name = "Ibu Siti Aminah",
                phone = "0812-3456-7890",
                address = "Jl. Melati No. 4",
                kasbonBalance = 0L,
                notes = "Pelanggan tetap sembako",
                createdAt = now,
                updatedAt = now
            ),
            CustomerEntity(
                name = "Pak Hendra Warung",
                phone = "0856-9876-5432",
                address = "Gg. Kamboja RT 02",
                kasbonBalance = 0L,
                notes = "Belanja grosir mingguan",
                createdAt = now,
                updatedAt = now
            )
        )
        list.forEach { customerDao.insertCustomer(it) }
        return list.size
    }

    // ---- TRANSACTIONS ----

    suspend fun completeCheckout(
        lines: List<CheckoutLineInput>,
        discountAmount: Long,
        paymentMethod: String,
        cashReceived: Long,
        customerId: Long? = null,
        customerName: String,
        notes: String,
        createdAt: Long = System.currentTimeMillis()
    ): TransactionWithItems {
        require(lines.isNotEmpty()) { "Keranjang kosong" }

        return database.withTransaction {
            val profile = storeProfileDao.getStoreProfile() ?: StoreProfileEntity()
            val dayStart = startOfDayMillis(createdAt)
            val dayEnd = dayStart + 86_400_000L
            val dailySeq = transactionDao.countTransactionsBetween(dayStart, dayEnd) + 1
            val dateCode = CurrencyFormatter.formatReceiptDateCode(createdAt)
            val receiptNumber = "${profile.receiptPrefix}-$dateCode-${dailySeq.toString().padStart(4, '0')}"

            val subtotal = lines.sumOf { it.unit.price * it.quantity }
            val safeDiscount = discountAmount.coerceIn(0L, subtotal)
            val totalAmount = (subtotal - safeDiscount).coerceAtLeast(0L)

            val isKasbon = paymentMethod == PaymentMethods.KASBON
            var resolvedCustomerName = customerName.trim().ifBlank { "Pelanggan Umum" }
            if (isKasbon) {
                require(customerId != null) { "Metode Kasbon wajib memilih pelanggan terdaftar" }
                val cust = customerDao.getCustomerById(customerId)
                    ?: throw IllegalArgumentException("Pelanggan Kasbon tidak ditemukan di data Pelanggan")
                resolvedCustomerName = cust.name
                customerDao.adjustKasbonBalance(customerId, totalAmount, createdAt)
            }

            val txStatus = if (isKasbon) TransactionStatus.UNPAID else TransactionStatus.COMPLETED
            val effectiveCash = when {
                isKasbon -> 0L
                paymentMethod == PaymentMethods.TUNAI -> cashReceived
                else -> totalAmount
            }
            val change = if (isKasbon || paymentMethod != PaymentMethods.TUNAI) 0L
            else (effectiveCash - totalAmount).coerceAtLeast(0L)

            val resolvedCashierName = profile.activeUserName.trim()
                .ifBlank { UserRole.fromStorageKey(profile.activeRole).label }

            val txEntity = TransactionEntity(
                receiptNumber = receiptNumber,
                createdAt = createdAt,
                subtotal = subtotal,
                discountAmount = safeDiscount,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod,
                cashReceived = effectiveCash,
                changeAmount = change,
                customerId = customerId,
                customerName = resolvedCustomerName,
                cashierName = resolvedCashierName,
                notes = notes.trim(),
                status = txStatus
            )

            val txId = transactionDao.insertTransaction(txEntity)

            val itemEntities = lines.map { line ->
                TransactionItemEntity(
                    transactionId = txId,
                    productId = line.product.id,
                    productName = line.product.name,
                    unitName = line.unit.unitName,
                    conversionFactor = line.unit.conversionFactor,
                    unitPrice = line.unit.price,
                    unitPurchasePrice = computeUnitPurchasePrice(line.product, line.unit),
                    quantity = line.quantity,
                    lineTotal = line.unit.price * line.quantity
                )
            }
            transactionDao.insertTransactionItems(itemEntities)

            val now = System.currentTimeMillis()
            lines.forEach { line ->
                val baseUnitsToDeduct = line.quantity * line.unit.conversionFactor.coerceAtLeast(1)
                productDao.decrementStock(
                    productId = line.product.id,
                    qty = baseUnitsToDeduct,
                    updatedAt = now
                )
            }

            TransactionWithItems(
                transaction = txEntity.copy(id = txId),
                items = itemEntities
            )
        }
    }

    suspend fun addPastTransaction(
        lines: List<CheckoutLineInput>,
        discountAmount: Long,
        paymentMethod: String,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        createdAt: Long,
        actorRole: UserRole
    ): TransactionWithItems {
        val result = completeCheckout(
            lines = lines,
            discountAmount = discountAmount,
            paymentMethod = paymentMethod,
            cashReceived = cashReceived,
            customerId = customerId,
            customerName = customerName,
            notes = notes,
            createdAt = createdAt
        )
        adminNotificationDao.insertNotification(
            AdminNotificationEntity(
                eventType = AdminNotificationTypes.ADD_PAST_TRANSACTION,
                title = "Transaksi Lampau Ditambahkan (${actorRole.label})",
                message = "Nota ${result.transaction.receiptNumber} (${CurrencyFormatter.formatRupiah(result.transaction.totalAmount)}) ditambahkan untuk tanggal ${CurrencyFormatter.formatDateTime(createdAt)}.",
                receiptNumber = result.transaction.receiptNumber,
                actorRole = actorRole.storageKey,
                createdAt = System.currentTimeMillis(),
                isRead = false
            )
        )
        return result
    }

    suspend fun isKasbonTransaction(transactionId: Long): Boolean =
        transactionDao.getTransactionWithItems(transactionId)?.transaction?.isCustomerKasbon() == true

    suspend fun updateTransactionWithItems(
        transactionId: Long,
        newLines: List<CheckoutLineInput>,
        discountAmount: Long,
        paymentMethod: String,
        cashReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        actorRole: UserRole,
        newCreatedAt: Long? = null
    ): TransactionWithItems? {
        require(newLines.isNotEmpty()) { "Transaksi minimal harus memiliki 1 barang" }

        return database.withTransaction {
            val existing = transactionDao.getTransactionWithItems(transactionId) ?: return@withTransaction null
            val oldTx = existing.transaction
            val now = System.currentTimeMillis()

            // Restore old stock if transaction was not voided
            if (oldTx.status != TransactionStatus.VOIDED) {
                existing.items.forEach { oldItem ->
                    val restoreQty = oldItem.quantity * oldItem.conversionFactor.coerceAtLeast(1)
                    productDao.incrementStock(
                        productId = oldItem.productId,
                        qty = restoreQty,
                        updatedAt = now
                    )
                }
            }

            // Revert old Kasbon debt if previously UNPAID
            if (oldTx.status == TransactionStatus.UNPAID && oldTx.customerId != null) {
                customerDao.adjustKasbonBalance(oldTx.customerId, -oldTx.totalAmount, now)
            }

            val subtotal = newLines.sumOf { it.unit.price * it.quantity }
            val safeDiscount = discountAmount.coerceIn(0L, subtotal)
            val totalAmount = (subtotal - safeDiscount).coerceAtLeast(0L)

            val isKasbon = paymentMethod == PaymentMethods.KASBON
            var resolvedCustomerName = customerName.trim().ifBlank { "Pelanggan Umum" }
            if (oldTx.status != TransactionStatus.VOIDED && isKasbon) {
                require(customerId != null) { "Metode Kasbon wajib memilih pelanggan terdaftar" }
                val cust = customerDao.getCustomerById(customerId)
                    ?: throw IllegalArgumentException("Pelanggan Kasbon tidak ditemukan")
                resolvedCustomerName = cust.name
                customerDao.adjustKasbonBalance(customerId, totalAmount, now)
            }

            val nextStatus = when {
                oldTx.status == TransactionStatus.VOIDED -> TransactionStatus.VOIDED
                isKasbon -> TransactionStatus.UNPAID
                else -> TransactionStatus.COMPLETED
            }
            val effectiveCash = when {
                isKasbon -> 0L
                paymentMethod == PaymentMethods.TUNAI -> cashReceived
                else -> totalAmount
            }
            val change = if (isKasbon || paymentMethod != PaymentMethods.TUNAI) 0L
            else (effectiveCash - totalAmount).coerceAtLeast(0L)

            val updatedTx = oldTx.copy(
                createdAt = newCreatedAt ?: oldTx.createdAt,
                subtotal = subtotal,
                discountAmount = safeDiscount,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod,
                cashReceived = effectiveCash,
                changeAmount = change,
                customerId = customerId,
                customerName = resolvedCustomerName,
                notes = notes.trim(),
                status = nextStatus
            )
            transactionDao.updateTransaction(updatedTx)
            transactionDao.deleteTransactionItems(transactionId)

            val newItemEntities = newLines.map { line ->
                TransactionItemEntity(
                    transactionId = transactionId,
                    productId = line.product.id,
                    productName = line.product.name,
                    unitName = line.unit.unitName,
                    conversionFactor = line.unit.conversionFactor,
                    unitPrice = line.unit.price,
                    unitPurchasePrice = computeUnitPurchasePrice(line.product, line.unit),
                    quantity = line.quantity,
                    lineTotal = line.unit.price * line.quantity
                )
            }
            transactionDao.insertTransactionItems(newItemEntities)

            if (updatedTx.status != TransactionStatus.VOIDED) {
                newLines.forEach { line ->
                    val deductQty = line.quantity * line.unit.conversionFactor.coerceAtLeast(1)
                    productDao.decrementStock(
                        productId = line.product.id,
                        qty = deductQty,
                        updatedAt = now
                    )
                }
            }

            adminNotificationDao.insertNotification(
                AdminNotificationEntity(
                    eventType = AdminNotificationTypes.EDIT_TRANSACTION,
                    title = "Transaksi Diedit (${actorRole.label})",
                    message = "Nota ${oldTx.receiptNumber} diperbarui dari ${CurrencyFormatter.formatRupiah(oldTx.totalAmount)} menjadi ${CurrencyFormatter.formatRupiah(totalAmount)} (${newLines.size} jenis barang).",
                    receiptNumber = oldTx.receiptNumber,
                    actorRole = actorRole.storageKey,
                    createdAt = now,
                    isRead = false
                )
            )

            TransactionWithItems(
                transaction = updatedTx,
                items = newItemEntities
            )
        }
    }

    suspend fun deleteTransaction(transactionId: Long, actorRole: UserRole) {
        database.withTransaction {
            val existing = transactionDao.getTransactionWithItems(transactionId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            if (existing.transaction.status != TransactionStatus.VOIDED) {
                existing.items.forEach { item ->
                    val restoreQty = item.quantity * item.conversionFactor.coerceAtLeast(1)
                    productDao.incrementStock(
                        productId = item.productId,
                        qty = restoreQty,
                        updatedAt = now
                    )
                }
            }
            if (existing.transaction.status == TransactionStatus.UNPAID && existing.transaction.customerId != null) {
                customerDao.adjustKasbonBalance(
                    existing.transaction.customerId,
                    -existing.transaction.totalAmount,
                    now
                )
            }
            transactionDao.deleteTransactionById(transactionId)

            adminNotificationDao.insertNotification(
                AdminNotificationEntity(
                    eventType = AdminNotificationTypes.DELETE_TRANSACTION,
                    title = "Riwayat Transaksi Dihapus (${actorRole.label})",
                    message = "Nota ${existing.transaction.receiptNumber} senilai ${CurrencyFormatter.formatRupiah(existing.transaction.totalAmount)} telah dihapus dari riwayat.",
                    receiptNumber = existing.transaction.receiptNumber,
                    actorRole = actorRole.storageKey,
                    createdAt = now,
                    isRead = false
                )
            )
        }
    }

    suspend fun voidTransaction(transactionId: Long, actorRole: UserRole) {
        database.withTransaction {
            val existing = transactionDao.getTransactionWithItems(transactionId) ?: return@withTransaction
            if (existing.transaction.status == TransactionStatus.VOIDED) return@withTransaction

            val now = System.currentTimeMillis()
            if (existing.transaction.status == TransactionStatus.UNPAID && existing.transaction.customerId != null) {
                customerDao.adjustKasbonBalance(
                    existing.transaction.customerId,
                    -existing.transaction.totalAmount,
                    now
                )
            }

            transactionDao.updateTransactionStatus(transactionId, TransactionStatus.VOIDED)
            existing.items.forEach { item ->
                val baseUnitsToRestore = item.quantity * item.conversionFactor.coerceAtLeast(1)
                productDao.incrementStock(
                    productId = item.productId,
                    qty = baseUnitsToRestore,
                    updatedAt = now
                )
            }

            adminNotificationDao.insertNotification(
                AdminNotificationEntity(
                    eventType = AdminNotificationTypes.VOID_BY_KASIR,
                    title = "Pembatalan Transaksi oleh ${actorRole.label}",
                    message = "Nota ${existing.transaction.receiptNumber} (${CurrencyFormatter.formatRupiah(existing.transaction.totalAmount)}) dibatalkan oleh ${actorRole.label}. Stok otomatis dikembalikan.",
                    receiptNumber = existing.transaction.receiptNumber,
                    actorRole = actorRole.storageKey,
                    createdAt = now,
                    isRead = false
                )
            )
        }
    }

    // ---- EXPENSES (PENGELUARAN) ----

    suspend fun saveExpense(
        existingId: Long?,
        title: String,
        category: String,
        amount: Long,
        notes: String,
        createdAt: Long,
        actorRole: UserRole
    ): Long {
        return expenseDao.insertExpense(
            ExpenseEntity(
                id = existingId ?: 0L,
                title = title.trim(),
                category = category.trim().ifBlank { "Operasional" },
                amount = amount.coerceAtLeast(0L),
                notes = notes.trim(),
                createdAt = createdAt,
                actorRole = actorRole.storageKey
            )
        )
    }

    suspend fun deleteExpense(expenseId: Long) {
        expenseDao.deleteExpenseById(expenseId)
    }

    // ---- PURCHASES (PEMBELIAN / RESTOCK ADMIN) ----

    suspend fun createPurchase(
        supplierName: String,
        createdAt: Long,
        notes: String,
        lines: List<PurchaseLineInput>,
        invoiceImagePath: String = ""
    ): PurchaseWithItems {
        require(lines.isNotEmpty()) { "Pilih minimal 1 barang untuk restock" }

        return database.withTransaction {
            val dayStart = startOfDayMillis(createdAt)
            val seq = purchaseDao.countPurchasesSince(dayStart) + 1
            val dateCode = CurrencyFormatter.formatReceiptDateCode(createdAt)
            val purchaseNumber = "PO-$dateCode-${seq.toString().padStart(4, '0')}"
            val totalAmount = lines.sumOf { it.unitCost * it.quantity }

            val purchase = PurchaseEntity(
                purchaseNumber = purchaseNumber,
                supplierName = supplierName.trim().ifBlank { "Supplier Umum" },
                totalAmount = totalAmount,
                notes = notes.trim(),
                invoiceImagePath = invoiceImagePath.trim(),
                createdAt = createdAt
            )
            val purchaseId = purchaseDao.insertPurchase(purchase)

            val itemEntities = lines.map { line ->
                PurchaseItemEntity(
                    purchaseId = purchaseId,
                    productId = line.product.id,
                    productName = line.product.name,
                    unitName = line.unitName.trim(),
                    conversionFactor = line.conversionFactor.coerceAtLeast(1),
                    unitCost = line.unitCost.coerceAtLeast(0L),
                    quantity = line.quantity.coerceAtLeast(1),
                    lineTotal = line.unitCost.coerceAtLeast(0L) * line.quantity.coerceAtLeast(1)
                )
            }
            purchaseDao.insertPurchaseItems(itemEntities)

            val now = System.currentTimeMillis()
            lines.forEach { line ->
                val addedBaseStock = line.quantity.coerceAtLeast(1) * line.conversionFactor.coerceAtLeast(1)
                productDao.incrementStock(
                    productId = line.product.id,
                    qty = addedBaseStock,
                    updatedAt = now
                )
            }

            PurchaseWithItems(
                purchase = purchase.copy(id = purchaseId),
                items = itemEntities
            )
        }
    }

    suspend fun deletePurchase(purchaseId: Long) {
        database.withTransaction {
            val existing = purchaseDao.getPurchaseWithItems(purchaseId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            existing.items.forEach { item ->
                val revertStock = item.quantity * item.conversionFactor.coerceAtLeast(1)
                productDao.decrementStock(
                    productId = item.productId,
                    qty = revertStock,
                    updatedAt = now
                )
            }
            purchaseDao.deletePurchaseById(purchaseId)
        }
    }

    // ---- NOTIFICATIONS ----

    suspend fun markNotificationRead(id: Long) = adminNotificationDao.markAsRead(id)

    suspend fun markAllNotificationsRead() = adminNotificationDao.markAllAsRead()

    suspend fun deleteNotification(id: Long) = adminNotificationDao.deleteNotification(id)

    suspend fun clearAllNotifications() = adminNotificationDao.clearAll()

    // ---- STARTER SEED ----

    suspend fun seedStarterCatalog(): Int {
        if (productDao.countActiveProducts() > 0) return 0
        val starter = listOf(
            StarterProductSeed(
                ProductEntity(name = "Beras Pandan Wangi Premium 5 Kg", sku = "SMB-001", category = "Sembako", price = 74000L, purchasePrice = 64000L, stock = 45, minStock = 10, colorTagIndex = 0),
                listOf(
                    ProductUnitInput("Sak 5 Kg", 74000L, 1),
                    ProductUnitInput("Karung 25 Kg", 355000L, 5)
                )
            ),
            StarterProductSeed(
                ProductEntity(name = "Minyak Goreng Sawit Refill 2 Liter", sku = "SMB-002", category = "Sembako", price = 36000L, purchasePrice = 31000L, stock = 60, minStock = 12, colorTagIndex = 0),
                listOf(
                    ProductUnitInput("Pouch 2L", 36000L, 1),
                    ProductUnitInput("Dus 6 Pouch", 210000L, 6)
                )
            ),
            StarterProductSeed(
                ProductEntity(name = "Gula Pasir Kristal Putih 1 Kg", sku = "SMB-003", category = "Sembako", price = 17500L, purchasePrice = 15000L, stock = 8, minStock = 10, colorTagIndex = 0),
                listOf(
                    ProductUnitInput("Bungkus 1 Kg", 17500L, 1),
                    ProductUnitInput("Bal 10 Kg", 168000L, 10)
                )
            ),
            StarterProductSeed(
                ProductEntity(name = "Air Mineral Pegunungan 600 ml", sku = "MNM-001", category = "Minuman", price = 4000L, purchasePrice = 2800L, stock = 120, minStock = 24, colorTagIndex = 2),
                listOf(
                    ProductUnitInput("Botol", 4000L, 1),
                    ProductUnitInput("Pack 6", 22000L, 6),
                    ProductUnitInput("Dus 24", 82000L, 24)
                )
            ),
            StarterProductSeed(
                ProductEntity(name = "Susu UHT Full Cream Keluarga 1 L", sku = "MNM-002", category = "Minuman", price = 21000L, purchasePrice = 17500L, stock = 48, minStock = 12, colorTagIndex = 2),
                listOf(
                    ProductUnitInput("Kotak 1 L", 21000L, 1),
                    ProductUnitInput("Dus 12 Kotak", 240000L, 12)
                )
            ),
            StarterProductSeed(
                ProductEntity(name = "Deterjen Cair Konsentrat 750 ml", sku = "RTG-001", category = "Kebutuhan", price = 19500L, purchasePrice = 15500L, stock = 4, minStock = 6, colorTagIndex = 3),
                listOf(
                    ProductUnitInput("Pouch", 19500L, 1),
                    ProductUnitInput("Karton 12", 222000L, 12)
                )
            ),
            StarterProductSeed(
                ProductEntity(name = "Biskuit Mentega Kaleng 300 g", sku = "SNK-001", category = "Snack", price = 28000L, purchasePrice = 22500L, stock = 30, minStock = 6, colorTagIndex = 1),
                listOf(
                    ProductUnitInput("Kaleng", 28000L, 1),
                    ProductUnitInput("Karton 6", 160000L, 6)
                )
            ),
            StarterProductSeed(
                ProductEntity(name = "Teh Celup Wangi Kotak Isi 25", sku = "MNM-003", category = "Minuman", price = 9500L, purchasePrice = 7500L, stock = 75, minStock = 15, colorTagIndex = 2),
                listOf(
                    ProductUnitInput("Kotak", 9500L, 1),
                    ProductUnitInput("Slop 5", 45000L, 5),
                    ProductUnitInput("Karton 20", 175000L, 20)
                )
            )
        )

        database.withTransaction {
            val uniqueCats = starter.map { it.product.category to it.product.colorTagIndex }.distinctBy { it.first }
            uniqueCats.forEach { (cat, colorIdx) ->
                categoryColorDao.upsertCategoryColor(CategoryColorEntity(cat, colorIdx))
            }

            starter.forEach { seed ->
                val productId = productDao.insertProduct(seed.product)
                productDao.insertProductUnits(
                    seed.units.mapIndexed { index, unit ->
                        ProductUnitEntity(
                            productId = productId,
                            unitName = unit.unitName,
                            price = unit.price,
                            conversionFactor = unit.conversionFactor,
                            sortOrder = index
                        )
                    }
                )
            }
        }
        return starter.size
    }

    private suspend fun resolveUniqueCategoryColor(categoryName: String, requestedIndex: Int): Int {
        val allExisting = categoryColorDao.getAllCategoryColors()
        val usedByOthers = allExisting
            .filter { !it.categoryName.equals(categoryName, ignoreCase = true) }
            .map { it.colorIndex.mod(CATEGORY_COLOR_PALETTE_SIZE) }
            .toSet()
        val normalized = requestedIndex.mod(CATEGORY_COLOR_PALETTE_SIZE)
        if (normalized !in usedByOthers) return normalized
        return (0 until CATEGORY_COLOR_PALETTE_SIZE).firstOrNull { it !in usedByOthers } ?: normalized
    }

    private fun startOfDayMillis(timeMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timeMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun computeUnitPurchasePrice(product: ProductEntity, unit: ProductUnitEntity): Long {
        if (product.purchasePrice <= 0L) return 0L
        val scale = product.stockScale.coerceAtLeast(1).toDouble()
        val factor = unit.conversionFactor.coerceAtLeast(1).toDouble()
        return kotlin.math.round(product.purchasePrice.toDouble() * factor / scale).toLong().coerceAtLeast(0L)
    }

    private data class StarterProductSeed(
        val product: ProductEntity,
        val units: List<ProductUnitInput>
    )

    companion object {
        const val CATEGORY_COLOR_PALETTE_SIZE = 12
    }
}
