package com.clearbrowser.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.clearbrowser.data.database.dao.*
import com.clearbrowser.data.database.entity.*

@Database(
    entities = [
        FilterRuleEntity::class,
        UserRuleEntity::class,
        MaliciousUrlEntity::class,
        BlockStatisticsEntity::class,
        WhitelistEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        RiskDataSourceEntity::class,
        MaliciousDomainEntity::class,
        ConfigEntryEntity::class,
        BehaviorRuleEntity::class,
        ScriptRuleEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun filterRuleDao(): FilterRuleDao
    abstract fun userRuleDao(): UserRuleDao
    abstract fun maliciousUrlDao(): MaliciousUrlDao
    abstract fun blockStatisticsDao(): BlockStatisticsDao
    abstract fun whitelistDao(): WhitelistDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun riskDataSourceDao(): RiskDataSourceDao
    abstract fun maliciousDomainDao(): MaliciousDomainDao
    abstract fun configDao(): ConfigDao
    abstract fun behaviorRuleDao(): BehaviorRuleDao
    abstract fun scriptRuleDao(): ScriptRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "clearbrowser.db"
            )
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
