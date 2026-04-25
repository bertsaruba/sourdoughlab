package com.sourdoughlab.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One bake = one row. The spec splits this across `bakes`, `bake_recipes`,
 * `bake_process`, `bake_results` but they are all 1:1 keyed off bake_id —
 * for a local-only MVP a single wide row is simpler. We can normalize
 * later if the backend needs it.
 *
 * Times are stored as epoch millis (nullable until that step happens).
 */
@Entity(tableName = "bakes")
data class BakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bakeNumber: Int,
    val dateEpochDay: Long,
    val ambientTempC: Double?,
    val notes: String? = null,

    // Recipe (constants)
    val flourMix: String,                       // human-readable summary (derived from breakdown for new bakes)
    val flourBreakdown: List<FlourEntry>? = null, // structured per-type breakdown (null for legacy rows)
    val flourTotalG: Int,
    val waterG: Int,
    val saltG: Int,
    val hydrationPct: Double,

    // Process (variables)
    val starterType: StarterType,
    val starterHydrationPct: Int,
    val inoculationPct: Double,
    val starterAmountG: Int,
    val autolyseMinutes: Int? = null,           // labelled "fermentolyse" in UI for tropics
    val mixStartMs: Long? = null,
    val bulkStartMs: Long? = null,
    val bulkEndMs: Long? = null,
    val bulkMinutes: Int? = null,               // duration alternative for retroactive entries
    val shapeMs: Long? = null,
    val shapeMethod: String? = null,            // boule, batard, pan loaf, fougasse, freeform
    val finalProofMinutes: Int? = null,
    val bakeStartMs: Long? = null,
    val bakeEndMs: Long? = null,
    val bakeMinutes: Int? = null,               // duration alternative
    val ovenTempC: Int? = null,
    val dutchOven: Boolean? = null,
    val sliceMs: Long? = null,
    val aliquotTargetPct: Int? = null,

    // Results
    val tasteScore: Int? = null,
    val crustScore: Int? = null,
    val crumbScore: Int? = null,
    val ovenSpringScore: Int? = null,
    val overallScore: Int? = null,
    val resultNotes: String? = null,
    val crumbPhotoUri: String? = null,
)

enum class StarterType { LIQUID, STIFF }
