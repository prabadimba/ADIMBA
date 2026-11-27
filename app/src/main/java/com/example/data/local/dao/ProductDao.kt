package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductUnitEntity
import com.example.data.local.entity.ProductWithUnits
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Transaction
    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY name ASC")
    fun observeActiveProductsWithUnits(): Flow<List<ProductWithUnits>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProductById(id: Long): ProductEntity?

    @Query("SELECT * FROM products WHERE isActive = 1 AND UPPER(sku) = UPPER(:sku) LIMIT 1")
    suspend fun findActiveBySku(sku: String): ProductEntity?

    @Query("SELECT * FROM products WHERE isActive = 1 AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findActiveByName(name: String): ProductEntity?

    @Query("SELECT COUNT(*) FROM products WHERE isActive = 1")
    suspend fun countActiveProducts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductUnits(units: List<ProductUnitEntity>)

    @Query("DELETE FROM product_units WHERE productId = :productId")
    suspend fun deleteUnitsForProduct(productId: Long)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET colorTagIndex = :colorIndex WHERE LOWER(category) = LOWER(:category) AND isActive = 1")
    suspend fun updateCategoryColorForProducts(category: String, colorIndex: Int)

    @Query("UPDATE products SET category = :newCategory, colorTagIndex = :colorIndex WHERE LOWER(category) = LOWER(:oldCategory)")
    suspend fun renameCategoryForProducts(oldCategory: String, newCategory: String, colorIndex: Int)

    @Query("UPDATE products SET stock = MAX(0, stock - :qty), updatedAt = :updatedAt WHERE id = :productId")
    suspend fun decrementStock(productId: Long, qty: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE products SET stock = stock + :qty, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun incrementStock(productId: Long, qty: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE products SET stock = :stock, updatedAt = :updatedAt, lastModifiedAt = :lastModifiedAt WHERE id = :productId")
    suspend fun updateStockAndLastModified(
        productId: Long,
        stock: Int,
        updatedAt: Long,
        lastModifiedAt: Long
    )

    @Query("UPDATE products SET isActive = 0, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun archiveProduct(productId: Long, updatedAt: Long = System.currentTimeMillis())
}
