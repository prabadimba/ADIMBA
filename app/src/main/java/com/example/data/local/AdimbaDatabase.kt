package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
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

@Database(
    entities = [
        ProductEntity::class,
        ProductUnitEntity::class,
        CategoryColorEntity::class,
        CustomerEntity::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        ExpenseEntity::class,
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        StoreProfileEntity::class,
        CashierUserEntity::class,
        AdminNotificationEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AdimbaDatabase : RoomDatabase() {
    abstract fun adimbaDao(): AdimbaDao

    companion object {
        @Volatile
        private var INSTANCE: AdimbaDatabase? = null

        fun getInstance(context: Context): AdimbaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdimbaDatabase::class.java,
                    "adimba_pos_offline.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
