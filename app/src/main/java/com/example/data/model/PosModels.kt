package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class UserRole(val label: String, val tagline: String) {
    ADMIN("Admin", "Akses penuh: Produk, Pembelian, Kasir, Riwayat & Laporan"),
    KASIR("Kasir", "Kasir, Pelanggan, Pengeluaran, Riwayat & Lihat Produk"),
    SO("SO / Gudang", "Stock Opname, Manajemen Produk & Pembelian Barang");

    companion object {
        fun fromName(value: String?): UserRole =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: ADMIN
    }
}

enum class AppThemeMode(val label: String) {
    SYSTEM("Sesuai Sistem"),
    LIGHT("Terang"),
    DARK("Gelap");

    companion object {
        fun fromName(value: String?): AppThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class PaymentMethod(val displayLabel: String) {
    TUNAI("Tunai"),
    QRIS("QRIS"),
    EWALLET("e-Wallet"),
    TRANSFER("Transfer Bank"),
    KASBON("Kasbon (Hutang)");

    companion object {
        val ALL: List<PaymentMethod> = entries.toList()
        val NON_KASBON: List<PaymentMethod> = listOf(TUNAI, QRIS, EWALLET, TRANSFER)

        fun fromName(value: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: TUNAI

        fun displayLabelFor(method: String): String =
            entries.firstOrNull { it.name.equals(method, ignoreCase = true) }?.displayLabel ?: method
    }
}

enum class TransactionStatus {
    COMPLETED,
    VOIDED,
    UNPAID;

    companion object {
        fun fromName(value: String?): TransactionStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: COMPLETED
    }
}

enum class ReportPeriod(val label: String) {
    TODAY("Hari Ini"),
    SEVEN_DAYS("7 Hari"),
    THIRTY_DAYS("30 Hari"),
    ALL("Semua"),
}

enum class CheckoutStep {
    CART,
    PAYMENT,
}

enum class InvoicePaperSize {
    A6,
    A5,
}

@Serializable
enum class AdimbaDestination(val label: String) {
    PELANGGAN("Pelanggan"),
    PRODUK("Produk"),
    RIWAYAT("Riwayat"),
    KASIR("Kasir"),
    PENGELUARAN("Pengeluaran"),
    PEMBELIAN("Pembelian"),
    LAPORAN("Laporan"),
}

fun destinationsForRole(role: UserRole): List<AdimbaDestination> = when (role) {
    UserRole.ADMIN -> listOf(
        AdimbaDestination.PELANGGAN,
        AdimbaDestination.PRODUK,
        AdimbaDestination.RIWAYAT,
        AdimbaDestination.KASIR,
        AdimbaDestination.PENGELUARAN,
        AdimbaDestination.PEMBELIAN,
        AdimbaDestination.LAPORAN,
    )
    UserRole.KASIR -> listOf(
        AdimbaDestination.PRODUK,
        AdimbaDestination.RIWAYAT,
        AdimbaDestination.KASIR,
        AdimbaDestination.PELANGGAN,
        AdimbaDestination.PENGELUARAN,
    )
    UserRole.SO -> listOf(
        AdimbaDestination.PRODUK,
        AdimbaDestination.PEMBELIAN,
    )
}

val EXPENSE_CATEGORIES = listOf(
    "Operasional",
    "Listrik & Air",
    "Perlengkapan",
    "Transportasi",
    "Gaji",
    "Dapur",
    "Lainnya",
)

// Room Entities

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sku: String,
    val category: String,
    val price: Long,
    val purchasePrice: Long,
    val stock: Int,
    val stockScale: Int,
    val minStock: Int,
    val colorTagIndex: Int,
    val imagePath: String,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "product_units")
data class ProductUnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val unitName: String,
    val price: Long,
    val purchasePrice: Long,
    val conversionFactor: Int,
)

@Entity(tableName = "category_colors")
data class CategoryColorEntity(
    @PrimaryKey val categoryName: String,
    val colorIndex: Int,
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val address: String,
    val kasbonBalance: Long,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptNumber: String,
    val subtotal: Long,
    val discountAmount: Long,
    val totalAmount: Long,
    val paymentMethod: String,
    val amountReceived: Long,
    val changeAmount: Long,
    val customerId: Long?,
    val customerName: String,
    val notes: String,
    val cashierName: String,
    val status: String,
    val createdAt: Long,
)

@Entity(tableName = "transaction_items")
data class TransactionItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val productId: Long,
    val productName: String,
    val unitName: String,
    val conversionFactor: Int,
    val unitPrice: Long,
    val unitPurchasePrice: Long,
    val quantity: Int,
    val lineTotal: Long,
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val amount: Long,
    val notes: String,
    val createdAt: Long,
    val actorRole: String,
)

@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseNumber: String,
    val supplierName: String,
    val totalAmount: Long,
    val notes: String,
    val invoiceImagePath: String,
    val createdAt: Long,
    val actorRole: String,
)

@Entity(tableName = "purchase_items")
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val productId: Long,
    val productName: String,
    val unitName: String,
    val conversionFactor: Int,
    val unitCost: Long,
    val quantity: Int,
    val lineTotal: Long,
)

@Entity(tableName = "store_profile")
data class StoreProfileEntity(
    @PrimaryKey val id: Int = 1,
    val storeName: String = "ADIMBA Retail",
    val storeAddress: String = "Jl. Merdeka No. 12, Indonesia",
    val storePhone: String = "0812-0000-0000",
    val receiptFooter: String = "Terima kasih telah berbelanja!",
    val receiptPrefix: String = "ADM",
    val themeMode: String = AppThemeMode.SYSTEM.name,
    val activeRole: String = UserRole.ADMIN.name,
    val activeUserName: String = "Admin",
    val adminPin: String = "1234",
    val kasirPin: String = "1234",
    val soPin: String = "1234",
    val adminUsername: String = "admin",
    val kasirUsername: String = "kasir",
    val soUsername: String = "so",
    val isLoggedIn: Boolean = false,
    val defaultStarterSeeded: Boolean = true,
)

@Entity(tableName = "cashier_users")
data class CashierUserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val username: String,
    val pin: String,
    val createdAt: Long,
)

@Entity(tableName = "admin_notifications")
data class AdminNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val actorRole: String,
    val eventType: String,
    val createdAt: Long,
    val isRead: Boolean = false,
)

// Domain / UI Composite Models

data class ProductWithUnits(
    val product: ProductEntity,
    val units: List<ProductUnitEntity>,
)

data class TransactionWithItems(
    val transaction: TransactionEntity,
    val items: List<TransactionItemEntity>,
)

data class PurchaseWithItems(
    val purchase: PurchaseEntity,
    val items: List<PurchaseItemEntity>,
)

data class CartItem(
    val product: ProductEntity,
    val selectedUnit: ProductUnitEntity,
    val quantity: Int,
    val availableUnits: List<ProductUnitEntity>,
    val stockScale: Int,
)

data class ProductUnitInput(
    val unitName: String,
    val price: Long,
    val purchasePrice: Long,
    val conversionFactor: Int,
)

data class EditableTxLineInput(
    val productId: Long,
    val productName: String,
    val unitName: String,
    val conversionFactor: Int,
    val unitPrice: Long,
    val quantity: Int,
)

data class PurchaseLineInput(
    val product: ProductEntity,
    val unitName: String,
    val conversionFactor: Int,
    val unitCost: Long,
    val quantity: Int,
)

data class ImportedProductRow(
    val sku: String,
    val name: String,
    val category: String,
    val categoryColorIndex: Int,
    val purchasePrice: Long,
    val stock: Int,
    val stockScale: Int,
    val minStock: Int,
    val units: List<ProductUnitInput>,
)

data class UnitConversionDraft(
    val value: Int,
    val referenceIndex: Int,
    val isInverted: Boolean,
)

data class NormalizedConversionResult(
    val stockScale: Int,
    val unitFactors: List<Int>,
)

data class TopSellingProduct(
    val productName: String,
    val quantitySold: Int,
    val revenue: Long,
)

data class SalesAnalytics(
    val period: ReportPeriod,
    val totalRevenue: Long,
    val totalCogs: Long,
    val grossProfit: Long,
    val netProfit: Long,
    val completedCount: Int,
    val voidedCount: Int,
    val unpaidKasbonCount: Int,
    val unpaidKasbonTotal: Long,
    val totalExpenses: Long,
    val totalPurchases: Long,
    val totalItemsSold: Int,
    val averageBasket: Long,
    val paymentBreakdown: Map<PaymentMethod, Long>,
    val topProducts: List<TopSellingProduct>,
)

sealed interface LoginResult {
    data class Success(val role: UserRole, val userName: String) : LoginResult
    data class Error(val message: String) : LoginResult
}

data class PendingAccountSwitch(
    val role: UserRole,
    val targetUsername: String?,
)
