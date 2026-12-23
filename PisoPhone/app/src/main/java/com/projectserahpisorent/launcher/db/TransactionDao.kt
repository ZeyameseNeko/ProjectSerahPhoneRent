package com.projectserahpisorent.launcher.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface TransactionDao {

    @Insert
    suspend fun insert(tx: TransactionEntity): Long

    // All transactions ordered newest first
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAll(): List<TransactionEntity>

    // Total earnings for a time range
    @Query("SELECT COALESCE(SUM(amountPeso), 0) FROM transactions WHERE timestamp >= :from AND timestamp <= :to")
    suspend fun sumBetween(from: Long, to: Long): Int

    // Count of sessions for a time range
    @Query("SELECT COUNT(*) FROM transactions WHERE timestamp >= :from AND timestamp <= :to")
    suspend fun countBetween(from: Long, to: Long): Int

    // Per-day breakdown for bar chart (last N days)
    @Query("""
        SELECT 
            (timestamp / 86400000) * 86400000 AS dayBucket,
            SUM(amountPeso) AS totalPeso,
            COUNT(*) AS sessionCount
        FROM transactions 
        WHERE timestamp >= :from
        GROUP BY dayBucket
        ORDER BY dayBucket ASC
    """)
    suspend fun dailyBreakdown(from: Long): List<DayBucket>

    // Unsynced rows for future Option C server push
    @Query("SELECT * FROM transactions WHERE synced = 0 ORDER BY timestamp ASC")
    suspend fun getUnsynced(): List<TransactionEntity>

    @Query("UPDATE transactions SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

data class DayBucket(
    val dayBucket: Long,
    val totalPeso: Int,
    val sessionCount: Int
)
