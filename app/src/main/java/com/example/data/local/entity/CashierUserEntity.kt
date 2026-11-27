package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cashier_users")
data class CashierUserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val username: String,
    val pin: String,
    val createdAt: Long = System.currentTimeMillis()
)
