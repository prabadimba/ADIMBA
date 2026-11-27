package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sku: String = "",
    val category: String,
    val price: Long,
    val purchasePrice: Long = 0L,
    val stock: Int,
    val stockScale: Int = 1,
    val minStock: Int = 5,
    val imagePath: String = "",
    val colorTagIndex: Int = 0,
    val isActive: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val lastModifiedAt: Long = System.currentTimeMillis()
)
