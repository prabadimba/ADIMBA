package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CashierUserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CashierUserDao {
    @Query("SELECT * FROM cashier_users ORDER BY name ASC")
    fun observeCashierUsers(): Flow<List<CashierUserEntity>>

    @Query("SELECT * FROM cashier_users ORDER BY name ASC")
    suspend fun getAllCashierUsers(): List<CashierUserEntity>

    @Query("SELECT * FROM cashier_users WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun findByUsernameIgnoreCase(username: String): CashierUserEntity?

    @Query("SELECT COUNT(*) FROM cashier_users")
    suspend fun countCashierUsers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashierUser(user: CashierUserEntity): Long

    @Query("DELETE FROM cashier_users WHERE id = :id")
    suspend fun deleteCashierUserById(id: Long)
}
