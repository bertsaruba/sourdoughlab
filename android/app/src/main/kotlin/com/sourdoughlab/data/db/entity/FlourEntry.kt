package com.sourdoughlab.data.db.entity

/**
 * One row in a bake's flour mix — type plus grams.
 * Stored in [BakeEntity.flourBreakdown] as a JSON list (Moshi-encoded).
 */
data class FlourEntry(
    val type: String,
    val grams: Int,
)
