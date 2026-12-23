package com.jarvis.redesigned.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String = "default",
    val profileId: String = "default",
    val isFromUser: Boolean,
    val content: String,
    val executionLayer: String,
    val providerName: String,
    val isOffline: Boolean,
    val qualityScore: Int = 0,
    val detectedEmotion: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String = "default",
    val key: String,
    val value: String,
    val category: String = "General",
    val isEncrypted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "action_logs")
data class ActionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commandInput: String,
    val actionType: String,
    val status: String,
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "workflows")
data class WorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerPhrase: String,
    val triggerMode: String = "BOTH",
    val conditionRule: String = "ALWAYS",
    val stepsJson: String,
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
    val skillType: String,
    val offlineCapable: Boolean,
    val declaredPermissions: String,
    val commandTemplate: String,
    val enabled: Boolean = true,
    val installedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String = "default",
    val title: String,
    val details: String = "",
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val scheduledTimeMs: Long = 0L,
    val retryCount: Int = 0,
    val linkedCommand: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_devices")
data class SmartDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val room: String = "Home",
    val deviceType: String = "LIGHT",
    val protocol: String = "WEBHOOK",
    val entityOrOnUrl: String,
    val offUrl: String = "",
    val isOn: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val roleLabel: String = "Personal",
    val preferredPersonality: String = "CLASSIC_JARVIS",
    val createdAt: Long = System.currentTimeMillis()
)
