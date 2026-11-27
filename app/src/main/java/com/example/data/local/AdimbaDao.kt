package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AdminNotificationEntity
import com.example.data.model.CashierUserEntity
import com.example.data.model.CategoryColorEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.ExpenseEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ProductUnitEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.PurchaseItemEntity
import com.example.data.model.StoreProfileEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AdimbaDao {

    // Flows
    @Query("SELECT * FROM products WHERE isActive = 1")
    fun observeActiveProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM product_units")
    fun observeProductUnits(): Flow<List<ProductUnitEntity>>

    @Query("SELECT * FROM category_colors")
    fun observeCategoryColors(): Flow<List<CategoryColorEntity>>

    @Query("SELECT * FROM customers")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM transactions ORDER BY createdAt DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transaction_items")
    fun observeTransactionItems(): Flow<List<TransactionItemEntity>>

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM purchases ORDER BY createdAt DESC")
    fun observePurchases(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchase_items")
    fun observePurchaseItems(): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM store_profile WHERE id = 1")
    fun observeStoreProfile(): Flow<StoreProfileEntity?>

    @Query("SELECT * FROM cashier_users")
    fun observeCashierUsers(): Flow<List<CashierUserEntity>>

    @Query("SELECT * FROM admin_notifications ORDER BY createdAt DESC")
    fun observeAdminNotifications(): Flow<List<AdminNotificationEntity>>

    // One-shot reads for atomic transactions
    @Query("SELECT * FROM products")
    suspend fun getAllProducts(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE isActive = 1")
    suspend fun getActiveProducts(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: Long): ProductEntity?

    @Query("SELECT * FROM product_units WHERE productId = :productId")
    suspend fun getUnitsForProduct(productId: Long): List<ProductUnitEntity>

    @Query("SELECT * FROM product_units")
    suspend fun getAllProductUnits(): List<ProductUnitEntity>

    @Query("SELECT * FROM category_colors")
    suspend fun getAllCategoryColors(): List<CategoryColorEntity>

    @Query("SELECT * FROM customers")
    suspend fun getAllCustomers(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: Long): CustomerEntity?

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE createdAt >= :dayStart AND createdAt < :dayEnd")
    suspend fun countTransactionsInRange(dayStart: Long, dayEnd: Long): Int

    @Query("SELECT * FROM transaction_items WHERE transactionId = :txId")
    suspend fun getItemsForTransaction(txId: Long): List<TransactionItemEntity>

    @Query("SELECT * FROM purchases WHERE id = :id LIMIT 1")
    suspend fun getPurchaseById(id: Long): PurchaseEntity?

    @Query("SELECT COUNT(*) FROM purchases WHERE createdAt >= :dayStart")
    suspend fun countPurchasesSince(dayStart: Long): Int

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getItemsForPurchase(purchaseId: Long): List<PurchaseItemEntity>

    @Query("SELECT * FROM store_profile WHERE id = 1")
    suspend fun getStoreProfile(): StoreProfileEntity?

    @Query("SELECT * FROM cashier_users")
    suspend fun getAllCashierUsers(): List<CashierUserEntity>

    // Inserts & Updates
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStoreProfile(profile: StoreProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryColor(category: CategoryColorEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategoryColors(categories: List<CategoryColorEntity>)

    @Query("DELETE FROM category_colors WHERE LOWER(categoryName) = LOWER(:name)")
    suspend fun deleteCategoryByName(name: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET isActive = 0, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun archiveProduct(productId: Long, updatedAt: Long)

    @Query("UPDATE products SET category = :newCategory, colorTagIndex = :colorIndex WHERE LOWER(category) = LOWER(:oldCategory)")
    suspend fun updateProductsCategory(oldCategory: String, newCategory: String, colorIndex: Int)

    @Query("UPDATE products SET colorTagIndex = :colorIndex WHERE LOWER(category) = LOWER(:category)")
    suspend fun updateProductsColorForCategory(category: String, colorIndex: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductUnits(units: List<ProductUnitEntity>)

    @Query("DELETE FROM product_units WHERE productId = :productId")
    suspend fun deleteUnitsForProduct(productId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomerById(customerId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransactionById(transactionId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionItems(items: List<TransactionItemEntity>)

    @Query("DELETE FROM transaction_items WHERE transactionId = :transactionId")
    suspend fun deleteTransactionItems(transactionId: Long)

    @Query("UPDATE transactions SET status = 'COMPLETED' WHERE customerId = :customerId AND status = 'UNPAID'")
    suspend fun markCustomerKasbonTransactionsPaid(customerId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpenseById(expenseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: PurchaseEntity): Long

    @Query("DELETE FROM purchases WHERE id = :purchaseId")
    suspend fun deletePurchaseById(purchaseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(items: List<PurchaseItemEntity>)

    @Query("DELETE FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun deletePurchaseItems(purchaseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashierUser(user: CashierUserEntity): Long

    @Query("DELETE FROM cashier_users WHERE id = :id")
    suspend fun deleteCashierUserById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdminNotification(notification: AdminNotificationEntity): Long

    @Query("UPDATE admin_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: Long)

    @Query("UPDATE admin_notifications SET isRead = 1")
    suspend fun markAllNotificationsRead()

    @Query("DELETE FROM admin_notifications WHERE id = :id")
    suspend fun deleteNotificationById(id: Long)

    @Query("DELETE FROM admin_notifications")
    suspend fun clearAllNotifications()
}
