package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "category_colors")
data class CategoryColorEntity(
    @PrimaryKey val categoryName: String,
    val colorIndex: Int = 0
)
