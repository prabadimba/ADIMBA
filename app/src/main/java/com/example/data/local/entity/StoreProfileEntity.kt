package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class UserRole(val storageKey: String, val label: String) {
    ADMIN("ADMIN", "Admin"),
    KASIR("KASIR", "Kasir"),
    SO("SO", "SO");

    companion object {
        fun fromStorageKey(key: String?): UserRole {
            return entries.firstOrNull { it.storageKey == key } ?: ADMIN
        }
    }
}

@Entity(tableName = "store_profile")
data class StoreProfileEntity(
    @PrimaryKey val id: Int = 1,
    val storeName: String = "ADIMBA Retail",
    val storeAddress: String = "Jl. Merdeka No. 12, Indonesia",
    val storePhone: String = "0812-0000-0000",
    val receiptFooter: String = "Terima kasih telah berbelanja!",
    val receiptPrefix: String = "ADM",
    val themeMode: String = "SYSTEM",
    val activeRole: String = UserRole.ADMIN.storageKey,
    val activeUserName: String = "Admin",
    val adminUsername: String = "admin",
    val adminPin: String = "1234",
    val kasirUsername: String = "kasir",
    val kasirPin: String = "1234",
    val soUsername: String = "so",
    val soPin: String = "1234",
    val defaultsInitialized: Boolean = false
)
