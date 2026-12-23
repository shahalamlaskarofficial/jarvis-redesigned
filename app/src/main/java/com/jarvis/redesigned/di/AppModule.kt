package com.jarvis.redesigned.di

import android.content.Context
import androidx.room.Room
import com.jarvis.redesigned.data.local.JarvisDatabase
import com.jarvis.redesigned.data.local.dao.ActionLogDao
import com.jarvis.redesigned.data.local.dao.MemoryDao
import com.jarvis.redesigned.data.local.dao.MessageDao
import com.jarvis.redesigned.data.local.dao.SkillDao
import com.jarvis.redesigned.data.local.dao.SmartDeviceDao
import com.jarvis.redesigned.data.local.dao.TaskDao
import com.jarvis.redesigned.data.local.dao.UserProfileDao
import com.jarvis.redesigned.data.local.dao.WorkflowDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): JarvisDatabase {
        return Room.databaseBuilder(
            context,
            JarvisDatabase::class.java,
            "jarvis_redesigned.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides fun provideMessageDao(db: JarvisDatabase): MessageDao = db.messageDao()
    @Provides fun provideMemoryDao(db: JarvisDatabase): MemoryDao = db.memoryDao()
    @Provides fun provideActionLogDao(db: JarvisDatabase): ActionLogDao = db.actionLogDao()
    @Provides fun provideWorkflowDao(db: JarvisDatabase): WorkflowDao = db.workflowDao()
    @Provides fun provideSkillDao(db: JarvisDatabase): SkillDao = db.skillDao()
    @Provides fun provideTaskDao(db: JarvisDatabase): TaskDao = db.taskDao()
    @Provides fun provideSmartDeviceDao(db: JarvisDatabase): SmartDeviceDao = db.smartDeviceDao()
    @Provides fun provideUserProfileDao(db: JarvisDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(18, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }
}
