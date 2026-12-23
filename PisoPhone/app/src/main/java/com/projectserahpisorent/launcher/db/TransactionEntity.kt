package com.projectserahpisorent.launcher.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val amountPeso: Int,
    val durationMinutes: Int,
    val phoneName: String,
    val synced: Boolean = false
)
