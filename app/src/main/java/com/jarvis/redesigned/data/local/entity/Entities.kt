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

@Entity(tableName = "workflows")
data class WorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerPhrase: String,
    val triggerMode: String = "BOTH", // BOTH, VOICE, TEXT
    val conditionRule: String = "ALWAYS", // ALWAYS, ONLINE_ONLY, OFFLINE_ONLY, BATTERY_ABOVE_20, MORNING_HOURS, NIGHT_HOURS
    val stepsJson: String, // JSON array of WorkflowStep
    val enabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val triggerPrefix: String,
    val skillType: String, // BUILT_IN, CUSTOM, THIRD_PARTY
    val offlineCapable: Boolean,
    val declaredPermissions: String, // Comma-separated allowed scopes
    val commandTemplate: String, // Template using optional {{arg}}
    val enabled: Boolean = true,
    val installedAt: Long = System.currentTimeMillis()
)
