package com.jarvis.redesigned.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String = "default",
    val isFromUser: Boolean,
    val content: String,
    val executionLayer: String, // NATIVE, LOCAL_AI, CLOUD_AI, SYSTEM
    val providerName: String,
    val isOffline: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val value: String,
    val category: String = "General",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commandInput: String,
    val actionType: String,
    val status: String, // SUCCESS, DENIED, NEEDS_PERMISSION, NEEDS_CONFIRMATION, FAILED
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)
