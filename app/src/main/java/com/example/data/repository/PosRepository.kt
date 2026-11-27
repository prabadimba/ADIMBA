package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AdimbaDatabase
import com.example.data.model.AdminNotificationEntity
import com.example.data.model.AppThemeMode
import com.example.data.model.CashierUserEntity
import com.example.data.model.CategoryColorEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.EditableTxLineInput
import com.example.data.model.ExpenseEntity
import com.example.data.model.ImportedProductRow
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductEntity
import com.example.data.model.ProductUnitEntity
import com.example.data.model.ProductUnitInput
import com.example.data.model.ProductWithUnits
import com.example.data.model.PurchaseEntity
import com.example.data.model.PurchaseItemEntity
import com.example.data.model.PurchaseLineInput
import com.example.data.model.PurchaseWithItems
import com.example.data.model.StoreProfileEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionItemEntity
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionWithItems
import com.example.data.model.UserRole
import com.example.ui.theme.PRODUCT_TAG_PALETTE
import com.example.utils.formatDateTime
import com.example.utils.formatReceiptDateCode
import com.example.utils.formatRupiah
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.text.Collator
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

class PosRepository(private val db: AdimbaDatabase) {
    private val dao = db.adimbaDao()
    private val idCollator = Collator.getInstance(Locale.Builder().setLanguage("id").setRegion("ID").build())

    val storeProfile: Flow<StoreProfileEntity> = dao.observeStoreProfile().map {
        it ?: StoreProfileEntity()
    }

    val productsWithUnits: Flow<List<ProductWithUnits>> = combine(
        dao.observeActiveProducts(),
        dao.observeProductUnits(),
    ) { products, allUnits ->
        val unitMap = allUnits.groupBy { it.productId }
        products.sortedWith { a, b -> idCollator.compare(a.name, b.name) }.map { product ->
            val scale = maxOf(1, product.stockScale)
            val rawUnits = unitMap[product.id].orEmpty()
            val resolvedUnits = if (rawUnits.isNotEmpty()) {
                rawUnits.map { u ->
                    val fallbackBuy = when {
                        u.purchasePrice > 0L -> u.purchasePrice
                        product.purchasePrice > 0L -> maxOf(
                            1L,
                            ((product.purchasePrice.toDouble() * maxOf(1, u.conversionFactor)) / scale.toDouble()).roundToLong()
                        )
                        else -> 0L
                    }
                    u.copy(purchasePrice = fallbackBuy)
                }
            } else {
                listOf(
                    ProductUnitEntity(
                        id = 0L,
                        productId = product.id,
                        unitName = "Pcs",
                        price = product.price,
                        purchasePrice = maxOf(0L, product.purchasePrice),
                        conversionFactor = scale,
                    )
                )
            }
            ProductWithUnits(product = product, units = resolvedUnits)
        }
    }

    val managedCategories: Flow<List<CategoryColorEntity>> = dao.observeCategoryColors().map { list ->
        list.sortedWith { a, b -> idCollator.compare(a.categoryName, b.categoryName) }
    }

    val customers: Flow<List<CustomerEntity>> = dao.observeCustomers().map { list ->
        list.sortedWith { a, b -> idCollator.compare(a.name, b.name) }
    }

    val transactionsWithItems: Flow<List<TransactionWithItems>> = combine(
        dao.observeTransactions(),
        dao.observeTransactionItems(),
    ) { transactions, items ->
        val itemMap = items.groupBy { it.transactionId }
        transactions.map { tx ->
            TransactionWithItems(transaction = tx, items = itemMap[tx.id].orEmpty())
        }
    }

    val expenses: Flow<List<ExpenseEntity>> = dao.observeExpenses()

    val purchasesWithItems: Flow<List<PurchaseWithItems>> = combine(
        dao.observePurchases(),
        dao.observePurchaseItems(),
    ) { purchases, items ->
        val itemMap = items.groupBy { it.purchaseId }
        purchases.map { purchase ->
            PurchaseWithItems(purchase = purchase, items = itemMap[purchase.id].orEmpty())
        }
    }

    val cashierUsers: Flow<List<CashierUserEntity>> = dao.observeCashierUsers().map { list ->
        list.sortedWith { a, b -> idCollator.compare(a.name, b.name) }
    }

    val adminNotifications: Flow<List<AdminNotificationEntity>> = dao.observeAdminNotifications()

    suspend fun ensureInitialized() {
        db.withTransaction {
            val profile = dao.getStoreProfile()
            if (profile == null) {
                dao.upsertStoreProfile(StoreProfileEntity())
            }
            if (dao.getAllCategoryColors().isEmpty()) {
                dao.insertCategoryColors(
                    listOf(
                        CategoryColorEntity("Sembako", 0),
                        CategoryColorEntity("Minuman", 2),
                        CategoryColorEntity("Snack", 1),
                        CategoryColorEntity("Kebutuhan", 3),
                        CategoryColorEntity("Lainnya", 4),
                    )
                )
            }
            if (dao.getAllCashierUsers().isEmpty()) {
                val p = dao.getStoreProfile() ?: StoreProfileEntity()
                dao.insertCashierUser(
                    CashierUserEntity(
                        name = "Kasir",
                        username = p.kasirUsername,
                        pin = p.kasirPin,
                        createdAt = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    private fun modPalette(idx: Int): Int {
        val n = PRODUCT_TAG_PALETTE.size
        return ((idx % n) + n) % n
    }

    private fun resolveUniqueCategoryColor(
        categories: List<CategoryColorEntity>,
        categoryName: String,
        requestedIndex: Int,
    ): Int {
        val usedByOthers = categories
            .filter { !it.categoryName.equals(categoryName, ignoreCase = true) }
            .map { modPalette(it.colorIndex) }
            .toSet()
        val normalized = modPalette(requestedIndex)
        if (normalized !in usedByOthers) return normalized
        for (i in PRODUCT_TAG_PALETTE.indices) {
            if (i !in usedByOthers) return i
        }
        return normalized
    }

    private fun computeUnitPurchasePrice(product: ProductEntity, unit: ProductUnitEntity): Long {
        if (unit.purchasePrice > 0L) return unit.purchasePrice
        if (product.purchasePrice <= 0L) return 0L
        val scale = maxOf(1, product.stockScale).toDouble()
        val factor = maxOf(1, unit.conversionFactor).toDouble()
        return maxOf(0L, ((product.purchasePrice.toDouble() * factor) / scale).roundToLong())
    }

    private fun startOfDayMillis(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    suspend fun setActiveSessionUser(role: UserRole, userName: String, loggedIn: Boolean) {
        val current = dao.getStoreProfile() ?: StoreProfileEntity()
        dao.upsertStoreProfile(
            current.copy(
                activeRole = role.name,
                activeUserName = userName,
                isLoggedIn = loggedIn,
            )
        )
    }

    suspend fun setLoggedIn(loggedIn: Boolean) {
        val current = dao.getStoreProfile() ?: StoreProfileEntity()
        dao.upsertStoreProfile(current.copy(isLoggedIn = loggedIn))
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        val current = dao.getStoreProfile() ?: StoreProfileEntity()
        dao.upsertStoreProfile(current.copy(themeMode = mode.name))
    }

    suspend fun saveStoreProfile(profile: StoreProfileEntity) {
        val clean = profile.copy(
            id = 1,
            storeName = profile.storeName.trim().ifEmpty { "ADIMBA Retail" },
            storeAddress = profile.storeAddress.trim(),
            storePhone = profile.storePhone.trim(),
            receiptFooter = profile.receiptFooter.trim().ifEmpty { "Terima kasih telah berbelanja!" },
            receiptPrefix = profile.receiptPrefix.trim().uppercase().take(5).ifEmpty { "ADM" },
            activeUserName = profile.activeUserName.trim().ifEmpty { "Admin" },
            adminUsername = profile.adminUsername.trim().ifEmpty { "admin" },
            adminPin = profile.adminPin.trim(),
            kasirUsername = profile.kasirUsername.trim().ifEmpty { "kasir" },
            kasirPin = profile.kasirPin.trim(),
            soUsername = profile.soUsername.trim().ifEmpty { "so" },
            soPin = profile.soPin.trim(),
        )
        dao.upsertStoreProfile(clean)
    }

    suspend fun saveCategory(oldName: String?, newName: String, colorIndex: Int) {
        val cleanNew = newName.trim()
        require(cleanNew.isNotEmpty()) { "Nama kategori wajib diisi" }
        val cleanOld = oldName?.trim()?.ifEmpty { null }
        val lookupForConflict = cleanOld ?: cleanNew

        db.withTransaction {
            val allCats = dao.getAllCategoryColors()
            val usedByOthers = allCats
                .filter {
                    !it.categoryName.equals(lookupForConflict, ignoreCase = true) &&
                        !it.categoryName.equals(cleanNew, ignoreCase = true)
                }
                .map { modPalette(it.colorIndex) }
                .toSet()

            val normalizedRequested = modPalette(colorIndex)
            var finalColor = normalizedRequested
            if (normalizedRequested in usedByOthers) {
                for (i in PRODUCT_TAG_PALETTE.indices) {
                    if (i !in usedByOthers) {
                        finalColor = i
                        break
                    }
                }
            }

            if (cleanOld != null && !cleanOld.equals(cleanNew, ignoreCase = true)) {
                dao.deleteCategoryByName(cleanOld)
                dao.updateProductsCategory(cleanOld, cleanNew, finalColor)
            } else {
                dao.updateProductsColorForCategory(cleanNew, finalColor)
            }
            dao.deleteCategoryByName(cleanNew)
            dao.upsertCategoryColor(CategoryColorEntity(cleanNew, finalColor))
        }
    }

    suspend fun deleteCategory(categoryName: String) {
        val cleanTarget = categoryName.trim()
        if (cleanTarget.isEmpty()) return

        db.withTransaction {
            val fallbackName = "Lainnya"
            dao.deleteCategoryByName(cleanTarget)
            if (!cleanTarget.equals(fallbackName, ignoreCase = true)) {
                val remaining = dao.getAllCategoryColors()
                var fallback = remaining.firstOrNull { it.categoryName.equals(fallbackName, ignoreCase = true) }
                if (fallback == null) {
                    val color = resolveUniqueCategoryColor(remaining, fallbackName, 4)
                    fallback = CategoryColorEntity(fallbackName, color)
                    dao.upsertCategoryColor(fallback)
                }
                dao.updateProductsCategory(cleanTarget, fallbackName, fallback.colorIndex)
            }
        }
    }

    suspend fun saveProductWithUnits(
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
    ): Long {
        val safeScale = maxOf(1, stockScale)
        val cleanedCategory = category.trim().ifEmpty { "Lainnya" }
        val namedUnits = units.filter { it.unitName.trim().isNotEmpty() }
        require(namedUnits.isNotEmpty()) { "Minimal Satuan Default harus diisi" }
        require(namedUnits.none { it.purchasePrice <= 0L }) {
            "Harga beli wajib diisi (> 0) untuk setiap satuan produk"
        }
        require(namedUnits.none { it.price <= 0L }) {
            "Harga jual wajib diisi (> 0) untuk setiap satuan produk"
        }

        val normalizedUnits = namedUnits.mapIndexed { idx, u ->
            ProductUnitInput(
                unitName = u.unitName.trim(),
                price = maxOf(1L, u.price),
                purchasePrice = maxOf(1L, u.purchasePrice),
                conversionFactor = if (idx == 0) safeScale else maxOf(1, u.conversionFactor),
            )
        }

        return db.withTransaction {
            val categories = dao.getAllCategoryColors()
            val existingCategory = categories.firstOrNull {
                it.categoryName.equals(cleanedCategory, ignoreCase = true)
            }
            val resolvedColor = existingCategory?.colorIndex ?: run {
                val unique = resolveUniqueCategoryColor(categories, cleanedCategory, colorTagIndex)
                dao.upsertCategoryColor(CategoryColorEntity(cleanedCategory, unique))
                unique
            }

            val existing = existingId?.let { dao.getProductById(it) }
            val now = System.currentTimeMillis()
            val entity = ProductEntity(
                id = existing?.id ?: 0L,
                name = name.trim(),
                sku = sku.trim().uppercase(),
                category = cleanedCategory,
                price = normalizedUnits[0].price,
                purchasePrice = normalizedUnits[0].purchasePrice,
                stock = maxOf(0, stock),
                stockScale = safeScale,
                minStock = maxOf(0, minStock),
                colorTagIndex = resolvedColor,
                imagePath = imagePath.trim(),
                isActive = true,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            val savedId = dao.insertProduct(entity)
            dao.deleteUnitsForProduct(savedId)
            dao.insertProductUnits(
                normalizedUnits.map { u ->
                    ProductUnitEntity(
                        productId = savedId,
                        unitName = u.unitName,
                        price = u.price,
                        purchasePrice = u.purchasePrice,
                        conversionFactor = u.conversionFactor,
                    )
                }
            )
            savedId
        }
    }

    suspend fun archiveProduct(productId: Long) {
        dao.archiveProduct(productId, System.currentTimeMillis())
    }

    suspend fun commitQuickStockChanges(deltasByProductId: Map<Long, Int>): Int {
        if (deltasByProductId.isEmpty()) return 0
        var updatedCount = 0
        val now = System.currentTimeMillis()
        db.withTransaction {
            val products = dao.getAllProducts()
            for (p in products) {
                val delta = deltasByProductId[p.id] ?: 0
                if (delta == 0) continue
                val scale = maxOf(1, p.stockScale)
                val nextStock = maxOf(0, p.stock + delta * scale)
                if (nextStock != p.stock) {
                    dao.updateProduct(p.copy(stock = nextStock, updatedAt = now))
                    updatedCount++
                }
            }
        }
        return updatedCount
    }

    data class ImportSummary(val insertedCount: Int, val updatedCount: Int, val skippedCount: Int)

    suspend fun importProductsFromExcel(rows: List<ImportedProductRow>): ImportSummary {
        var inserted = 0
        var updated = 0
        var skipped = 0

        db.withTransaction {
            for (row in rows) {
                val cleanName = row.name.trim()
                val cleanUnits = row.units.filter {
                    it.unitName.trim().isNotEmpty() && it.price > 0L && it.purchasePrice > 0L
                }
                if (cleanName.isEmpty() || cleanUnits.isEmpty() || cleanUnits.size != row.units.size) {
                    skipped++
                    continue
                }
                val activeProducts = dao.getActiveProducts()
                val cleanSku = row.sku.trim().uppercase()
                val existing = (if (cleanSku.isNotEmpty()) {
                    activeProducts.firstOrNull { it.sku.equals(cleanSku, ignoreCase = true) }
                } else null) ?: activeProducts.firstOrNull {
                    it.name.equals(cleanName, ignoreCase = true)
                }

                if (existing != null) updated++ else inserted++

                saveProductWithUnits(
                    existingId = existing?.id,
                    name = cleanName,
                    sku = cleanSku.ifEmpty { existing?.sku ?: "" },
                    category = row.category.trim().ifEmpty { "Lainnya" },
                    stock = maxOf(0, row.stock),
                    minStock = maxOf(0, row.minStock),
                    imagePath = existing?.imagePath ?: "",
                    colorTagIndex = row.categoryColorIndex,
                    units = cleanUnits,
                    stockScale = maxOf(1, row.stockScale),
                )
            }
        }
        return ImportSummary(inserted, updated, skipped)
    }

    suspend fun seedStarterCatalog(): Int {
        val existingActive = dao.getActiveProducts()
        if (existingActive.isNotEmpty()) return 0

        data class Starter(
            val name: String,
            val sku: String,
            val category: String,
            val stock: Int,
            val minStock: Int,
            val colorTagIndex: Int,
            val units: List<ProductUnitInput>,
        )

        val starter = listOf(
            Starter(
                "Beras Pandan Wangi Premium 5 Kg", "SMB-001", "Sembako", 45, 10, 0,
                listOf(
                    ProductUnitInput("Sak 5 Kg", 74000, 64000, 1),
                    ProductUnitInput("Karung 25 Kg", 355000, 315000, 5),
                ),
            ),
            Starter(
                "Minyak Goreng Sawit Refill 2 Liter", "SMB-002", "Sembako", 60, 12, 0,
                listOf(
                    ProductUnitInput("Pouch 2L", 36000, 31000, 1),
                    ProductUnitInput("Dus 6 Pouch", 210000, 183000, 6),
                ),
            ),
            Starter(
                "Gula Pasir Kristal Putih 1 Kg", "SMB-003", "Sembako", 8, 10, 0,
                listOf(
                    ProductUnitInput("Bungkus 1 Kg", 17500, 15000, 1),
                    ProductUnitInput("Bal 10 Kg", 168000, 147000, 10),
                ),
            ),
            Starter(
                "Air Mineral Pegunungan 600 ml", "MNM-001", "Minuman", 120, 24, 2,
                listOf(
                    ProductUnitInput("Botol", 4000, 2800, 1),
                    ProductUnitInput("Pack 6", 22000, 16000, 6),
                    ProductUnitInput("Dus 24", 82000, 62000, 24),
                ),
            ),
            Starter(
                "Susu UHT Full Cream Keluarga 1 L", "MNM-002", "Minuman", 48, 12, 2,
                listOf(
                    ProductUnitInput("Kotak 1 L", 21000, 17500, 1),
                    ProductUnitInput("Dus 12 Kotak", 240000, 204000, 12),
                ),
            ),
            Starter(
                "Deterjen Cair Konsentrat 750 ml", "RTG-001", "Kebutuhan", 4, 6, 3,
                listOf(
                    ProductUnitInput("Pouch", 19500, 15500, 1),
                    ProductUnitInput("Karton 12", 222000, 180000, 12),
                ),
            ),
            Starter(
                "Biskuit Mentega Kaleng 300 g", "SNK-001", "Snack", 30, 6, 1,
                listOf(
                    ProductUnitInput("Kaleng", 28000, 22500, 1),
                    ProductUnitInput("Karton 6", 160000, 132000, 6),
                ),
            ),
            Starter(
                "Teh Celup Wangi Kotak Isi 25", "MNM-003", "Minuman", 75, 15, 2,
                listOf(
                    ProductUnitInput("Kotak", 9500, 7500, 1),
                    ProductUnitInput("Slop 5", 45000, 36500, 5),
                    ProductUnitInput("Karton 20", 175000, 142000, 20),
                ),
            ),
        )

        db.withTransaction {
            for (item in starter) {
                saveProductWithUnits(
                    existingId = null,
                    name = item.name,
                    sku = item.sku,
                    category = item.category,
                    stock = item.stock,
                    minStock = item.minStock,
                    imagePath = "",
                    colorTagIndex = item.colorTagIndex,
                    units = item.units,
                    stockScale = 1,
                )
            }
        }
        return starter.size
    }

    suspend fun completeCheckout(
        lines: List<Triple<ProductEntity, ProductUnitEntity, Int>>,
        discountAmount: Long,
        paymentMethod: PaymentMethod,
        amountReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        createdAt: Long = System.currentTimeMillis(),
        addPastNotificationRole: UserRole? = null,
    ): TransactionWithItems {
        require(lines.isNotEmpty()) { "Keranjang kosong" }

        return db.withTransaction {
            val profile = dao.getStoreProfile() ?: StoreProfileEntity()
            val dayStart = startOfDayMillis(createdAt)
            val dayEnd = dayStart + 86_400_000L
            val dailySeq = dao.countTransactionsInRange(dayStart, dayEnd) + 1
            val dateCode = formatReceiptDateCode(createdAt)
            val receiptNumber = "${profile.receiptPrefix}-$dateCode-${dailySeq.toString().padStart(4, '0')}"

            val subtotal = lines.sumOf { (_, unit, qty) -> unit.price * qty.toLong() }
            val safeDiscount = discountAmount.coerceIn(0L, subtotal)
            val totalAmount = maxOf(0L, subtotal - safeDiscount)

            val isKasbon = paymentMethod == PaymentMethod.KASBON
            var resolvedCustomerName = customerName.trim().ifEmpty { "Pelanggan Umum" }

            if (isKasbon) {
                requireNotNull(customerId) { "Metode Kasbon wajib memilih pelanggan terdaftar" }
                val cust = dao.getCustomerById(customerId)
                    ?: throw IllegalStateException("Pelanggan Kasbon tidak ditemukan di data Pelanggan")
                resolvedCustomerName = cust.name
                dao.updateCustomer(
                    cust.copy(
                        kasbonBalance = maxOf(0L, cust.kasbonBalance + totalAmount),
                        updatedAt = createdAt,
                    )
                )
            }

            val txStatus = if (isKasbon) TransactionStatus.UNPAID else TransactionStatus.COMPLETED
            val effectiveCash = when {
                isKasbon -> 0L
                paymentMethod == PaymentMethod.TUNAI -> amountReceived
                else -> totalAmount
            }
            val changeAmount = if (isKasbon || paymentMethod != PaymentMethod.TUNAI) {
                0L
            } else {
                maxOf(0L, effectiveCash - totalAmount)
            }

            val resolvedCashierName = profile.activeUserName.trim().ifEmpty {
                UserRole.fromName(profile.activeRole).label
            }

            val txEntity = TransactionEntity(
                receiptNumber = receiptNumber,
                subtotal = subtotal,
                discountAmount = safeDiscount,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod.name,
                amountReceived = effectiveCash,
                changeAmount = changeAmount,
                customerId = customerId,
                customerName = resolvedCustomerName,
                notes = notes.trim(),
                cashierName = resolvedCashierName,
                status = txStatus.name,
                createdAt = createdAt,
            )

            val txId = dao.insertTransaction(txEntity)
            val savedTx = txEntity.copy(id = txId)

            val itemEntities = lines.map { (product, unit, qty) ->
                TransactionItemEntity(
                    transactionId = txId,
                    productId = product.id,
                    productName = product.name,
                    unitName = unit.unitName,
                    conversionFactor = unit.conversionFactor,
                    unitPrice = unit.price,
                    unitPurchasePrice = computeUnitPurchasePrice(product, unit),
                    quantity = qty,
                    lineTotal = unit.price * qty.toLong(),
                )
            }
            dao.insertTransactionItems(itemEntities)

            val deductMap = HashMap<Long, Int>()
            for ((product, unit, qty) in lines) {
                val deduct = qty * maxOf(1, unit.conversionFactor)
                deductMap[product.id] = (deductMap[product.id] ?: 0) + deduct
            }

            val now = System.currentTimeMillis()
            for ((prodId, deduct) in deductMap) {
                val p = dao.getProductById(prodId) ?: continue
                dao.updateProduct(p.copy(stock = maxOf(0, p.stock - deduct), updatedAt = now))
            }

            if (addPastNotificationRole != null) {
                dao.insertAdminNotification(
                    AdminNotificationEntity(
                        eventType = "ADD_PAST_TRANSACTION",
                        title = "Transaksi Lampau Ditambahkan (${addPastNotificationRole.label})",
                        message = "Nota ${savedTx.receiptNumber} (${formatRupiah(savedTx.totalAmount)}) ditambahkan untuk tanggal ${formatDateTime(createdAt)}.",
                        actorRole = addPastNotificationRole.name,
                        createdAt = System.currentTimeMillis(),
                        isRead = false,
                    )
                )
            }

            TransactionWithItems(savedTx, dao.getItemsForTransaction(txId))
        }
    }

    suspend fun resolveEditableLines(lines: List<EditableTxLineInput>): List<Triple<ProductEntity, ProductUnitEntity, Int>> {
        val products = dao.getAllProducts().associateBy { it.id }
        val units = dao.getAllProductUnits()
        val now = System.currentTimeMillis()
        return lines.map { line ->
            val prod = products[line.productId] ?: ProductEntity(
                id = line.productId,
                name = line.productName,
                sku = "",
                category = "Lainnya",
                price = line.unitPrice,
                purchasePrice = 0L,
                stock = 0,
                stockScale = 1,
                minStock = 0,
                colorTagIndex = 0,
                imagePath = "",
                isActive = true,
                createdAt = now,
                updatedAt = now,
            )
            val matchedUnit = units.firstOrNull {
                it.productId == line.productId && it.unitName.equals(line.unitName, ignoreCase = true)
            }
            val unit = ProductUnitEntity(
                id = matchedUnit?.id ?: 0L,
                productId = line.productId,
                unitName = line.unitName,
                price = line.unitPrice,
                purchasePrice = matchedUnit?.purchasePrice ?: 0L,
                conversionFactor = line.conversionFactor,
            )
            Triple(prod, unit, line.quantity)
        }
    }

    suspend fun updateTransactionWithItems(
        transactionId: Long,
        newLines: List<Triple<ProductEntity, ProductUnitEntity, Int>>,
        discountAmount: Long,
        paymentMethod: PaymentMethod,
        amountReceived: Long,
        customerId: Long?,
        customerName: String,
        notes: String,
        actorRole: UserRole,
        newCreatedAt: Long? = null,
    ): TransactionWithItems? {
        require(newLines.isNotEmpty()) { "Transaksi minimal harus memiliki 1 barang" }

        return db.withTransaction {
            val oldTx = dao.getTransactionById(transactionId) ?: return@withTransaction null
            val oldItems = dao.getItemsForTransaction(transactionId)
            val now = System.currentTimeMillis()

            val stockDeltaMap = HashMap<Long, Int>()
            if (TransactionStatus.fromName(oldTx.status) != TransactionStatus.VOIDED) {
                for (oldItem in oldItems) {
                    val restore = oldItem.quantity * maxOf(1, oldItem.conversionFactor)
                    stockDeltaMap[oldItem.productId] = (stockDeltaMap[oldItem.productId] ?: 0) + restore
                }
            }

            if (TransactionStatus.fromName(oldTx.status) == TransactionStatus.UNPAID && oldTx.customerId != null) {
                dao.getCustomerById(oldTx.customerId)?.let { cust ->
                    dao.updateCustomer(
                        cust.copy(
                            kasbonBalance = maxOf(0L, cust.kasbonBalance - oldTx.totalAmount),
                            updatedAt = now,
                        )
                    )
                }
            }

            val subtotal = newLines.sumOf { (_, unit, qty) -> unit.price * qty.toLong() }
            val safeDiscount = discountAmount.coerceIn(0L, subtotal)
            val totalAmount = maxOf(0L, subtotal - safeDiscount)

            val isKasbon = paymentMethod == PaymentMethod.KASBON
            var resolvedCustomerName = customerName.trim().ifEmpty { "Pelanggan Umum" }

            if (TransactionStatus.fromName(oldTx.status) != TransactionStatus.VOIDED && isKasbon) {
                requireNotNull(customerId) { "Metode Kasbon wajib memilih pelanggan terdaftar" }
                val cust = dao.getCustomerById(customerId)
                    ?: throw IllegalStateException("Pelanggan Kasbon tidak ditemukan")
                resolvedCustomerName = cust.name
                dao.updateCustomer(
                    cust.copy(
                        kasbonBalance = maxOf(0L, cust.kasbonBalance + totalAmount),
                        updatedAt = now,
                    )
                )
            }

            val nextStatus = when {
                TransactionStatus.fromName(oldTx.status) == TransactionStatus.VOIDED -> TransactionStatus.VOIDED
                isKasbon -> TransactionStatus.UNPAID
                else -> TransactionStatus.COMPLETED
            }
            val effectiveCash = when {
                isKasbon -> 0L
                paymentMethod == PaymentMethod.TUNAI -> amountReceived
                else -> totalAmount
            }
            val changeAmount = if (isKasbon || paymentMethod != PaymentMethod.TUNAI) {
                0L
            } else {
                maxOf(0L, effectiveCash - totalAmount)
            }

            val updatedTx = oldTx.copy(
                createdAt = newCreatedAt ?: oldTx.createdAt,
                subtotal = subtotal,
                discountAmount = safeDiscount,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod.name,
                amountReceived = effectiveCash,
                changeAmount = changeAmount,
                customerId = customerId,
                customerName = resolvedCustomerName,
                notes = notes.trim(),
                status = nextStatus.name,
            )
            dao.updateTransaction(updatedTx)

            dao.deleteTransactionItems(transactionId)
            val newItemEntities = newLines.map { (product, unit, qty) ->
                TransactionItemEntity(
                    transactionId = transactionId,
                    productId = product.id,
                    productName = product.name,
                    unitName = unit.unitName,
                    conversionFactor = unit.conversionFactor,
                    unitPrice = unit.price,
                    unitPurchasePrice = computeUnitPurchasePrice(product, unit),
                    quantity = qty,
                    lineTotal = unit.price * qty.toLong(),
                )
            }
            dao.insertTransactionItems(newItemEntities)

            if (nextStatus != TransactionStatus.VOIDED) {
                for ((product, unit, qty) in newLines) {
                    val deduct = qty * maxOf(1, unit.conversionFactor)
                    stockDeltaMap[product.id] = (stockDeltaMap[product.id] ?: 0) - deduct
                }
            }

            for ((prodId, delta) in stockDeltaMap) {
                if (delta == 0) continue
                val p = dao.getProductById(prodId) ?: continue
                dao.updateProduct(p.copy(stock = maxOf(0, p.stock + delta), updatedAt = now))
            }

            dao.insertAdminNotification(
                AdminNotificationEntity(
                    eventType = "EDIT_TRANSACTION",
                    title = "Transaksi Diedit (${actorRole.label})",
                    message = "Nota ${oldTx.receiptNumber} diperbarui dari ${formatRupiah(oldTx.totalAmount)} menjadi ${formatRupiah(totalAmount)} (${newLines.size} jenis barang).",
                    actorRole = actorRole.name,
                    createdAt = now,
                    isRead = false,
                )
            )

            TransactionWithItems(updatedTx, dao.getItemsForTransaction(transactionId))
        }
    }

    suspend fun voidTransaction(transactionId: Long, actorRole: UserRole) {
        db.withTransaction {
            val existing = dao.getTransactionById(transactionId) ?: return@withTransaction
            if (TransactionStatus.fromName(existing.status) == TransactionStatus.VOIDED) return@withTransaction

            val items = dao.getItemsForTransaction(transactionId)
            val now = System.currentTimeMillis()

            if (TransactionStatus.fromName(existing.status) == TransactionStatus.UNPAID && existing.customerId != null) {
                dao.getCustomerById(existing.customerId)?.let { cust ->
                    dao.updateCustomer(
                        cust.copy(
                            kasbonBalance = maxOf(0L, cust.kasbonBalance - existing.totalAmount),
                            updatedAt = now,
                        )
                    )
                }
            }

            val restoreMap = HashMap<Long, Int>()
            for (item in items) {
                val qty = item.quantity * maxOf(1, item.conversionFactor)
                restoreMap[item.productId] = (restoreMap[item.productId] ?: 0) + qty
            }
            for ((prodId, restore) in restoreMap) {
                val p = dao.getProductById(prodId) ?: continue
                dao.updateProduct(p.copy(stock = p.stock + restore, updatedAt = now))
            }

            dao.updateTransaction(existing.copy(status = TransactionStatus.VOIDED.name))
            dao.insertAdminNotification(
                AdminNotificationEntity(
                    eventType = "VOID_BY_KASIR",
                    title = "Pembatalan Transaksi oleh ${actorRole.label}",
                    message = "Nota ${existing.receiptNumber} (${formatRupiah(existing.totalAmount)}) dibatalkan oleh ${actorRole.label}. Stok otomatis dikembalikan.",
                    actorRole = actorRole.name,
                    createdAt = now,
                    isRead = false,
                )
            )
        }
    }

    suspend fun deleteTransaction(transactionId: Long, actorRole: UserRole) {
        db.withTransaction {
            val existing = dao.getTransactionById(transactionId) ?: return@withTransaction
            val items = dao.getItemsForTransaction(transactionId)
            val now = System.currentTimeMillis()

            if (TransactionStatus.fromName(existing.status) != TransactionStatus.VOIDED) {
                val restoreMap = HashMap<Long, Int>()
                for (item in items) {
                    val qty = item.quantity * maxOf(1, item.conversionFactor)
                    restoreMap[item.productId] = (restoreMap[item.productId] ?: 0) + qty
                }
                for ((prodId, restore) in restoreMap) {
                    val p = dao.getProductById(prodId) ?: continue
                    dao.updateProduct(p.copy(stock = p.stock + restore, updatedAt = now))
                }
            }

            if (TransactionStatus.fromName(existing.status) == TransactionStatus.UNPAID && existing.customerId != null) {
                dao.getCustomerById(existing.customerId)?.let { cust ->
                    dao.updateCustomer(
                        cust.copy(
                            kasbonBalance = maxOf(0L, cust.kasbonBalance - existing.totalAmount),
                            updatedAt = now,
                        )
                    )
                }
            }

            dao.deleteTransactionItems(transactionId)
            dao.deleteTransactionById(transactionId)
            dao.insertAdminNotification(
                AdminNotificationEntity(
                    eventType = "DELETE_TRANSACTION",
                    title = "Riwayat Transaksi Dihapus (${actorRole.label})",
                    message = "Nota ${existing.receiptNumber} senilai ${formatRupiah(existing.totalAmount)} telah dihapus dari riwayat.",
                    actorRole = actorRole.name,
                    createdAt = now,
                    isRead = false,
                )
            )
        }
    }

    // Customers
    suspend fun saveCustomer(
        existingId: Long?,
        name: String,
        phone: String,
        address: String,
        kasbonBalance: Long,
        notes: String,
    ) {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Nama pelanggan wajib diisi" }
        val now = System.currentTimeMillis()
        val existing = existingId?.let { dao.getCustomerById(it) }
        val entity = CustomerEntity(
            id = existing?.id ?: 0L,
            name = cleanName,
            phone = phone.trim(),
            address = address.trim(),
            kasbonBalance = maxOf(0L, kasbonBalance),
            notes = notes.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        dao.insertCustomer(entity)
    }

    suspend fun deleteCustomer(customerId: Long) {
        dao.deleteCustomerById(customerId)
    }

    suspend fun payCustomerKasbon(customerId: Long, paidAmount: Long) {
        if (paidAmount <= 0L) return
        db.withTransaction {
            val cust = dao.getCustomerById(customerId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            val nextBalance = maxOf(0L, cust.kasbonBalance - paidAmount)
            dao.updateCustomer(cust.copy(kasbonBalance = nextBalance, updatedAt = now))
            if (nextBalance == 0L) {
                dao.markCustomerKasbonTransactionsPaid(customerId)
            }
        }
    }

    suspend fun seedStarterCustomers(): Int {
        if (dao.getAllCustomers().isNotEmpty()) return 0
        val now = System.currentTimeMillis()
        dao.insertCustomer(
            CustomerEntity(
                name = "Ibu Siti Aminah",
                phone = "0812-3456-7890",
                address = "Jl. Melati No. 4",
                kasbonBalance = 0L,
                notes = "Pelanggan tetap sembako",
                createdAt = now,
                updatedAt = now,
            )
        )
        dao.insertCustomer(
            CustomerEntity(
                name = "Pak Hendra Warung",
                phone = "0856-9876-5432",
                address = "Gg. Kamboja RT 02",
                kasbonBalance = 0L,
                notes = "Belanja grosir mingguan",
                createdAt = now,
                updatedAt = now,
            )
        )
        return 2
    }

    // Expenses
    suspend fun saveExpense(
        existingId: Long?,
        title: String,
        category: String,
        amount: Long,
        notes: String,
        createdAt: Long,
        actorRole: UserRole,
    ) {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Nama pengeluaran wajib diisi" }
        val entity = ExpenseEntity(
            id = existingId ?: 0L,
            title = cleanTitle,
            category = category.trim().ifEmpty { "Operasional" },
            amount = maxOf(0L, amount),
            notes = notes.trim(),
            createdAt = createdAt,
            actorRole = actorRole.name,
        )
        dao.insertExpense(entity)
    }

    suspend fun deleteExpense(expenseId: Long) {
        dao.deleteExpenseById(expenseId)
    }

    // Purchases
    suspend fun createPurchase(
        supplierName: String,
        createdAt: Long,
        notes: String,
        lines: List<PurchaseLineInput>,
        invoiceImagePath: String,
        actorRole: UserRole,
    ) {
        require(lines.isNotEmpty()) { "Pilih minimal 1 barang untuk restock" }

        db.withTransaction {
            val dayStart = startOfDayMillis(createdAt)
            val seq = dao.countPurchasesSince(dayStart) + 1
            val dateCode = formatReceiptDateCode(createdAt)
            val purchaseNumber = "PO-$dateCode-${seq.toString().padStart(4, '0')}"
            val totalAmount = lines.sumOf { maxOf(0L, it.unitCost) * maxOf(1, it.quantity).toLong() }

            val purchase = PurchaseEntity(
                purchaseNumber = purchaseNumber,
                supplierName = supplierName.trim().ifEmpty { "Supplier Umum" },
                totalAmount = totalAmount,
                notes = notes.trim(),
                invoiceImagePath = invoiceImagePath.trim(),
                createdAt = createdAt,
                actorRole = actorRole.name,
            )
            val purchaseId = dao.insertPurchase(purchase)

            val itemEntities = lines.map { line ->
                val qty = maxOf(1, line.quantity)
                val unitCost = maxOf(0L, line.unitCost)
                PurchaseItemEntity(
                    purchaseId = purchaseId,
                    productId = line.product.id,
                    productName = line.product.name,
                    unitName = line.unitName.trim(),
                    conversionFactor = maxOf(1, line.conversionFactor),
                    unitCost = unitCost,
                    quantity = qty,
                    lineTotal = unitCost * qty.toLong(),
                )
            }
            dao.insertPurchaseItems(itemEntities)

            val addMap = HashMap<Long, Int>()
            for (line in lines) {
                val added = maxOf(1, line.quantity) * maxOf(1, line.conversionFactor)
                addMap[line.product.id] = (addMap[line.product.id] ?: 0) + added
            }
            val now = System.currentTimeMillis()
            for ((prodId, added) in addMap) {
                val p = dao.getProductById(prodId) ?: continue
                dao.updateProduct(p.copy(stock = p.stock + added, updatedAt = now))
            }
        }
    }

    suspend fun deletePurchase(purchaseId: Long) {
        db.withTransaction {
            dao.getPurchaseById(purchaseId) ?: return@withTransaction
            val items = dao.getItemsForPurchase(purchaseId)
            val now = System.currentTimeMillis()
            val revertMap = HashMap<Long, Int>()
            for (item in items) {
                val qty = item.quantity * maxOf(1, item.conversionFactor)
                revertMap[item.productId] = (revertMap[item.productId] ?: 0) + qty
            }
            for ((prodId, revert) in revertMap) {
                val p = dao.getProductById(prodId) ?: continue
                dao.updateProduct(p.copy(stock = maxOf(0, p.stock - revert), updatedAt = now))
            }
            dao.deletePurchaseItems(purchaseId)
            dao.deletePurchaseById(purchaseId)
        }
    }

    // Cashier users & Notifications
    suspend fun addCashierUser(name: String, username: String, pin: String) {
        dao.insertCashierUser(
            CashierUserEntity(
                name = name.trim(),
                username = username.trim(),
                pin = pin.trim(),
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteCashierUser(id: Long) {
        dao.deleteCashierUserById(id)
    }

    suspend fun markNotificationRead(id: Long) = dao.markNotificationRead(id)
    suspend fun markAllNotificationsRead() = dao.markAllNotificationsRead()
    suspend fun deleteNotification(id: Long) = dao.deleteNotificationById(id)
    suspend fun clearAllNotifications() = dao.clearAllNotifications()
}
