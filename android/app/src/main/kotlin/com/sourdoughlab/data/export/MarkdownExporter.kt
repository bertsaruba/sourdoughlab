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

    fun render(bake: BakeEntity, readings: List<AliquotReadingEntity>): String = buildString {
        val date = LocalDate.ofEpochDay(bake.dateEpochDay)
        appendLine("# Bake #${bake.bakeNumber} — $date")
        appendLine()

        bake.ambientTempC?.let { appendLine("**Ambient:** ${it}°C  ") }
        bake.notes?.let { appendLine("**Plan:** $it") }
        appendLine()

        appendLine("## Recipe")
        appendLine("- Flour mix: ${bake.flourMix} (${bake.flourTotalG} g total)")
        appendLine("- Water: ${bake.waterG} g (${bake.hydrationPct.toInt()}%)")
        appendLine("- Salt: ${bake.saltG} g")
        appendLine()

        appendLine("## Process")
        appendLine("- Starter: ${bake.starterType} @ ${bake.starterHydrationPct}% hydration")
        appendLine("- Inoculation: ${bake.inoculationPct}% (${bake.starterAmountG} g)")
        bake.autolyseMinutes?.let { appendLine("- Autolyse: ${it} min") }
        bake.aliquotTargetPct?.let { appendLine("- Aliquot target: $it% rise") }
        bake.finalProofMinutes?.let { appendLine("- Final proof: $it min") }
        appendLine()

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
