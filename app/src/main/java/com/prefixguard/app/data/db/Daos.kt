package com.prefixguard.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockRuleDao {
    @Query("SELECT * FROM block_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BlockRule>>

    @Query("SELECT * FROM block_rules WHERE isEnabled = 1 ORDER BY createdAt ASC")
    suspend fun getEnabledRules(): List<BlockRule>

    @Query("SELECT * FROM block_rules ORDER BY createdAt ASC")
    suspend fun getAll(): List<BlockRule>

    @Query("SELECT * FROM block_rules WHERE matchType = :type AND pattern = :pattern LIMIT 1")
    suspend fun findByTypeAndPattern(type: RuleType, pattern: String): BlockRule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: BlockRule): Long

    @Update
    suspend fun update(rule: BlockRule)

    @Delete
    suspend fun delete(rule: BlockRule)
}

@Dao
interface AllowEntryDao {
    @Query("SELECT * FROM allow_entries ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AllowEntry>>

    @Query("SELECT * FROM allow_entries")
    suspend fun getAll(): List<AllowEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: AllowEntry): Long

    @Delete
    suspend fun delete(entry: AllowEntry)
}

@Dao
interface BlockedCallLogDao {
    @Query("SELECT * FROM blocked_call_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<BlockedCallLog>>

    @Insert
    suspend fun insert(log: BlockedCallLog): Long

    @Delete
    suspend fun delete(log: BlockedCallLog)

    @Query("DELETE FROM blocked_call_logs")
    suspend fun clearAll()

    @Query("DELETE FROM blocked_call_logs WHERE timestamp < :olderThanMillis")
    suspend fun deleteOlderThan(olderThanMillis: Long): Int
}
