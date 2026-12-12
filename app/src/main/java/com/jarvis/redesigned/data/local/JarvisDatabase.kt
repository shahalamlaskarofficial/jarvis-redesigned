package com.jarvis.redesigned.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.jarvis.redesigned.data.local.dao.ActionLogDao
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.dao.SkillDao
import com.jarvis.redesigned.data.local.dao.WorkflowDao
import com.jarvis.redesigned.data.local.entity.ActionLogEntity
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.MessageEntity
import com.jarvis.redesigned.data.local.entity.SkillEntity
import com.jarvis.redesigned.data.local.entity.WorkflowEntity

@Database(
    entities = [
        MessageEntity::class,
        MemoryEntity::class,
        ActionLogEntity::class,
        WorkflowEntity::class,
        SkillEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun actionLogDao(): ActionLogDao
    abstract fun workflowDao(): WorkflowDao
    abstract fun skillDao(): SkillDao
}
