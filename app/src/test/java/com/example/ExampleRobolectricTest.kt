package com.example

import android.content.Context
import android.print.PrintAttributes
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AdimbaDatabase
import com.example.data.local.entity.AdminNotificationTypes
import com.example.data.local.entity.PaymentMethods
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionItemEntity
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.UserRole
import com.example.data.repository.CheckoutLineInput
import com.example.data.repository.PosRepository
import com.example.data.repository.ProductUnitInput
import com.example.data.repository.PurchaseLineInput
import com.example.ui.PosViewModel
import com.example.ui.navigation.AdimbaDestination
import com.example.ui.theme.AppThemeMode
import com.example.util.CurrencyFormatter
import com.example.util.DiscountCalculator
import com.example.util.InvoiceLayoutMetrics
import com.example.util.InvoicePaperSize
import com.example.util.ProductExcelHelper
import com.example.util.UnitConversionDraft
import com.example.util.UnitConversionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: AdimbaDatabase
    private lateinit var repository: PosRepository
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AdimbaDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { runnable -> runnable.run() }
            .setTransactionExecutor { runnable -> runnable.run() }
            .build()
        repository = PosRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ADIMBA", appName)
    }

    @Test
    fun `multi-unit product sets manual conversion factor even on unit 1 and checkout plus kasir void notify admin`() = runTest {
        val productId = repository.saveProductWithUnits(
            existingId = null,
            name = "Air Mineral Pegunungan 600 ml",
            sku = "MNM-001",
            category = "Minuman",
            stock = 50,
            minStock = 10,
            imagePath = "",
            colorTagIndex = 2,
            units = listOf(
                ProductUnitInput(unitName = "Botol", price = 4000L, conversionFactor = 1),
                ProductUnitInput(unitName = "Pack 6", price = 22000L, conversionFactor = 6),
                ProductUnitInput(unitName = "Dus 24", price = 82000L, conversionFactor = 24)
            )
        )
        val saved = repository.activeProductsWithUnits.first().first { it.product.id == productId }
        assertEquals("Botol", saved.defaultUnit.unitName)
        assertEquals(3, saved.units.size)

        val dusUnit = saved.units[2]
        val receipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(saved.product, dusUnit, quantity = 2)),
            discountAmount = 4000L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 200000L,
            customerName = "Ibu Sari",
            notes = ""
        )

        assertEquals(164000L, receipt.transaction.subtotal)
        assertEquals(160000L, receipt.transaction.totalAmount)
        assertEquals(40000L, receipt.transaction.changeAmount)
        assertTrue(receipt.transaction.receiptNumber.startsWith("ADM-"))

        val plainInvoice = CurrencyFormatter.buildPlainTextReceipt(receipt, StoreProfileEntity())
        assertTrue(plainInvoice.contains("\nNOTA\n"))
        assertTrue(plainInvoice.contains("Air Mineral Pegunungan 600 ml (Dus 24)"))
        assertTrue(plainInvoice.contains("Nama Barang | Qty | Harga | Total"))
        assertTrue(plainInvoice.contains("TOTAL BAYAR"))

        // 50 - (2 * 24) = 2 base units remaining (<= minStock of 10)
        val afterCheckoutProduct = repository.activeProductsWithUnits.first().first { it.product.id == productId }
        assertEquals(2, afterCheckoutProduct.product.stock)
        assertTrue(afterCheckoutProduct.product.stock <= afterCheckoutProduct.product.minStock)

        repository.voidTransaction(receipt.transaction.id, UserRole.KASIR)

        val afterVoidProduct = repository.activeProductsWithUnits.first().first { it.product.id == productId }
        assertEquals(50, afterVoidProduct.product.stock)

        val txHistory = repository.transactionsWithItems.first()
        assertEquals(TransactionStatus.VOIDED, txHistory.first().transaction.status)

        val notifications = repository.adminNotifications.first()
        assertEquals(1, notifications.size)
        assertEquals(AdminNotificationTypes.VOID_BY_KASIR, notifications.first().eventType)
        assertEquals(1, repository.unreadAdminNotificationCount.first())
    }

    @Test
    fun `category color synchronizes across products and excel export-import round-trips accurately`() = runTest {
        val p1Id = repository.saveProductWithUnits(
            existingId = null,
            name = "Beras Pandan Wangi 5 Kg",
            sku = "SMB-001",
            category = "Sembako",
            stock = 40,
            minStock = 8,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(
                ProductUnitInput("Sak 5 Kg", 74000L, 1),
                ProductUnitInput("Karung 25 Kg", 355000L, 5)
            )
        )
        val p2Id = repository.saveProductWithUnits(
            existingId = null,
            name = "Gula Pasir 1 Kg",
            sku = "SMB-002",
            category = "Sembako",
            stock = 12,
            minStock = 10,
            imagePath = "",
            colorTagIndex = 4,
            units = listOf(ProductUnitInput("Bungkus", 17500L, 1))
        )

        val allProductsBefore = repository.activeProductsWithUnits.first()
        val p1Before = allProductsBefore.first { it.product.id == p1Id }
        val p2Before = allProductsBefore.first { it.product.id == p2Id }
        // Saving a product does NOT change an existing category's color; color stays 0
        assertEquals(0, p1Before.product.colorTagIndex)
        assertEquals(0, p2Before.product.colorTagIndex)
        assertEquals(0, repository.categoryColors.first()["sembako"])

        // Category color can only be changed via Pengaturan (saveCategory)
        repository.saveCategory(oldName = "Sembako", newName = "Sembako", colorIndex = 4)

        val allProducts = repository.activeProductsWithUnits.first()
        val p1 = allProducts.first { it.product.id == p1Id }
        val p2 = allProducts.first { it.product.id == p2Id }
        assertEquals(4, p1.product.colorTagIndex)
        assertEquals(4, p2.product.colorTagIndex)
        assertEquals(4, repository.categoryColors.first()["sembako"])

        val xlsxBytes = ByteArrayOutputStream().use { baos ->
            ProductExcelHelper.exportProductsToXlsx(
                products = allProducts,
                categoryColors = repository.categoryColors.first(),
                outputStream = baos
            )
            baos.toByteArray()
        }
        assertTrue(xlsxBytes.isNotEmpty())

        val parsedRows = ProductExcelHelper.importProductsFromXlsx(ByteArrayInputStream(xlsxBytes))
        assertEquals(2, parsedRows.size)
        val parsedBeras = parsedRows.first { it.sku == "SMB-001" }
        assertEquals("Beras Pandan Wangi 5 Kg", parsedBeras.name)
        assertEquals(40, parsedBeras.stock)
        assertEquals(8, parsedBeras.minStock)
        assertEquals(2, parsedBeras.units.size)
        assertEquals(5, parsedBeras.units[1].conversionFactor)

        val importResult = repository.importProductsFromExcel(
            parsedRows.map { row ->
                if (row.sku == "SMB-001") row.copy(stock = 55) else row
            } + listOf(
                com.example.data.repository.ImportedProductRow(
                    sku = "NEW-001",
                    name = "Kopi Tubruk Sachet",
                    category = "Minuman",
                    categoryColorIndex = 2,
                    stock = 30,
                    minStock = 5,
                    units = listOf(
                        ProductUnitInput("Sachet", 2000L, 1),
                        ProductUnitInput("Renteng 10", 18000L, 10)
                    )
                )
            )
        )
        assertEquals(1, importResult.insertedCount)
        assertEquals(2, importResult.updatedCount)

        val reloadedBeras = repository.activeProductsWithUnits.first().first { it.product.sku == "SMB-001" }
        assertEquals(55, reloadedBeras.product.stock)
    }

    @Test
    fun `admin can edit transaction add past transaction and delete restoring stock`() = runTest {
        val berasId = repository.saveProductWithUnits(
            existingId = null,
            name = "Beras 5 Kg",
            sku = "SMB-101",
            category = "Sembako",
            stock = 20,
            minStock = 5,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Sak", 70000L, 1))
        )
        val tehId = repository.saveProductWithUnits(
            existingId = null,
            name = "Teh Kotak",
            sku = "MNM-101",
            category = "Minuman",
            stock = 30,
            minStock = 5,
            imagePath = "",
            colorTagIndex = 2,
            units = listOf(
                ProductUnitInput("Kotak", 5000L, 1),
                ProductUnitInput("Pack 4", 19000L, 4)
            )
        )

        val catalog = repository.activeProductsWithUnits.first()
        val beras = catalog.first { it.product.id == berasId }
        val teh = catalog.first { it.product.id == tehId }

        val receipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(beras.product, beras.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 150000L,
            customerName = "Pak Budi",
            notes = ""
        )

        assertEquals(18, repository.activeProductsWithUnits.first().first { it.product.id == berasId }.product.stock)

        val edited = repository.updateTransactionWithItems(
            transactionId = receipt.transaction.id,
            newLines = listOf(
                CheckoutLineInput(beras.product, beras.defaultUnit, quantity = 1),
                CheckoutLineInput(teh.product, teh.units[1], quantity = 1)
            ),
            discountAmount = 5000L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 100000L,
            customerId = null,
            customerName = "Pak Budi",
            notes = "Tambahan Teh",
            actorRole = UserRole.ADMIN
        )!!

        assertEquals(89000L, edited.subtotalAfterCheck())
        assertEquals(84000L, edited.transaction.totalAmount)
        assertEquals(2, edited.items.size)

        // Admin adds past transaction on a historical timestamp
        val pastMillis = System.currentTimeMillis() - 86_400_000L * 3
        val pastTx = repository.addPastTransaction(
            lines = listOf(CheckoutLineInput(teh.product, teh.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.QRIS,
            cashReceived = 10000L,
            customerId = null,
            customerName = "Pelanggan Lampau",
            notes = "Input manual",
            createdAt = pastMillis,
            actorRole = UserRole.ADMIN
        )
        assertEquals(pastMillis, pastTx.transaction.createdAt)
        assertEquals(24, repository.activeProductsWithUnits.first().first { it.product.id == tehId }.product.stock)

        repository.deleteTransaction(receipt.transaction.id, UserRole.ADMIN)
        val afterDeleteCatalog = repository.activeProductsWithUnits.first()
        assertEquals(20, afterDeleteCatalog.first { it.product.id == berasId }.product.stock)
        assertEquals(28, afterDeleteCatalog.first { it.product.id == tehId }.product.stock)

        val notifications = repository.adminNotifications.first()
        assertTrue(notifications.any { it.eventType == AdminNotificationTypes.EDIT_TRANSACTION })
        assertTrue(notifications.any { it.eventType == AdminNotificationTypes.ADD_PAST_TRANSACTION })
        assertTrue(notifications.any { it.eventType == AdminNotificationTypes.DELETE_TRANSACTION })
    }

    @Test
    fun `kasbon checkout creates Belum Bayar transaction updates customer balance and can be paid off`() = runTest {
        val custId = repository.saveCustomer(
            existingId = null,
            name = "Ibu Tini",
            phone = "08123456789",
            address = "Jl. Merpati 5",
            kasbonBalance = 10000L,
            notes = "Langganan"
        )
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Minyak Goreng 1L",
            sku = "SMB-77",
            category = "Sembako",
            stock = 20,
            minStock = 3,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Pouch", 18000L, conversionFactor = 1))
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals(1, prod.defaultUnit.conversionFactor)

        val kasbonReceipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.KASBON,
            cashReceived = 0L,
            customerId = custId,
            customerName = "Ibu Tini",
            notes = "Bayar gajian"
        )

        assertEquals(TransactionStatus.UNPAID, kasbonReceipt.transaction.status)
        assertEquals("Belum Bayar", TransactionStatus.labelOf(kasbonReceipt.transaction.status))
        assertEquals(36000L, kasbonReceipt.transaction.totalAmount)
        // Customer initial 10,000 + 36,000 = 46,000
        val customerAfterCheckout = repository.customers.first().first { it.id == custId }
        assertEquals(46000L, customerAfterCheckout.kasbonBalance)

        repository.markTransactionKasbonPaid(kasbonReceipt.transaction.id)
        val settledTx = repository.transactionsWithItems.first().first { it.transaction.id == kasbonReceipt.transaction.id }
        assertEquals(TransactionStatus.COMPLETED, settledTx.transaction.status)
        val customerAfterPay = repository.customers.first().first { it.id == custId }
        assertEquals(10000L, customerAfterPay.kasbonBalance)

        // Pay off remaining 10,000 on customer record directly
        repository.payCustomerKasbon(custId, 10000L)
        assertEquals(0L, repository.customers.first().first { it.id == custId }.kasbonBalance)
    }

    @Test
    fun `expenses and admin restock purchases update stock accurately and kasir excludes laporan`() = runTest {
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Mie Instan Goreng",
            sku = "MIE-01",
            category = "Sembako",
            stock = 10,
            minStock = 5,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(
                ProductUnitInput("Bungkus", 3500L, conversionFactor = 1),
                ProductUnitInput("Dus", 130000L, conversionFactor = 40)
            )
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }

        repository.createPurchase(
            supplierName = "Agen Sumber Rezeki",
            createdAt = System.currentTimeMillis(),
            notes = "Restock bulanan",
            lines = listOf(
                PurchaseLineInput(
                    product = prod.product,
                    unitName = "Dus",
                    conversionFactor = 40,
                    unitCost = 115000L,
                    quantity = 2
                )
            )
        )
        // 10 + (2 * 40) = 90
        assertEquals(90, repository.activeProductsWithUnits.first().first { it.product.id == prodId }.product.stock)

        repository.saveExpense(
            existingId = null,
            title = "Token Listrik",
            category = "Listrik & Air",
            amount = 100000L,
            notes = "Juli",
            createdAt = System.currentTimeMillis(),
            actorRole = UserRole.KASIR
        )
        assertEquals(1, repository.expenses.first().size)

        val kasirTabs = AdimbaDestination.forRole(UserRole.KASIR)
        assertFalse(kasirTabs.contains(AdimbaDestination.LAPORAN))
        assertFalse(kasirTabs.contains(AdimbaDestination.PEMBELIAN))
        val adminTabs = AdimbaDestination.forRole(UserRole.ADMIN)
        assertTrue(adminTabs.contains(AdimbaDestination.LAPORAN))
        assertTrue(adminTabs.contains(AdimbaDestination.PEMBELIAN))
    }

    @Test
    fun `login persists across viewmodel saved state handle and theme plus swapped A6 A5 order work`() = runTest(testDispatcher) {
        val savedState = SavedStateHandle()
        val vm = PosViewModel(repository, savedState)
        assertFalse(vm.isLoggedIn.value)

        vm.login("kasir", "1234")
        advanceUntilIdle()
        assertTrue(vm.isLoggedIn.value)
        assertEquals(UserRole.KASIR.storageKey, repository.getStoreProfileSnapshot().activeRole)

        // Simulate recreation preserving SavedStateHandle (orientation change)
        val recreatedVm = PosViewModel(repository, savedState)
        assertTrue(recreatedVm.isLoggedIn.value)

        recreatedVm.logout()
        assertFalse(recreatedVm.isLoggedIn.value)

        repository.updateThemeMode(AppThemeMode.DARK.storageKey)
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromStorageKey(repository.storeProfile.first().themeMode))

        // Verify swapped paper order: A6 first, A5 second
        assertEquals(InvoicePaperSize.A6, InvoicePaperSize.entries[0])
        assertEquals(InvoicePaperSize.A5, InvoicePaperSize.entries[1])
        assertEquals(PrintAttributes.MediaSize.ISO_A6, InvoicePaperSize.A6.mediaSize)
        assertEquals(PrintAttributes.MediaSize.ISO_A5, InvoicePaperSize.A5.mediaSize)
    }

    @Test
    fun `category colors remain unique across different categories and inverted unit conversion normalizes properly`() = runTest {
        // Two different categories attempt to use color index 0 -> second gets a distinct color index
        repository.saveProductWithUnits(
            existingId = null,
            name = "Produk A",
            sku = "A-01",
            category = "Elektronik",
            stock = 10,
            minStock = 2,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Unit", 100000L, 1))
        )
        repository.saveProductWithUnits(
            existingId = null,
            name = "Produk B",
            sku = "B-01",
            category = "Kosmetik",
            stock = 10,
            minStock = 2,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Pcs", 25000L, 1))
        )

        val colors = repository.categoryColors.first()
        assertEquals(0, colors["elektronik"])
        val kosmetikColor = colors["kosmetik"]!!
        assertTrue(kosmetikColor != 0)

        // Inverted conversion relative to Default unit (Dus): 1 Dus = 24 Pcs
        val normalizedSimple = UnitConversionHelper.resolveConversionsRelativeToDefault(
            listOf(
                UnitConversionDraft(value = 1, referenceIndex = -1, isInverted = false), // Dus (Default)
                UnitConversionDraft(value = 24, referenceIndex = 0, isInverted = true)   // Pcs: 1 Dus = 24 Pcs
            )
        )
        assertEquals(24, normalizedSimple.stockScale)
        assertEquals(listOf(24, 1), normalizedSimple.unitFactors)

        // Chained inverted conversion relative to Default unit: Dus (1), Pack (1 Dus = 4 Pack), Pcs (1 Pack = 6 Pcs)
        val normalizedChain = UnitConversionHelper.resolveConversionsRelativeToDefault(
            listOf(
                UnitConversionDraft(value = 1, referenceIndex = -1, isInverted = false),
                UnitConversionDraft(value = 4, referenceIndex = 0, isInverted = true),
                UnitConversionDraft(value = 6, referenceIndex = 1, isInverted = true)
            )
        )
        assertEquals(24, normalizedChain.stockScale)
        assertEquals(listOf(24, 6, 1), normalizedChain.unitFactors)
    }

    @Test
    fun `default unit acts as base stock across fractional sub-unit sales quick adjust and excel round-trip`() = runTest {
        val conv = UnitConversionHelper.resolveConversionsRelativeToDefault(
            listOf(
                UnitConversionDraft(value = 1, referenceIndex = -1, isInverted = false), // Dus (Default)
                UnitConversionDraft(value = 4, referenceIndex = 0, isInverted = true),   // Pack (1 Dus = 4 Pack)
                UnitConversionDraft(value = 6, referenceIndex = 1, isInverted = true)    // Pcs (1 Pack = 6 Pcs)
            )
        )
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Wafer Cokelat Kemasan",
            sku = "SNK-99",
            category = "Snack",
            stock = 10 * conv.stockScale,
            minStock = 2 * conv.stockScale,
            imagePath = "",
            colorTagIndex = 1,
            units = listOf(
                ProductUnitInput("Dus", 120000L, conv.unitFactors[0]),
                ProductUnitInput("Pack", 32000L, conv.unitFactors[1]),
                ProductUnitInput("Pcs", 6000L, conv.unitFactors[2])
            ),
            stockScale = conv.stockScale
        )

        var prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals(24, prod.product.stockScale)
        assertEquals(24, prod.defaultUnit.conversionFactor)
        assertEquals("10", CurrencyFormatter.formatStockAmount(prod.product.stock, prod.product.stockScale))

        // Quick +1 adjusts by 1 Satuan Default (1 Dus = 24 sub-units) -> 11 Dus
        repository.adjustProductStock(prodId, +1)
        prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals(264, prod.product.stock)
        assertEquals("11", CurrencyFormatter.formatStockAmount(prod.product.stock, prod.product.stockScale))

        // Sell 12 Pcs -> remaining stock = 252 = 10,5 Dus
        val pcsUnit = prod.units[2]
        repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, pcsUnit, quantity = 12)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 100000L,
            customerName = "Umum",
            notes = ""
        )
        prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals(252, prod.product.stock)
        assertEquals("10,5", CurrencyFormatter.formatStockAmount(prod.product.stock, prod.product.stockScale))
        assertEquals("1 Dus = 4 Pack", CurrencyFormatter.formatUnitRelation(prod.units[1].conversionFactor, prod.defaultUnit.conversionFactor, "Pack", "Dus"))

        // Excel export/import preserves default-unit stock cleanly
        val exported = ByteArrayOutputStream().use { out ->
            ProductExcelHelper.exportProductsToXlsx(listOf(prod), repository.categoryColors.first(), out)
            out.toByteArray()
        }
        val imported = ProductExcelHelper.importProductsFromXlsx(ByteArrayInputStream(exported))
        assertEquals(1, imported.size)
        assertEquals(252, imported.first().stock)
        assertEquals(24, imported.first().stockScale)
    }

    @Test
    fun `receipt displays clean payment method value only and purchase persists invoice image path`() = runTest {
        assertEquals("Tunai", PaymentMethods.displayLabel(PaymentMethods.TUNAI))
        assertEquals("QRIS", PaymentMethods.displayLabel(PaymentMethods.QRIS))
        assertEquals("e-Wallet", PaymentMethods.displayLabel(PaymentMethods.E_WALLET))
        assertEquals("Transfer", PaymentMethods.displayLabel(PaymentMethods.TRANSFER))
        assertEquals("Kasbon", PaymentMethods.displayLabel(PaymentMethods.KASBON))
        assertFalse(PaymentMethods.all.contains("DEBIT"))
        assertEquals(
            listOf(PaymentMethods.TUNAI, PaymentMethods.QRIS, PaymentMethods.E_WALLET, PaymentMethods.TRANSFER, PaymentMethods.KASBON),
            PaymentMethods.all
        )

        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Sabun Mandi Batang",
            sku = "SBN-01",
            category = "Toiletries",
            stock = 20,
            minStock = 4,
            imagePath = "",
            colorTagIndex = 7,
            units = listOf(ProductUnitInput("Batang", 5000L, 1))
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }

        val qrisReceipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 1)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.QRIS,
            cashReceived = 5000L,
            customerName = "Ibu Rina",
            notes = ""
        )
        val receiptText = CurrencyFormatter.buildPlainTextReceipt(qrisReceipt, StoreProfileEntity())
        assertTrue(receiptText.contains("Metode     : QRIS"))

        val tunaiReceipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 1)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 10000L,
            customerName = "Pak Joko",
            notes = ""
        )
        val tunaiText = CurrencyFormatter.buildPlainTextReceipt(tunaiReceipt, StoreProfileEntity())
        assertTrue(tunaiText.contains("Metode     : Tunai"))

        val fakeInvoicePath = "/data/user/0/com.example/files/purchase_invoices/inv_sample.jpg"
        val createdPurchase = repository.createPurchase(
            supplierName = "PT Distribusi Jaya",
            createdAt = System.currentTimeMillis(),
            notes = "Faktur terlampir",
            lines = listOf(
                PurchaseLineInput(
                    product = prod.product,
                    unitName = "Batang",
                    conversionFactor = 1,
                    unitCost = 4000L,
                    quantity = 10
                )
            ),
            invoiceImagePath = fakeInvoicePath
        )
        assertEquals(fakeInvoicePath, createdPurchase.purchase.invoiceImagePath)
        assertEquals(fakeInvoicePath, repository.purchasesWithItems.first().first().purchase.invoiceImagePath)
    }

    @Test
    fun `kasbon checkout status is Belum Bayar and customer kasbon picker opens edit with current timestamp`() = runTest {
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Kopi Susu Sachet",
            sku = "KPS-01",
            category = "Minuman",
            stock = 30,
            minStock = 5,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Sachet", 2500L, 1))
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        val custId = repository.saveCustomer(null, "Bapak Agus", "081111", "Jl. Merdeka", 0L, "")

        val oldTimestamp = System.currentTimeMillis() - 86_400_000L * 3
        val kasbonTx = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 4)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.KASBON,
            cashReceived = 0L,
            customerId = custId,
            customerName = "Bapak Agus",
            notes = "",
            createdAt = oldTimestamp
        )

        assertEquals(TransactionStatus.UNPAID, kasbonTx.transaction.status)
        assertEquals("Belum Bayar", TransactionStatus.labelOf(kasbonTx.transaction.status))
        val kasbonReceiptText = CurrencyFormatter.buildPlainTextReceipt(kasbonTx, StoreProfileEntity())
        assertFalse(kasbonReceiptText.contains("BELUM BAYAR"))
        assertTrue(kasbonReceiptText.contains("Kasir:"))

        val vm = PosViewModel(repository, SavedStateHandle())
        repository.updateActiveRole(UserRole.ADMIN)
        advanceUntilIdle()

        val beforeCall = System.currentTimeMillis()
        vm.openKasbonTransactionForEdit(kasbonTx)
        val afterCall = System.currentTimeMillis()

        assertEquals(kasbonTx.transaction.id, vm.editingTransaction.value?.transaction?.id)
        val overrideTs = vm.editingTransactionOverrideTimestamp.value
        assertNotNull(overrideTs)
        assertTrue(overrideTs!! >= beforeCall && overrideTs <= afterCall)
        assertTrue(overrideTs > oldTimestamp)
    }

    @Test
    fun `category management renames and deletes categories safely while updating products`() = runTest(testDispatcher) {
        repository.initializeDefaultsIfNeeded()
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Roti Tawar",
            sku = "RT-01",
            category = "Sarapan",
            stock = 15,
            minStock = 3,
            imagePath = "",
            colorTagIndex = 5,
            units = listOf(ProductUnitInput("Bungkus", 12000L, 1))
        )

        repository.saveCategory(oldName = "Sarapan", newName = "Roti & Kue", colorIndex = 6)
        val afterRename = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals("Roti & Kue", afterRename.product.category)
        assertTrue(repository.managedCategories.first().any { it.categoryName == "Roti & Kue" })
        assertFalse(repository.managedCategories.first().any { it.categoryName == "Sarapan" })

        repository.deleteCategory("Roti & Kue")
        val afterDelete = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals("Lainnya", afterDelete.product.category)
        assertFalse(repository.managedCategories.first().any { it.categoryName == "Roti & Kue" })
    }

    @Test
    fun `admin manages multi-kasir users, kasir checkout records cashierName, and SO role has restricted tabs`() = runTest(testDispatcher) {
        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("admin", "1234")
        advanceUntilIdle()
        assertTrue(vm.isLoggedIn.value)

        vm.addCashierUser(name = "Rina Sari", username = "rina", pin = "5566")
        advanceUntilIdle()
        val kasirList = repository.getAllCashierUsers()
        val rina = kasirList.firstOrNull { it.username == "rina" }
        assertNotNull(rina)
        assertEquals("Rina Sari", rina!!.name)

        vm.logout()
        vm.login("rina", "5566")
        advanceUntilIdle()
        assertTrue(vm.isLoggedIn.value)
        val profileAsRina = repository.getStoreProfileSnapshot()
        assertEquals(UserRole.KASIR.storageKey, profileAsRina.activeRole)
        assertEquals("Rina Sari", profileAsRina.activeUserName)

        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Biskuit Kaleng",
            sku = "BSK-01",
            category = "Snack",
            stock = 10,
            minStock = 2,
            imagePath = "",
            colorTagIndex = 1,
            units = listOf(ProductUnitInput("Kaleng", 45000L, 1))
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        val receipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 1)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 50000L,
            customerName = "Umum",
            notes = ""
        )
        assertEquals("Rina Sari", receipt.transaction.cashierName)
        val formattedText = CurrencyFormatter.buildPlainTextReceipt(
            receipt,
            profileAsRina.copy(storePhone = "08123456789")
        )
        assertTrue(formattedText.contains("Telp: 08123456789 | Kasir: Rina Sari"))

        // Switch back to Admin and delete cashier Rina
        vm.login("admin", "1234")
        advanceUntilIdle()
        vm.deleteCashierUser(rina)
        advanceUntilIdle()
        assertFalse(repository.getAllCashierUsers().any { it.username == "rina" })

        // Verify SO login and allowed destinations
        vm.logout()
        vm.login("so", "1234")
        advanceUntilIdle()
        assertTrue(vm.isLoggedIn.value)
        assertEquals(UserRole.SO.storageKey, repository.getStoreProfileSnapshot().activeRole)
        assertEquals(
            listOf(AdimbaDestination.PRODUK, AdimbaDestination.PEMBELIAN),
            AdimbaDestination.forRole(UserRole.SO)
        )
    }

    @Test
    fun `kasir cannot mutate products or delete customers but can copy voided transaction to cart`() = runTest(testDispatcher) {
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Teh Celup Box",
            sku = "TH-01",
            category = "Minuman",
            stock = 12,
            minStock = 3,
            imagePath = "",
            colorTagIndex = 2,
            units = listOf(ProductUnitInput("Box", 9000L, 1))
        )
        val custId = repository.saveCustomer(null, "Ibu Dewi", "08999", "Jl. Anggrek", 0L, "")
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        val customer = repository.customers.first().first { it.id == custId }

        val tx = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 3)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 30000L,
            customerId = custId,
            customerName = "Ibu Dewi",
            notes = ""
        )
        repository.voidTransaction(tx.transaction.id, UserRole.KASIR)
        val voidedTx = repository.transactionsWithItems.first().first { it.transaction.id == tx.transaction.id }

        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("kasir", "1234")
        advanceUntilIdle()

        // Ensure collectors are active
        assertEquals(1, vm.products.first { it.isNotEmpty() }.size)
        assertEquals(1, vm.customers.first { it.isNotEmpty() }.size)
        assertEquals(UserRole.KASIR.storageKey, vm.storeProfile.first { it.activeRole == UserRole.KASIR.storageKey }.activeRole)

        // Kasir guards for product & customer deletion
        vm.saveProductWithUnits(
            existingId = null,
            name = "Produk Gelap",
            sku = "PG-1",
            category = "Lainnya",
            purchasePrice = 500L,
            stock = 5,
            minStock = 1,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Pcs", 1000L, 1))
        )
        vm.archiveProduct(prod.product)
        vm.adjustStock(prod.product.id, 5)
        vm.deleteCustomer(customer)
        advanceUntilIdle()

        val afterGuards = repository.activeProductsWithUnits.first()
        assertEquals(1, afterGuards.size)
        assertEquals(12, afterGuards.first().product.stock)
        assertEquals(1, repository.customers.first().size)

        // Kasir copies voided transaction to cart
        var navigatedToKasir = false
        vm.copyVoidedTransactionToCart(voidedTx) { navigatedToKasir = true }
        advanceUntilIdle()

        assertTrue(navigatedToKasir)
        assertTrue(vm.openCartSignal.value > 0)
        assertEquals(3, vm.kasirState.value.cartQuantities.values.sum())
        assertEquals(custId, vm.kasirState.value.checkoutDraft.selectedCustomerId)

        // SO can record purchase restock
        vm.login("so", "1234")
        advanceUntilIdle()
        assertEquals(UserRole.SO.storageKey, vm.storeProfile.first { it.activeRole == UserRole.SO.storageKey }.activeRole)
        vm.createPurchase(
            supplierName = "Supplier SO",
            createdAt = System.currentTimeMillis(),
            notes = "Restock oleh SO",
            lines = listOf(
                PurchaseLineInput(
                    product = prod.product,
                    unitName = "Box",
                    conversionFactor = 1,
                    unitCost = 7000L,
                    quantity = 5
                )
            )
        )
        advanceUntilIdle()
        assertEquals(17, repository.activeProductsWithUnits.first().first { it.product.id == prodId }.product.stock)
    }

    @Test
    fun `dynamic invoice column widths adapt to widest Qty Harga Total on the page`() {
        val pageWidth = 420f
        val pageHeight = 595f

        val narrowItems = listOf(
            TransactionItemEntity(
                transactionId = 1L,
                productId = 1L,
                productName = "Permen",
                unitName = "Pcs",
                conversionFactor = 1,
                unitPrice = 500L,
                quantity = 2,
                lineTotal = 1000L
            )
        )
        val wideItems = listOf(
            TransactionItemEntity(
                transactionId = 2L,
                productId = 2L,
                productName = "Beras",
                unitName = "Karung",
                conversionFactor = 1,
                unitPrice = 12_500_000L,
                quantity = 10000,
                lineTotal = 125_000_000L
            )
        )

        val narrowMetrics = InvoiceLayoutMetrics.forPage(pageWidth, pageHeight, narrowItems)
        val wideMetrics = InvoiceLayoutMetrics.forPage(pageWidth, pageHeight, wideItems)

        assertTrue(wideMetrics.qtyColWidth > narrowMetrics.qtyColWidth)
        assertTrue(wideMetrics.priceColWidth > narrowMetrics.priceColWidth)
        assertTrue(wideMetrics.totalColWidth > narrowMetrics.totalColWidth)
        assertTrue(narrowMetrics.colNameWidth > wideMetrics.colNameWidth)
    }

    @Test
    fun `kasir copies any transaction without status restriction, role switch returns to login, and customer history receipt disables copy edit delete`() = runTest(testDispatcher) {
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Minyak Kemasan 2L",
            sku = "MYK-2L",
            category = "Sembako",
            stock = 30,
            minStock = 5,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Pouch", 34000L, 1))
        )
        val custId = repository.saveCustomer(null, "Pak Slamet", "08123", "Jl. Kenanga", 0L, "")
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }

        val completedTx = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 100000L,
            customerId = custId,
            customerName = "Pak Slamet",
            notes = ""
        )

        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("kasir", "1234")
        advanceUntilIdle()
        assertTrue(vm.isLoggedIn.value)
        assertEquals(1, vm.products.first { it.isNotEmpty() }.size)
        assertEquals(1, vm.customers.first { it.isNotEmpty() }.size)

        // Kasir can copy COMPLETED transaction (no VOIDED-only restriction)
        var navigatedToKasir = false
        vm.copyTransactionToCart(completedTx) { navigatedToKasir = true }
        advanceUntilIdle()
        assertTrue(navigatedToKasir)
        assertEquals(2, vm.kasirState.value.cartQuantities.values.sum())

        // Opening receipt from customer history disables Copy, Edit, and Delete
        vm.openCustomerHistoryReceipt(completedTx)
        assertEquals(completedTx.transaction.id, vm.activeReceipt.value?.transaction?.id)
        assertFalse(vm.receiptAllowCopyEditDelete.value)

        // Normal openReceipt re-enables copy/edit/delete permissions
        vm.openReceipt(completedTx)
        assertTrue(vm.receiptAllowCopyEditDelete.value)

        // Switching account/role always logs out back to Login screen
        vm.requestSwitchAccount(UserRole.ADMIN, "admin")
        assertFalse(vm.isLoggedIn.value)
        assertEquals(UserRole.ADMIN, vm.preferredLoginRole.value)
        assertEquals("admin", vm.preferredLoginUsername.value)

        vm.login("admin", "1234")
        advanceUntilIdle()
        assertTrue(vm.isLoggedIn.value)
        vm.switchRole(UserRole.SO)
        assertFalse(vm.isLoggedIn.value)
        assertEquals(UserRole.SO, vm.preferredLoginRole.value)
    }

    @Test
    fun `kasir tab is centered for admin and kasir, kasir only updates app theme, and qty column center is computed`() = runTest(testDispatcher) {
        val adminTabs = AdimbaDestination.forRole(UserRole.ADMIN)
        assertEquals(AdimbaDestination.KASIR, adminTabs[adminTabs.size / 2])
        val kasirTabs = AdimbaDestination.forRole(UserRole.KASIR)
        assertEquals(AdimbaDestination.KASIR, kasirTabs[kasirTabs.size / 2])

        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("kasir", "1234")
        advanceUntilIdle()
        val kasirProfile = vm.storeProfile.first { it.activeRole == UserRole.KASIR.storageKey }

        val initialName = kasirProfile.storeName
        vm.saveStoreProfile(kasirProfile.copy(storeName = "Toko Ilegal", storeAddress = "Jl. Salah"))
        advanceUntilIdle()
        assertEquals(initialName, repository.getStoreProfileSnapshot().storeName)

        vm.updateThemeMode(AppThemeMode.DARK.storageKey, AppThemeMode.DARK.label)
        advanceUntilIdle()
        assertEquals(AppThemeMode.DARK.storageKey, repository.getStoreProfileSnapshot().themeMode)

        val metrics = InvoiceLayoutMetrics.forPage(
            pageWidth = 420f,
            pageHeight = 595f,
            itemsOnPage = listOf(
                TransactionItemEntity(
                    transactionId = 1L,
                    productId = 1L,
                    productName = "Teh",
                    unitName = "Pcs",
                    conversionFactor = 1,
                    unitPrice = 3000L,
                    quantity = 5,
                    lineTotal = 15000L
                )
            )
        )
        assertTrue(metrics.colQtyCenterX > metrics.colNameWidth)
        assertTrue(metrics.colQtyCenterX < metrics.colPriceRightX)
    }

    @Test
    fun `purchasePrice computes COGS and profit analytics, quick stock commit updates lastModifiedAt, and Excel preserves Harga Beli`() = runTest(testDispatcher) {
        val conv = UnitConversionHelper.resolveConversionsRelativeToDefault(
            listOf(
                UnitConversionDraft(value = 1, referenceIndex = -1, isInverted = false), // Kotak (Default)
                UnitConversionDraft(value = 4, referenceIndex = 0, isInverted = false)   // Pack 4 (4 * Kotak)
            )
        )
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Susu UHT 250ml",
            sku = "SS-250",
            category = "Minuman",
            purchasePrice = 4000L, // Rp4.000 per Kotak
            stock = 50,
            minStock = 10,
            imagePath = "",
            colorTagIndex = 2,
            units = listOf(
                ProductUnitInput("Kotak", 6000L, conv.unitFactors[0]),
                ProductUnitInput("Pack 4", 22000L, conv.unitFactors[1])
            ),
            stockScale = conv.stockScale
        )
        val productBeforeCheckout = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        val initialModifiedAt = productBeforeCheckout.product.lastModifiedAt

        // Simulate time passing so we can verify commit vs checkout lastModifiedAt behavior
        Thread.sleep(5)
        // Sell 2 Kotak (revenue 12,000, COGS 8,000) + 1 Pack 4 (revenue 22,000, COGS 16,000)
        // Total Revenue = 34,000; Total COGS = 24,000; Gross Profit = 10,000
        val kotakUnit = productBeforeCheckout.units[0]
        val packUnit = productBeforeCheckout.units[1]
        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("admin", "1234")
        advanceUntilIdle()
        vm.selectReportPeriod(com.example.ui.ReportPeriod.ALL)

        repository.completeCheckout(
            lines = listOf(
                CheckoutLineInput(productBeforeCheckout.product, kotakUnit, 2),
                CheckoutLineInput(productBeforeCheckout.product, packUnit, 1)
            ),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 40000L,
            customerName = "Umum",
            notes = ""
        )
        repository.saveExpense(null, "Plastik", "Operasional", 3000L, "", System.currentTimeMillis(), UserRole.ADMIN)
        advanceUntilIdle()

        // Checkout must NOT alter lastModifiedAt
        val afterCheckout = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals(initialModifiedAt, afterCheckout.product.lastModifiedAt)

        val analyticsSnapshot = vm.analytics.first { it.completedCount == 1 && it.totalExpenses == 3000L }
        assertEquals(34000L, analyticsSnapshot.totalRevenue)
        assertEquals(24000L, analyticsSnapshot.totalCogs)
        assertEquals(10000L, analyticsSnapshot.grossProfit)
        assertEquals(7000L, analyticsSnapshot.netProfit)

        Thread.sleep(5)
        // Quick stock commit MUST update stock and lastModifiedAt
        vm.commitQuickStockChanges(mapOf(prodId to +5))
        advanceUntilIdle()
        val afterCommit = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        assertEquals(afterCheckout.product.stock + 5, afterCommit.product.stock)
        assertTrue(afterCommit.product.lastModifiedAt > initialModifiedAt)

        // Excel export/import round-trips purchasePrice (Harga Beli)
        val exported = ByteArrayOutputStream().use { out ->
            ProductExcelHelper.exportProductsToXlsx(listOf(afterCommit), repository.categoryColors.first(), out)
            out.toByteArray()
        }
        val imported = ProductExcelHelper.importProductsFromXlsx(ByteArrayInputStream(exported))
        assertEquals(1, imported.size)
        assertEquals(4000L, imported.first().purchasePrice)
    }

    @Test
    fun `e-Wallet payment method and Dapur expense category right of Gaji work properly`() = runTest(testDispatcher) {
        val categories = com.example.data.local.entity.ExpenseCategories.all
        val gajiIdx = categories.indexOf("Gaji")
        val dapurIdx = categories.indexOf("Dapur")
        assertTrue(gajiIdx >= 0)
        assertEquals(gajiIdx + 1, dapurIdx)

        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Kopi Hitam",
            sku = "KP-01",
            category = "Minuman",
            purchasePrice = 1500L,
            stock = 20,
            minStock = 2,
            imagePath = "",
            colorTagIndex = 2,
            units = listOf(ProductUnitInput("Sachet", 2500L, 1))
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        val receipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.E_WALLET,
            cashReceived = 0L,
            customerName = "Umum",
            notes = ""
        )
        assertEquals(PaymentMethods.E_WALLET, receipt.transaction.paymentMethod)
        val plainReceipt = CurrencyFormatter.buildPlainTextReceipt(receipt, StoreProfileEntity())
        assertTrue(plainReceipt.contains("Metode     : e-Wallet"))

        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("admin", "1234")
        advanceUntilIdle()
        vm.selectReportPeriod(com.example.ui.ReportPeriod.ALL)
        val analyticsSnapshot = vm.analytics.first { it.completedCount == 1 }
        assertEquals(5000L, analyticsSnapshot.paymentBreakdown[PaymentMethods.E_WALLET])
    }

    @Test
    fun `payment notes persist for transaction detail view and are excluded from receipt text`() = runTest(testDispatcher) {
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Gula Pasir 1Kg",
            sku = "GL-01",
            category = "Sembako",
            purchasePrice = 14000L,
            stock = 25,
            minStock = 3,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Bungkus", 17000L, 1))
        )
        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("admin", "1234")
        advanceUntilIdle()
        val prod = vm.products.first { it.isNotEmpty() }.first { it.product.id == prodId }
        backgroundScope.launch { vm.cartItems.collect {} }

        vm.addToCart(prod, prod.defaultUnit)
        vm.cartItems.first { it.isNotEmpty() }
        vm.updateCheckoutDraft {
            it.copy(
                paymentMethod = PaymentMethods.QRIS,
                notes = "Titip diambil sore jam 5"
            )
        }
        var checkedOut = false
        vm.completeCheckout { checkedOut = true }
        advanceUntilIdle()

        assertTrue(checkedOut)
        assertTrue(vm.receiptOpenedFromCheckout.value)
        val activeAfterCheckout = vm.activeReceipt.value
        assertNotNull(activeAfterCheckout)
        assertEquals("Titip diambil sore jam 5", activeAfterCheckout!!.transaction.notes)

        // Draft notes reset after checkout
        assertEquals("", vm.kasirState.value.checkoutDraft.notes)

        // Plain-text receipt / struk must NOT include notes
        val plainReceipt = CurrencyFormatter.buildPlainTextReceipt(activeAfterCheckout, StoreProfileEntity())
        assertFalse(plainReceipt.contains("Titip diambil sore jam 5"))
        assertFalse(plainReceipt.contains("Catatan"))

        // Opening from transaction history sets detail mode (fromCheckout = false) with notes intact
        vm.openReceipt(activeAfterCheckout)
        assertFalse(vm.receiptOpenedFromCheckout.value)
        assertEquals("Titip diambil sore jam 5", vm.activeReceipt.value?.transaction?.notes)
    }

    @Test
    fun `tanpa persenan 9 percent rounds down to 5000 when base lte 1000000 and 10000 when base gt 1000000`() = runTest(testDispatcher) {
        // Explicit user examples for baseTotal <= 1,000,000 (round down to 5,000 / 10,000)
        assertEquals(80_000L, DiscountCalculator.roundDownTanpaPersenanDiscount(82_300L, 914_445L))
        assertEquals(45_000L, DiscountCalculator.roundDownTanpaPersenanDiscount(48_730L, 541_445L))
        // Verify full calculation for baseTotal <= 1,000,000
        // 550,000 * 9% = 49,500 -> floor 5,000 = 45,000 -> final = 505,000
        assertEquals(49_500L, DiscountCalculator.computeTanpaPersenanRawDiscount(550_000L))
        assertEquals(45_000L, DiscountCalculator.calculateTanpaPersenanDiscount(550_000L))
        assertEquals(505_000L, DiscountCalculator.computeTanpaPersenanFinalTotal(550_000L))
        // Boundary baseTotal == 1,000,000 -> 90,000
        assertEquals(90_000L, DiscountCalculator.calculateTanpaPersenanDiscount(1_000_000L))
        assertEquals(910_000L, DiscountCalculator.computeTanpaPersenanFinalTotal(1_000_000L))

        // Explicit user examples for baseTotal > 1,000,000 (round down to 10,000)
        assertEquals(90_000L, DiscountCalculator.roundDownTanpaPersenanDiscount(92_300L, 1_025_556L))
        assertEquals(430_000L, DiscountCalculator.roundDownTanpaPersenanDiscount(439_730L, 4_885_889L))
        // Verify full calculation for baseTotal > 1,000,000
        // 1,500,000 * 9% = 135,000 -> floor 10,000 = 130,000 -> final = 1,370,000
        assertEquals(135_000L, DiscountCalculator.computeTanpaPersenanRawDiscount(1_500_000L))
        assertEquals(130_000L, DiscountCalculator.calculateTanpaPersenanDiscount(1_500_000L))
        assertEquals(1_370_000L, DiscountCalculator.computeTanpaPersenanFinalTotal(1_500_000L))

        // Checkout integration via PosViewModel
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Beras Grosir 25Kg",
            sku = "BR-25",
            category = "Sembako",
            purchasePrice = 300_000L,
            stock = 20,
            minStock = 2,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Karung", 375_000L, 1))
        )
        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("admin", "1234")
        advanceUntilIdle()
        val prod = vm.products.first { it.isNotEmpty() }.first { it.product.id == prodId }
        backgroundScope.launch { vm.cartItems.collect {} }

        // 4 x 375,000 = 1,500,000 (> 1,000,000) -> 9% = 135,000 -> rounded 130,000 -> final 1,370,000
        repeat(4) { vm.addToCart(prod, prod.defaultUnit) }
        vm.cartItems.first { it.firstOrNull()?.quantity == 4 }
        vm.updateCheckoutDraft {
            it.copy(
                discountText = "5000", // ignored while Tanpa Persenan is active
                isTanpaPersenan = true,
                paymentMethod = PaymentMethods.TRANSFER
            )
        }
        var ok = false
        vm.completeCheckout { ok = true }
        advanceUntilIdle()

        assertTrue(ok)
        val tx = vm.activeReceipt.value?.transaction
        assertNotNull(tx)
        assertEquals(1_500_000L, tx!!.subtotal)
        assertEquals(130_000L, tx.discountAmount)
        assertEquals(1_370_000L, tx.totalAmount)
    }

    @Test
    fun `A6 receipt uses exact requested font sizes and omits cashReceived changeAmount and void status`() = runTest {
        // A6 PDF width is ~298 pt (< 360f)
        val a6Metrics = InvoiceLayoutMetrics.forPage(pageWidth = 298f, pageHeight = 420f)
        assertEquals(12f, a6Metrics.storeNameSize, 0.01f)
        assertEquals(10.5f, a6Metrics.invoiceBadgeSize, 0.01f)
        assertEquals(10f, a6Metrics.tableHeaderTextSize, 0.01f)
        assertEquals(10f, a6Metrics.tableBodySize, 0.01f)
        assertEquals(8f, a6Metrics.metaTextSize, 0.01f)
        assertEquals(7f, a6Metrics.footerPageInfoSize, 0.01f)
        assertEquals(12f, a6Metrics.totalHeroSize, 0.01f)

        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Teh Botol",
            sku = "TB-01",
            category = "Minuman",
            purchasePrice = 3000L,
            stock = 20,
            minStock = 2,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Botol", 5000L, 1))
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        val cashReceipt = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 50000L,
            customerName = "Umum",
            notes = ""
        )
        val cashText = CurrencyFormatter.buildPlainTextReceipt(cashReceipt, StoreProfileEntity())
        assertFalse(cashText.contains("Tunai      :"))
        assertFalse(cashText.contains("Tunai Diterima"))
        assertFalse(cashText.contains("Kembalian"))

        repository.voidTransaction(cashReceipt.transaction.id, UserRole.ADMIN)
        val voidedTx = repository.transactionsWithItems.first().first { it.transaction.id == cashReceipt.transaction.id }
        val voidedText = CurrencyFormatter.buildPlainTextReceipt(voidedTx, StoreProfileEntity())
        assertFalse(voidedText.contains("STATUS"))
        assertFalse(voidedText.contains("DIBATALKAN"))
    }

    @Test
    fun `kasir has same edit and delete capabilities as admin on customer kasbon transactions while non-kasbon stays admin-only`() = runTest(testDispatcher) {
        val prodId = repository.saveProductWithUnits(
            existingId = null,
            name = "Minyak Goreng 1L",
            sku = "MG-01",
            category = "Sembako",
            purchasePrice = 15000L,
            stock = 30,
            minStock = 3,
            imagePath = "",
            colorTagIndex = 0,
            units = listOf(ProductUnitInput("Pouch", 18000L, 1))
        )
        val prod = repository.activeProductsWithUnits.first().first { it.product.id == prodId }
        val custId = repository.saveCustomer(null, "Ibu Siti", "08555", "Jl. Melati", 0L, "")

        val kasbonTx1 = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.KASBON,
            cashReceived = 0L,
            customerId = custId,
            customerName = "Ibu Siti",
            notes = "Ambil dulu"
        )
        val kasbonTx2 = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 1)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.KASBON,
            cashReceived = 0L,
            customerId = custId,
            customerName = "Ibu Siti",
            notes = "Kasbon kedua"
        )
        val tunaiTx = repository.completeCheckout(
            lines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 1)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 20000L,
            customerName = "Umum",
            notes = ""
        )
        // Initial stock = 30 - 2 - 1 - 1 = 26; customer kasbon = 36,000 + 18,000 = 54,000
        assertTrue(kasbonTx1.transaction.isCustomerKasbon())
        assertFalse(tunaiTx.transaction.isCustomerKasbon())

        val vm = PosViewModel(repository, SavedStateHandle())
        vm.login("kasir", "1234")
        advanceUntilIdle()
        // Wait for storeProfile Flow inside PosViewModel to settle as KASIR
        assertEquals(
            UserRole.KASIR.storageKey,
            vm.storeProfile.first { it.activeRole == UserRole.KASIR.storageKey }.activeRole
        )

        // 1. Kasir opens Kasbon transaction via openKasbonTransactionForEdit -> opens editor with updated timestamp
        vm.openKasbonTransactionForEdit(kasbonTx1)
        assertEquals(kasbonTx1.transaction.id, vm.editingTransaction.value?.transaction?.id)
        assertNotNull(vm.editingTransactionOverrideTimestamp.value)

        // 2. Kasir saves edit (e.g. settles Kasbon to Tunai)
        val updatedTs = System.currentTimeMillis()
        vm.saveEditedTransaction(
            transactionId = kasbonTx1.transaction.id,
            newLines = listOf(CheckoutLineInput(prod.product, prod.defaultUnit, quantity = 2)),
            discountAmount = 0L,
            paymentMethod = PaymentMethods.TUNAI,
            cashReceived = 40000L,
            customerId = custId,
            customerName = "Ibu Siti",
            notes = "Dilunasi di kasir",
            newCreatedAt = updatedTs
        )
        advanceUntilIdle()
        val settled = repository.transactionsWithItems.first().first { it.transaction.id == kasbonTx1.transaction.id }
        assertEquals(TransactionStatus.COMPLETED, settled.transaction.status)
        assertEquals(PaymentMethods.TUNAI, settled.transaction.paymentMethod)
        assertEquals(18000L, repository.customers.first().first { it.id == custId }.kasbonBalance)

        // 3. Kasir can startEditTransaction and deleteTransaction on remaining Kasbon transaction
        vm.startEditTransaction(kasbonTx2)
        assertEquals(kasbonTx2.transaction.id, vm.editingTransaction.value?.transaction?.id)
        vm.dismissTransactionEditor()

        vm.deleteTransaction(kasbonTx2.transaction.id)
        advanceUntilIdle()
        assertFalse(repository.transactionsWithItems.first().any { it.transaction.id == kasbonTx2.transaction.id })
        assertEquals(0L, repository.customers.first().first { it.id == custId }.kasbonBalance)
        assertEquals(27, repository.activeProductsWithUnits.first().first { it.product.id == prodId }.product.stock)

        // 4. Non-Kasbon (TUNAI) remains Admin-only for Kasir
        vm.startEditTransaction(tunaiTx)
        assertEquals(null, vm.editingTransaction.value)
        vm.deleteTransaction(tunaiTx.transaction.id)
        advanceUntilIdle()
        assertTrue(repository.transactionsWithItems.first().any { it.transaction.id == tunaiTx.transaction.id })
    }

    private fun com.example.data.local.entity.TransactionWithItems.subtotalAfterCheck(): Long =
        items.sumOf { it.lineTotal }
}
