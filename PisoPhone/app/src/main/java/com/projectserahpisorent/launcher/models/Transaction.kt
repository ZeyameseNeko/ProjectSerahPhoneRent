package com.projectserahpisorent.launcher.models

/**
 * Transaction
 * Represents a single coin-insert event.
 * Stored in Room DB. Ready to POST to a central server later (Option C).
 */
data class Transaction(
    val id: Long = 0,
    val timestamp: Long,          // System.currentTimeMillis()
    val amountPeso: Int,          // e.g. 1, 5, 10, 20
    val durationMinutes: Int,     // e.g. 5, 25, 50, 100
    val phoneName: String,        // set by admin e.g. "Phone 1"
    val synced: Boolean = false   // for future Option C server sync
)
