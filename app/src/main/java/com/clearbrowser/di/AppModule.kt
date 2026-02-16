package com.clearbrowser.di

import android.content.Context
import com.clearbrowser.data.database.AppDatabase
import com.clearbrowser.data.database.dao.HistoryDao
import com.clearbrowser.data.preferences.UserPreferences
import com.clearbrowser.data.repository.HistoryRepository
import com.clearbrowser.security.adblocker.AdBlockerEngine
import com.clearbrowser.security.malicious.MaliciousLinkDetector
import com.clearbrowser.security.privacy.TrackingBlocker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    @Singleton
    fun provideUserPreferences(
        @ApplicationContext context: Context
    ): UserPreferences {
        return UserPreferences(context)
    }

    @Provides
    @Singleton
    fun provideAdBlockerEngine(
        @ApplicationContext context: Context
    ): AdBlockerEngine {
        return AdBlockerEngine.getInstance(context)
    }

    @Provides
    @Singleton
    fun provideMaliciousLinkDetector(
        @ApplicationContext context: Context
    ): MaliciousLinkDetector {
        return MaliciousLinkDetector.getInstance(context)
    }

    @Provides
    @Singleton
    fun provideTrackingBlocker(
        @ApplicationContext context: Context
    ): TrackingBlocker {
        return TrackingBlocker.getInstance(context)
    }
    
    @Provides
    @Singleton
    fun provideHistoryDao(database: AppDatabase): HistoryDao {
        return database.historyDao()
    }

    @Provides
    @Singleton
    fun provideHistoryRepository(historyDao: HistoryDao): HistoryRepository {
        return HistoryRepository(historyDao)
    }
}
