package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ZakiDao {
    @Query("SELECT * FROM command_logs ORDER BY timestampMillis DESC LIMIT 40")
    fun observeRecentLogs(): Flow<List<CommandLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: CommandLogEntity)

    @Query("DELETE FROM command_logs")
    suspend fun clearLogs()

    @Query("SELECT * FROM custom_shortcuts ORDER BY createdAtMillis DESC")
    fun observeShortcuts(): Flow<List<CustomShortcutEntity>>

    @Query("SELECT * FROM custom_shortcuts")
    suspend fun getAllShortcutsOnce(): List<CustomShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: CustomShortcutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcuts(shortcuts: List<CustomShortcutEntity>)

    @Query("DELETE FROM custom_shortcuts")
    suspend fun clearShortcuts()

    @androidx.room.Transaction
    suspend fun replaceAllShortcuts(shortcuts: List<CustomShortcutEntity>) {
        clearShortcuts()
        if (shortcuts.isNotEmpty()) {
            insertShortcuts(shortcuts)
        }
    }

    @Delete
    suspend fun deleteShortcut(shortcut: CustomShortcutEntity)
}
