package com.jarvis.redesigned.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jarvis.redesigned.data.local.entity.ActionLogEntity
import com.jarvis.redesigned.data.local.entity.MemoryEntity
import com.jarvis.redesigned.data.local.entity.MessageEntity
import com.jarvis.redesigned.data.local.entity.SkillEntity
import com.jarvis.redesigned.data.local.entity.SmartDeviceEntity
import com.jarvis.redesigned.data.local.entity.TaskEntity
import com.jarvis.redesigned.data.local.entity.UserProfileEntity
import com.jarvis.redesigned.data.local.entity.WorkflowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE sessionId = :sessionId AND profileId = :profileId ORDER BY timestamp ASC")
    fun observeMessages(sessionId: String = "default", profileId: String = "default"): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity): Long

    @Query("DELETE FROM messages WHERE sessionId = :sessionId AND profileId = :profileId")
    suspend fun clearSession(sessionId: String = "default", profileId: String = "default")
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun observeByProfile(profileId: String = "default"): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE profileId = :profileId AND (`key` LIKE '%' || :query || '%' OR value LIKE '%' || :query || '%') ORDER BY updatedAt DESC")
    fun searchByProfile(profileId: String, query: String): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE `key` LIKE '%' || :query || '%' OR value LIKE '%' || :query || '%' ORDER BY updatedAt DESC")
    fun search(query: String): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE LOWER(`key`) = LOWER(:key) AND profileId = :profileId LIMIT 1")
    suspend fun findByKey(key: String, profileId: String = "default"): MemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(memory: MemoryEntity): Long

    @Delete
    suspend fun delete(memory: MemoryEntity)

    @Query("DELETE FROM memories")
    suspend fun clearAll()
}

@Dao
interface ActionLogDao {
    @Query("SELECT * FROM action_logs ORDER BY timestamp DESC LIMIT 150")
    fun observeRecent(): Flow<List<ActionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActionLogEntity): Long

    @Query("DELETE FROM action_logs")
    suspend fun clearAll()
}

@Dao
interface WorkflowDao {
    @Query("SELECT * FROM workflows ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WorkflowEntity>>

    @Query("SELECT * FROM workflows WHERE enabled = 1")
    suspend fun getEnabled(): List<WorkflowEntity>

    @Query("SELECT COUNT(*) FROM workflows")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(workflow: WorkflowEntity): Long

    @Delete
    suspend fun delete(workflow: WorkflowEntity)
}

@Dao
interface SkillDao {
    @Query("SELECT * FROM skills ORDER BY skillType ASC, name ASC")
    fun observeAll(): Flow<List<SkillEntity>>

    @Query("SELECT * FROM skills WHERE enabled = 1")
    suspend fun getEnabled(): List<SkillEntity>

    @Query("SELECT COUNT(*) FROM skills")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(skill: SkillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(skills: List<SkillEntity>)

    @Delete
    suspend fun delete(skill: SkillEntity)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE profileId = :profileId ORDER BY CASE priority WHEN 'HIGH' THEN 1 WHEN 'MEDIUM' THEN 2 ELSE 3 END, createdAt DESC")
    fun observeByProfile(profileId: String = "default"): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity): Long

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE status = 'COMPLETED' AND profileId = :profileId")
    suspend fun clearCompleted(profileId: String = "default")
}

@Dao
interface SmartDeviceDao {
    @Query("SELECT * FROM smart_devices ORDER BY room ASC, name ASC")
    fun observeAll(): Flow<List<SmartDeviceEntity>>

    @Query("SELECT * FROM smart_devices")
    suspend fun getAllSnapshot(): List<SmartDeviceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: SmartDeviceEntity): Long

    @Delete
    suspend fun delete(device: SmartDeviceEntity)
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<UserProfileEntity>>

    @Query("SELECT COUNT(*) FROM user_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Delete
    suspend fun delete(profile: UserProfileEntity)
}
