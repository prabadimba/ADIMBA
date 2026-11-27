package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

object ExpenseCategories {
    val all = listOf("Operasional", "Listrik & Air", "Perlengkapan", "Transportasi", "Gaji", "Dapur", "Lainnya")
}

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String = "Operasional",
    val amount: Long,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val actorRole: String = UserRole.ADMIN.storageKey
)
