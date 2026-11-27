package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AdminNotificationDao
import com.example.data.local.dao.CashierUserDao
import com.example.data.local.dao.CategoryColorDao
import com.example.data.local.dao.CustomerDao
import com.example.data.local.dao.ExpenseDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.PurchaseDao
import com.example.data.local.dao.StoreProfileDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entity.AdminNotificationEntity
import com.example.data.local.entity.CashierUserEntity
import com.example.data.local.entity.CategoryColorEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.StoreProfileEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionItemEntity

@Database(
    entities = [
        ProductEntity::class,
        ProductUnitEntity::class,
        CategoryColorEntity::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        StoreProfileEntity::class,
        AdminNotificationEntity::class,
        CustomerEntity::class,
        ExpenseEntity::class,
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        CashierUserEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class AdimbaDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun categoryColorDao(): CategoryColorDao
    abstract fun transactionDao(): TransactionDao
    abstract fun storeProfileDao(): StoreProfileDao
    abstract fun adminNotificationDao(): AdminNotificationDao
    abstract fun customerDao(): CustomerDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun cashierUserDao(): CashierUserDao

    companion object {
        @Volatile
        private var INSTANCE: AdimbaDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN themeMode TEXT NOT NULL DEFAULT 'SYSTEM'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS product_units (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        productId INTEGER NOT NULL,
                        unitName TEXT NOT NULL,
                        price INTEGER NOT NULL,
                        conversionFactor INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        FOREIGN KEY(productId) REFERENCES products(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_product_units_productId ON product_units(productId)"
                )
                db.execSQL(
                    """
                    INSERT INTO product_units (productId, unitName, price, conversionFactor, sortOrder)
                    SELECT id, 'Pcs', price, 1, 0 FROM products
                    """.trimIndent()
                )
                db.execSQL(
                    "ALTER TABLE transaction_items ADD COLUMN unitName TEXT NOT NULL DEFAULT 'Pcs'"
                )
                db.execSQL(
                    "ALTER TABLE transaction_items ADD COLUMN conversionFactor INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN minStock INTEGER NOT NULL DEFAULT 5"
                )
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN imagePath TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN activeRole TEXT NOT NULL DEFAULT 'ADMIN'"
                )
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN adminPin TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS category_colors (
                        categoryName TEXT NOT NULL PRIMARY KEY,
                        colorIndex INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO category_colors (categoryName, colorIndex)
                    SELECT category, MAX(colorTagIndex) FROM products GROUP BY category
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS admin_notifications (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        message TEXT NOT NULL,
                        receiptNumber TEXT NOT NULL,
                        actorRole TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        isRead INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN adminUsername TEXT NOT NULL DEFAULT 'admin'"
                )
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN kasirUsername TEXT NOT NULL DEFAULT 'kasir'"
                )
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN kasirPin TEXT NOT NULL DEFAULT '1234'"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN customerId INTEGER DEFAULT NULL"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS customers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        address TEXT NOT NULL,
                        kasbonBalance INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        actorRole TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS purchases (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        purchaseNumber TEXT NOT NULL,
                        supplierName TEXT NOT NULL,
                        totalAmount INTEGER NOT NULL,
                        notes TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS purchase_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        purchaseId INTEGER NOT NULL,
                        productId INTEGER NOT NULL,
                        productName TEXT NOT NULL,
                        unitName TEXT NOT NULL,
                        conversionFactor INTEGER NOT NULL,
                        unitCost INTEGER NOT NULL,
                        quantity INTEGER NOT NULL,
                        lineTotal INTEGER NOT NULL,
                        FOREIGN KEY(purchaseId) REFERENCES purchases(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_purchase_items_purchaseId ON purchase_items(purchaseId)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE purchases ADD COLUMN invoiceImagePath TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN stockScale INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN activeUserName TEXT NOT NULL DEFAULT 'Admin'"
                )
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN soUsername TEXT NOT NULL DEFAULT 'so'"
                )
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN soPin TEXT NOT NULL DEFAULT '1234'"
                )
                db.execSQL(
                    "ALTER TABLE store_profile ADD COLUMN defaultsInitialized INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN cashierName TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cashier_users (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        username TEXT NOT NULL,
                        pin TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT INTO cashier_users (name, username, pin, createdAt)
                    SELECT 'Kasir', kasirUsername, kasirPin, $now FROM store_profile
                    WHERE NOT EXISTS (SELECT 1 FROM cashier_users)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO cashier_users (name, username, pin, createdAt)
                    SELECT 'Kasir', 'kasir', '1234', $now
                    WHERE NOT EXISTS (SELECT 1 FROM cashier_users)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN purchasePrice INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN lastModifiedAt INTEGER NOT NULL DEFAULT $now"
                )
                db.execSQL(
                    "ALTER TABLE transaction_items ADD COLUMN unitPurchasePrice INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): AdimbaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdimbaDatabase::class.java,
                    "adimba_pos_offline.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
