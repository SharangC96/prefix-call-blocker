package com.prefixguard.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class DbTypeConverters {
    @TypeConverter
    fun fromRuleType(value: RuleType): String = value.name

    @TypeConverter
    fun toRuleType(value: String): RuleType = runCatching { RuleType.valueOf(value) }
        .getOrDefault(RuleType.PREFIX)

    @TypeConverter
    fun fromBlockAction(value: BlockAction): String = value.name

    @TypeConverter
    fun toBlockAction(value: String): BlockAction = runCatching { BlockAction.valueOf(value) }
        .getOrDefault(BlockAction.REJECT)
}

@Database(
    entities = [BlockRule::class, AllowEntry::class, BlockedCallLog::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(DbTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun blockRuleDao(): BlockRuleDao
    abstract fun allowEntryDao(): AllowEntryDao
    abstract fun blockedCallLogDao(): BlockedCallLogDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "prefix_guard.db"
                ).build().also { instance = it }
            }
        }
    }
}
