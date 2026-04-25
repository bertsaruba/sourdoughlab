package com.sourdoughlab.ai

import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import org.json.JSONObject

/**
 * Generates an Instagram post pack for a finished bake.
 *
 * Mirrors the logic of the `instagram-upload-manager` skill (the @bertaruba
 * voice, the data-driven framing, the success/experiment/fail framing). Routes
 * to @bertaruba by default — multi-account routing is Phase 2.
 *
 * Returns a [Result] so the UI can show an error (missing key, network) without
 * crashing the screen.
 */
class IgPostGenerator(private val claude: ClaudeClient = ClaudeClient()) {

    suspend fun generate(bake: BakeEntity, readings: List<AliquotReadingEntity>): Result<IgPost> {
        val userPrompt = buildPrompt(bake, readings)
        val raw = claude.sendText(userPrompt, system = SYSTEM_PROMPT).getOrElse {
            return Result.failure(it)
        }
        // Claude sometimes wraps JSON in ```json fences — strip defensively.
        val cleaned = raw.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        return runCatching {
            // Parse with org.json first so a missing field becomes null, not a crash.
            val obj = JSONObject(cleaned)
            IgPost(
                caption = obj.optString("caption"),
                hashtags = obj.optString("hashtags"),
                alt_text = obj.optString("alt_text"),
                best_post_time = obj.optString("best_post_time"),
                type = obj.optString("type"),
            )
        }
    }

    private fun buildPrompt(bake: BakeEntity, readings: List<AliquotReadingEntity>): String {
        val readingsText = if (readings.isEmpty()) "none logged" else
            readings.joinToString("; ") { "${it.risePct.toInt()}% rise" }
        return buildString {
            appendLine("Bake #${bake.bakeNumber}")
            val breakdown = bake.flourBreakdown
            if (!breakdown.isNullOrEmpty()) {
                appendLine("Flour mix:")
                breakdown.forEach { e ->
                    val pct = if (bake.flourTotalG > 0) e.grams * 100 / bake.flourTotalG else 0
                    appendLine("  - ${e.grams}g ${e.type} (${pct}%)")
                }
                appendLine("  Total: ${bake.flourTotalG}g")
            } else {
                appendLine("Flour mix: ${bake.flourMix} (${bake.flourTotalG}g total)")
            }
            appendLine("Hydration: ${bake.hydrationPct.toInt()}%")
            appendLine("Starter: ${bake.starterType} @ ${bake.starterHydrationPct}% hydration, ${bake.inoculationPct}% inoculatie (${bake.starterAmountG}g)")
            bake.autolyseMinutes?.let { appendLine("Fermentolyse: ${it} min") }
            bake.bulkMinutes?.let { appendLine("Bulk fermentation: ${it / 60.0} h") }
            bake.shapeMethod?.let { appendLine("Shape: $it") }
            bake.finalProofMinutes?.let { appendLine("Final proof: ${it} min") }
            bake.ovenTempC?.let { appendLine("Oven: ${it}°C") }
            bake.bakeMinutes?.let { appendLine("Bake time: ${it} min") }
            if (bake.dutchOven == true) appendLine("Dutch oven: yes")
            bake.aliquotTargetPct?.let { appendLine("Aliquot target: $it%") }
            bake.ambientTempC?.let { appendLine("Ambient temp: ${it}°C") }
            appendLine("Aliquot readings: $readingsText")
            bake.overallScore?.let { appendLine("Overall score: $it/10") }
            bake.crustScore?.let { appendLine("Crust: $it/10") }
            bake.crumbScore?.let { appendLine("Crumb: $it/10") }
            bake.ovenSpringScore?.let { appendLine("Oven spring: $it/10") }
            bake.tasteScore?.let { appendLine("Taste: $it/10") }
            bake.resultNotes?.let { appendLine("Notes: $it") }
            bake.notes?.let { appendLine("Plan/hypothesis: $it") }
            appendLine()
            appendLine("Generate the IG post pack.")
        }
    }

    data class IgPost(
        val caption: String,
        val hashtags: String,
        val alt_text: String,
        val best_post_time: String,
        val type: String, // success | experiment | fail
    ) {
        /** What we put on the clipboard / share sheet — caption, blank line, hashtags. */
        fun toShareText(): String = "$caption\n\n$hashtags"
    }

    companion object {
        // Voice and rules are taken from Bert's instagram-upload-manager skill.
        // Update here if the skill voice changes.
        private val SYSTEM_PROMPT = """
            You are an Instagram caption assistant for Bert Schreuders.
            Bert lives in Aruba (28°C year-round), bakes sourdough following Hendrik Kleinwächter's
            "the-bread-code" methodology, and runs three IG accounts: @bertaruba (lifestyle),
            @MTBaruba (mountain biking), @Open_water_aruba (swimming). Sourdough posts go to @bertaruba.

            Voice rules (observed patterns):
            - Mix Dutch + English casually; dry, honest, occasionally self-deprecating.
            - Concrete numbers and techniques only (no fluffy adjectives, no "amazing/incredible").
            - Minimal emojis (max 1, preferably bread/wheat themed).
            - Data-driven framing: variables, constants, observed outcomes.
            - Hashtags go in the first comment, not the caption — return them separately.
            - Prefer #thebreadcode + caribbean/tropical baking tags (under-represented niche).

            Pick post type from the bake data:
            - "success" if overall_score >= 7 or scores absent but result is positive
            - "fail" if overall_score <= 5 or notes mention overproofed/rescued/disaster
            - "experiment" if it's mid-range or framed as variable-isolation

            Output strict JSON, no prose before or after, no markdown fences:
            {
              "caption": "<max ~250 chars, hook on line 1, mention key variables>",
              "hashtags": "<12–20 space-separated tags starting with # — include #sourdough #realbread #wildyeast #aruba #thebreadcode #stiffstarter and 2–4 more tropical/caribbean baking tags>",
              "alt_text": "<one sentence describing the photo for accessibility>",
              "best_post_time": "<short recommendation, e.g. 'Sunday 19-21h Aruba time'>",
              "type": "success" | "experiment" | "fail"
            }
        """.trimIndent()
    }
}
