package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

object AdminNotificationTypes {
    const val VOID_BY_KASIR = "VOID_BY_KASIR"
    const val EDIT_TRANSACTION = "EDIT_TRANSACTION"
    const val DELETE_TRANSACTION = "DELETE_TRANSACTION"
    const val ADD_PAST_TRANSACTION = "ADD_PAST_TRANSACTION"
}

@Entity(tableName = "admin_notifications")
data class AdminNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventType: String,
    val title: String,
    val message: String,
    val receiptNumber: String,
    val actorRole: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)
