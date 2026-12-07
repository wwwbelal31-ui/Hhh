package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "command_logs")
data class CommandLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userQuery: String,
    val assistantReply: String,
    val isOfflineLocal: Boolean,
    val actionCategory: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_shortcuts")
data class CustomShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerPhrase: String,
    val normalizedTrigger: String,
    val targetPackage: String,
    val targetAppName: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
