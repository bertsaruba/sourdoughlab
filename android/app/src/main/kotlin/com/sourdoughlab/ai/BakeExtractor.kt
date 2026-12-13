package com.sourdoughlab.ai

import com.sourdoughlab.data.db.entity.BakePrefill
import com.sourdoughlab.data.db.entity.FlourEntry
import com.sourdoughlab.data.db.entity.MessageEntity
import com.sourdoughlab.data.db.entity.StarterType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads a chat conversation and extracts bake parameters via Claude.
 * Returns a [BakePrefill] with only the fields that were mentioned.
 */
class BakeExtractor(private val client: ClaudeClient) {

    private val system = """
        You are extracting sourdough bake parameters from a planning conversation.
        Return ONLY a JSON object with any of these fields that were clearly mentioned (omit fields not discussed):
        - flourBreakdown: array of {"type": string, "grams": number}
        - hydrationPct: number (e.g. 70)
        - saltPct: number (e.g. 2)
        - starterType: "STIFF" or "LIQUID"
        - starterHydrationPct: number (e.g. 50)
        - inoculationPct: number (e.g. 5)
        - aliquotTargetPct: number (e.g. 50)
        - ambientTempC: number
        - fermentolyseMinutes: number
        - bulkMinutes: number
        - shapeMethod: string ("Boule", "Batard", "Pan loaf", "Fougasse", or as mentioned)
        - finalProofMinutes: number
        - ovenTempC: number
        - bakeMinutes: number
        - dutchOven: boolean
        - notes: string (one-sentence summary of the plan from the conversation)
        Return ONLY the JSON object, no markdown, no explanation.
    """.trimIndent()

    suspend fun extract(messages: List<MessageEntity>): BakePrefill {
        val conversation = messages.joinToString("\n") { msg ->
            val role = if (msg.role == "user") "User" else "Assistant"
            "$role: ${msg.content.ifBlank { "(photo)" }}"
        }
        val prompt = "Extract bake parameters from this conversation:\n\n$conversation"
        val raw = client.sendText(prompt, system = system).getOrNull() ?: return BakePrefill()
        return parsePrefill(raw)
    }

    private fun parsePrefill(raw: String): BakePrefill {
        return try {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            if (start == -1 || end == -1) return BakePrefill()
            val json = JSONObject(raw.substring(start, end + 1))

            val flourBreakdown = json.optJSONArray("flourBreakdown")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    val entry = arr.optJSONObject(i) ?: return@mapNotNull null
                    val type = entry.optString("type").ifBlank { return@mapNotNull null }
                    val grams = entry.optInt("grams", 0).takeIf { it > 0 } ?: return@mapNotNull null
                    FlourEntry(type, grams)
                }.takeIf { it.isNotEmpty() }
            }

            BakePrefill(
                flourBreakdown = flourBreakdown,
                hydrationPct = json.optDouble("hydrationPct").takeIf { !it.isNaN() },
                saltPct = json.optDouble("saltPct").takeIf { !it.isNaN() },
                starterType = when (json.optString("starterType")) {
                    "STIFF" -> StarterType.STIFF
                    "LIQUID" -> StarterType.LIQUID
                    else -> null
                },
                starterHydrationPct = json.optInt("starterHydrationPct", -1).takeIf { it > 0 },
                inoculationPct = json.optDouble("inoculationPct").takeIf { !it.isNaN() },
                aliquotTargetPct = json.optInt("aliquotTargetPct", -1).takeIf { it > 0 },
                ambientTempC = json.optDouble("ambientTempC").takeIf { !it.isNaN() },
                fermentolyseMinutes = json.optInt("fermentolyseMinutes", -1).takeIf { it > 0 },
                bulkMinutes = json.optInt("bulkMinutes", -1).takeIf { it > 0 },
                shapeMethod = json.optString("shapeMethod").ifBlank { null },
                finalProofMinutes = json.optInt("finalProofMinutes", -1).takeIf { it > 0 },
                ovenTempC = json.optInt("ovenTempC", -1).takeIf { it > 0 },
                bakeMinutes = json.optInt("bakeMinutes", -1).takeIf { it > 0 },
                dutchOven = if (json.has("dutchOven")) json.optBoolean("dutchOven") else null,
                notes = json.optString("notes").ifBlank { null },
            )
        } catch (e: Exception) {
            BakePrefill()
        }
    }
}
