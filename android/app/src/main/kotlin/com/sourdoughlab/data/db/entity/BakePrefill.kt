package com.sourdoughlab.data.db.entity

/** Extracted bake parameters from a chat conversation, used to pre-fill BakeFormScreen. */
data class BakePrefill(
    val flourBreakdown: List<FlourEntry>? = null,
    val hydrationPct: Double? = null,
    val saltPct: Double? = null,
    val starterType: StarterType? = null,
    val starterHydrationPct: Int? = null,
    val inoculationPct: Double? = null,
    val aliquotTargetPct: Int? = null,
    val ambientTempC: Double? = null,
    val fermentolyseMinutes: Int? = null,
    val bulkMinutes: Int? = null,
    val shapeMethod: String? = null,
    val finalProofMinutes: Int? = null,
    val ovenTempC: Int? = null,
    val bakeMinutes: Int? = null,
    val dutchOven: Boolean? = null,
    val notes: String? = null,
)
