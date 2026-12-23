package com.projectserahpisorent.launcher.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface SessionLogDao {
    @Insert
    suspend fun insert(log: SessionLogEntity)

    @Query("SELECT * FROM session_logs ORDER BY endTime DESC")
    suspend fun getAll(): List<SessionLogEntity>

    @Query("DELETE FROM session_logs")
    suspend fun deleteAll()
}
