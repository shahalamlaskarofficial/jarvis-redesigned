package com.jarvis.redesigned.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.jarvis.redesigned.data.local.dao.ActionLogDao
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.dao.SkillDao
import com.jarvis.redesigned.data.local.dao.SmartDeviceDao
import com.jarvis.redesigned.data.local.dao.TaskDao
import com.jarvis.redesigned.data.local.dao.UserProfileDao
import com.jarvis.redesigned.data.local.dao.WorkflowDao
import com.jarvis.redesigned.data.local.entity.ActionLogEntity
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.MessageEntity
import com.jarvis.redesigned.data.local.entity.SkillEntity
import com.jarvis.redesigned.data.local.entity.SmartDeviceEntity
import com.jarvis.redesigned.data.local.entity.TaskEntity
import com.jarvis.redesigned.data.local.entity.UserProfileEntity
import com.jarvis.redesigned.data.local.entity.WorkflowEntity

@Database(
    entities = [
        MessageEntity::class,
        MemoryEntity::class,
        ActionLogEntity::class,
        WorkflowEntity::class,
        SkillEntity::class,
        TaskEntity::class,
        SmartDeviceEntity::class,
        UserProfileEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun actionLogDao(): ActionLogDao
    abstract fun workflowDao(): WorkflowDao
    abstract fun skillDao(): SkillDao
    abstract fun taskDao(): TaskDao
    abstract fun smartDeviceDao(): SmartDeviceDao
    abstract fun userProfileDao(): UserProfileDao
}
