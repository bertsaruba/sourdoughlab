package com.sourdoughlab.ai

import org.json.JSONObject

/**
 * Estimate aliquot rise % from a photo of the jar.
 *
 * Pre-condition: the photo should ideally show the marker line (where the
 * aliquot started) AND the current top of the dough in the jar. Without a
 * marker reference, the model has to guess — and it'll say so.
 *
 * Returns either an estimated % (Double) or an error string explaining what
 * was missing.
 */
class AliquotVision(private val claude: ClaudeClient = ClaudeClient()) {

    suspend fun estimate(
        imageBytes: ByteArray,
        imageMediaType: String,
        previousReadings: List<Pair<Double, Long>> = emptyList(),
    ): Result<Estimate> {
        val context = if (previousReadings.isEmpty()) "First reading for this bake."
        else "Previous readings: " + previousReadings.joinToString(", ") {
            "${it.first.toInt()}% (${it.second} min ago)"
        }

        val prompt = """
            $context

            Look at this aliquot jar photo and estimate the percentage rise
            from the original level. The original level is typically marked
            with tape or a rubber band; if you don't see a reference line,
            say so.

            Output strict JSON only, no prose:
            {
              "rise_pct": <number, integer 0-200>,
              "confidence": "low" | "medium" | "high",
              "notes": "<short observation about jar markings, dome shape, bubbles>"
            }
        """.trimIndent()

        val raw = claude.send(
            prompt = prompt,
            imageBytes = imageBytes,
            imageMediaType = imageMediaType,
            system = SYSTEM_PROMPT,
            maxTokens = 256,
        ).getOrElse { return Result.failure(it) }

        val cleaned = raw.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()

        return runCatching {
            val obj = JSONObject(cleaned)
            Estimate(
                risePct = obj.optDouble("rise_pct", -1.0).takeIf { it >= 0 }
                    ?: error("Model didn't return rise_pct"),
                confidence = obj.optString("confidence", "low"),
                notes = obj.optString("notes"),
            )
        }
    }

    data class Estimate(val risePct: Double, val confidence: String, val notes: String)

    companion object {
        private val SYSTEM_PROMPT = """
            You are a vision assistant for sourdough aliquot tracking. Aliquot jars
            are small straight-sided containers (often a 100ml jar) with a small
            sample of dough used to track bulk fermentation rise as a percentage.
            The starting level is usually marked with tape, a rubber band, or pen.

            You return strict JSON only — no prose, no markdown fences. If the photo
            doesn't show enough to estimate confidently, return low confidence and
            describe what's missing in notes.
        """.trimIndent()
    }
}
