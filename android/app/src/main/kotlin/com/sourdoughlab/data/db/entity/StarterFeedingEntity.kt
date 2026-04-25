package com.sourdoughlab.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "starter_feedings")
data class StarterFeedingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val starterName: String = "Vagus",
    val timestampMs: Long,
    val ratio: String, // e.g. "1:5:5"
    val flourType: String,
    val waterTempC: Double? = null,
    val ambientTempC: Double? = null,
    val starterHydrationPct: Int, // tracks liquid (~100) ↔ stiff (~50) conversions
    val hoursToPeak: Double? = null,
    val activityScore: Int? = null, // 1-10 dome / bubbles / smell composite
    val notes: String? = null,
)
