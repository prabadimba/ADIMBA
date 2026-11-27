package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.AdminNotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AdminNotificationDao {
    @Query("SELECT * FROM admin_notifications ORDER BY createdAt DESC")
    fun observeNotifications(): Flow<List<AdminNotificationEntity>>

    @Query("SELECT COUNT(*) FROM admin_notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: AdminNotificationEntity)

    @Query("UPDATE admin_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: Long)

    @Query("UPDATE admin_notifications SET isRead = 1")
    suspend fun markAllAsRead()

    @Query("DELETE FROM admin_notifications WHERE id = :id")
    suspend fun deleteNotification(id: Long)

    @Query("DELETE FROM admin_notifications")
    suspend fun clearAll()
}
