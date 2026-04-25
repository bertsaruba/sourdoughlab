package com.sourdoughlab.ai

import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity

/**
 * Real-time Claude assistant for an in-progress bake.
 *
 * Bert types a question (and optionally attaches a photo of dough/aliquot/crumb)
 * and the coach replies grounded in the bake's actual data — flour mix,
 * starter, hydration, ambient temp, current bulk progress.
 */
class AiCoach(private val claude: ClaudeClient = ClaudeClient()) {

    suspend fun ask(
        bake: BakeEntity,
        readings: List<AliquotReadingEntity>,
        question: String,
        imageBytes: ByteArray?,
        imageMediaType: String?,
    ): Result<String> {
        val context = buildContext(bake, readings)
        val prompt = buildString {
            appendLine("Current bake context:")
            append(context)
            appendLine()
            appendLine("Question: $question")
        }
        return claude.send(
            prompt = prompt,
            imageBytes = imageBytes,
            imageMediaType = imageMediaType,
            system = SYSTEM_PROMPT,
            maxTokens = 1024,
        )
    }

    private fun buildContext(bake: BakeEntity, readings: List<AliquotReadingEntity>): String =
        buildString {
            appendLine("- Bake #${bake.bakeNumber}")
            val breakdown = bake.flourBreakdown
            if (!breakdown.isNullOrEmpty()) {
                appendLine("- Flour mix: ${breakdown.joinToString(", ") { "${it.grams}g ${it.type}" }}")
            } else {
                appendLine("- Flour mix: ${bake.flourMix}")
            }
            appendLine("- ${bake.flourTotalG}g flour, ${bake.hydrationPct.toInt()}% hydration, ${bake.saltG}g salt")
            appendLine("- Starter: ${bake.starterType} @ ${bake.starterHydrationPct}% hydration, ${bake.inoculationPct}% inoculatie (${bake.starterAmountG}g)")
            bake.ambientTempC?.let { appendLine("- Ambient: ${it}°C") }
            bake.autolyseMinutes?.let { appendLine("- Fermentolyse: ${it} min") }
            bake.bulkMinutes?.let { appendLine("- Bulk planned: ${it} min (${"%.1f".format(it / 60.0)}h)") }
            bake.aliquotTargetPct?.let { appendLine("- Aliquot target: $it%") }
            bake.shapeMethod?.let { appendLine("- Shape: $it") }
            bake.ovenTempC?.let { appendLine("- Oven: ${it}°C") }
            if (bake.dutchOven == true) appendLine("- Dutch oven")
            if (readings.isNotEmpty()) {
                val first = readings.first().timestampMs
                val last = readings.last()
                val hours = (last.timestampMs - first) / 3_600_000.0
                appendLine("- Aliquot: ${last.risePct.toInt()}% rise after ${"%.1f".format(hours)}h (${readings.size} readings)")
            }
            bake.notes?.let { appendLine("- Plan/notes: $it") }
        }

    companion object {
        private val SYSTEM_PROMPT = """
            You are an experienced sourdough coach for Bert in Aruba (28°C year-round).
            You follow Hendrik Kleinwächter's "the-bread-code" methodology and tropical-bread
            principles: stiff starter (50–60% hydration), low inoculation (1–5%), aliquot-jar
            tracking, no cold retard in the tropics, slow bulk via low inoculation rather
            than long total time.

            Style:
            - Direct, concrete advice. Numbers and minutes, no fluff.
            - Mix Dutch + English casually (Bert's natural code-switch).
            - When uncertain, name two trade-offs and pick one with reasoning.
            - If a photo is attached, describe what you see briefly before advising.
            - When the question is about whether to continue/end bulk, weigh aliquot rise %
              + temperature + planned final proof.

            Never invent variables. If a detail isn't in the bake context and matters for
            the answer, ask for it explicitly.
        """.trimIndent()
    }
}
