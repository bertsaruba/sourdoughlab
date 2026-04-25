package com.sourdoughlab.data.export

import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Renders a bake as a single markdown document — suitable for the share sheet
 * (paste into a note app, message, or upload to GitHub).
 */
object MarkdownExporter {

    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

    private fun humanMinutes(min: Int): String =
        if (min >= 60) {
            val h = min / 60; val m = min % 60
            if (m == 0) "${h}h" else "${h}h ${m}min"
        } else "$min min"

    fun render(bake: BakeEntity, readings: List<AliquotReadingEntity>): String = buildString {
        val date = LocalDate.ofEpochDay(bake.dateEpochDay)
        appendLine("# Bake #${bake.bakeNumber} — $date")
        appendLine()

        bake.ambientTempC?.let { appendLine("**Ambient:** ${it}°C  ") }
        bake.notes?.let { appendLine("**Plan:** $it") }
        appendLine()

        appendLine("## Recipe")
        val breakdown = bake.flourBreakdown
        if (!breakdown.isNullOrEmpty()) {
            appendLine("Flour mix:")
            breakdown.forEach { e ->
                val pct = if (bake.flourTotalG > 0) e.grams * 100 / bake.flourTotalG else 0
                appendLine("- ${e.grams} g ${e.type} (${pct}%)")
            }
            appendLine("- **Total: ${bake.flourTotalG} g**")
        } else {
            appendLine("- Flour mix: ${bake.flourMix} (${bake.flourTotalG} g total)")
        }
        appendLine("- Water: ${bake.waterG} g (${bake.hydrationPct.toInt()}%)")
        appendLine("- Salt: ${bake.saltG} g")
        appendLine()

        appendLine("## Process")
        appendLine("- Starter: ${bake.starterType} @ ${bake.starterHydrationPct}% hydration")
        appendLine("- Inoculation: ${bake.inoculationPct}% (${bake.starterAmountG} g)")
        bake.autolyseMinutes?.let { appendLine("- Fermentolyse: ${humanMinutes(it)}") }
        bake.bulkMinutes?.let { appendLine("- Bulk: ${humanMinutes(it)}") }
        bake.aliquotTargetPct?.let { appendLine("- Aliquot target: $it% rise") }
        bake.shapeMethod?.let { appendLine("- Shape: $it") }
        bake.finalProofMinutes?.let { appendLine("- Final proof: ${humanMinutes(it)}") }
        appendLine()

        val anyProtocol = bake.ovenTempC != null || bake.bakeMinutes != null || bake.dutchOven == true
        if (anyProtocol) {
            appendLine("## Bake protocol")
            bake.ovenTempC?.let { appendLine("- Oven: ${it}°C") }
            bake.bakeMinutes?.let { appendLine("- Bake time: ${humanMinutes(it)}") }
            if (bake.dutchOven == true) appendLine("- Dutch oven: yes")
            appendLine()
        }

        if (readings.isNotEmpty()) {
            appendLine("## Aliquot timeline")
            readings.forEach { r ->
                val t = timeFmt.format(Instant.ofEpochMilli(r.timestampMs))
                appendLine("- $t — ${r.risePct.toInt()}% rise")
            }
            appendLine()
        }

        val anyScore = listOfNotNull(
            bake.tasteScore, bake.crustScore, bake.crumbScore,
            bake.ovenSpringScore, bake.overallScore,
        ).isNotEmpty()
        if (anyScore) {
            appendLine("## Result")
            bake.overallScore?.let { appendLine("- Overall: $it/10") }
            bake.crustScore?.let { appendLine("- Crust: $it/10") }
            bake.crumbScore?.let { appendLine("- Crumb: $it/10") }
            bake.ovenSpringScore?.let { appendLine("- Oven spring: $it/10") }
            bake.tasteScore?.let { appendLine("- Taste: $it/10") }
            bake.resultNotes?.let { appendLine().appendLine(it) }
            appendLine()
        }
    }
}
