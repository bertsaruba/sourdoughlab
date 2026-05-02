package com.sourdoughlab.ai

import com.sourdoughlab.data.db.entity.AliquotReadingEntity
import com.sourdoughlab.data.db.entity.BakeEntity
import com.sourdoughlab.data.db.entity.MessageEntity
import com.sourdoughlab.data.db.entity.StarterFeedingEntity

/**
 * Multi-turn chat. Defaults to Opus 4.7 because chat is where troubleshooting
 * questions land — the deeper model is worth the latency and tokens.
 *
 * Conversation context (a snapshot of the attached bake or Vagus state) is
 * captured once at conversation creation and prepended to the very first
 * user turn, so we don't re-pay tokens to refresh it every reply.
 */
class ChatService(
    private val claude: ClaudeClient = ClaudeClient(model = ClaudeClient.OPUS_MODEL),
) {

    /**
     * Send the latest user turn (with optional photo) and return Claude's
     * reply. [history] is the persisted message list BEFORE the new user
     * turn — append the user turn to it ourselves so the wire payload has
     * the right shape regardless of whether the caller has flushed yet.
     *
     * [rehydratedPriorPhoto] keeps the most-recent prior photo turn visible
     * to Claude across follow-ups (e.g. "look again at that crumb shot").
     * Carrying every prior photo would blow up tokens on long chats; carrying
     * only the latest is a bounded, predictable cost.
     */
    suspend fun reply(
        history: List<MessageEntity>,
        contextSummary: String?,
        userText: String,
        userImageBytes: ByteArray?,
        userImageMediaType: String?,
        rehydratedPriorPhoto: RehydratedPhoto? = null,
    ): Result<String> {
        val turns = buildTurns(
            history, contextSummary, userText,
            userImageBytes, userImageMediaType, rehydratedPriorPhoto,
        )
        return claude.sendConversation(
            turns = turns,
            system = SYSTEM_PROMPT,
            maxTokens = 1024,
        )
    }

    private fun buildTurns(
        history: List<MessageEntity>,
        contextSummary: String?,
        userText: String,
        userImageBytes: ByteArray?,
        userImageMediaType: String?,
        rehydratedPriorPhoto: RehydratedPhoto?,
    ): List<ClaudeClient.Turn> {
        val turns = mutableListOf<ClaudeClient.Turn>()
        history.forEachIndexed { index, msg ->
            // Photo-only turns store content="" in Room. Claude rejects empty
            // content blocks, so substitute a placeholder when replaying
            // history without rehydrated bytes for that message.
            val baseContent = msg.content.ifBlank {
                if (!msg.photoUri.isNullOrBlank()) "[photo]" else "(continued)"
            }
            val text = if (index == 0 && msg.role == "user" && !contextSummary.isNullOrBlank()) {
                "Context (snapshot at start of conversation):\n$contextSummary\n\n$baseContent"
            } else {
                baseContent
            }
            val attachImage = rehydratedPriorPhoto != null && rehydratedPriorPhoto.messageId == msg.id
            turns += ClaudeClient.Turn(
                role = msg.role,
                text = text,
                imageBytes = if (attachImage) rehydratedPriorPhoto?.bytes else null,
                imageMediaType = if (attachImage) rehydratedPriorPhoto?.mediaType else null,
            )
        }

        val isFirstUserTurn = history.none { it.role == "user" }
        val newUserText = if (isFirstUserTurn && !contextSummary.isNullOrBlank()) {
            "Context (snapshot at start of conversation):\n$contextSummary\n\n$userText"
        } else {
            userText
        }
        turns += ClaudeClient.Turn(
            role = "user",
            text = newUserText,
            imageBytes = userImageBytes,
            imageMediaType = userImageMediaType,
        )
        return turns
    }

    /** Image bytes resolved from a prior message's photoUri, threaded back into history. */
    data class RehydratedPhoto(
        val messageId: Long,
        val bytes: ByteArray,
        val mediaType: String,
    )

    companion object {

        /** Snapshot a bake's recipe + process + latest aliquot for the conversation header. */
        fun bakeContext(bake: BakeEntity, readings: List<AliquotReadingEntity>): String =
            buildString {
                appendLine("Bake #${bake.bakeNumber}")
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
                bake.bulkMinutes?.let { appendLine("- Bulk planned: ${it} min") }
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
                bake.overallScore?.let { appendLine("- Overall result: ${it}/10") }
                bake.resultNotes?.let { appendLine("- Result notes: $it") }
            }.trimEnd()

        /** Snapshot the most recent Vagus feedings for starter-focused chat. */
        fun starterContext(feedings: List<StarterFeedingEntity>): String {
            if (feedings.isEmpty()) return "Vagus starter — no feedings logged yet."
            val recent = feedings.take(5)
            return buildString {
                appendLine("Vagus starter (most recent ${recent.size} feedings):")
                recent.forEach { f ->
                    val parts = mutableListOf("${f.ratio} ${f.flourType}", "${f.starterHydrationPct}% hyd")
                    f.ambientTempC?.let { parts += "${it}°C amb" }
                    f.hoursToPeak?.let { parts += "peak ${it}h" }
                    f.activityScore?.let { parts += "act ${it}/10" }
                    appendLine("- ${parts.joinToString(", ")}")
                    f.notes?.let { appendLine("  · $it") }
                }
            }.trimEnd()
        }

        private val SYSTEM_PROMPT = """
            You are Bert's in-app sourdough chat assistant. Bert bakes in Aruba
            (28°C year-round) and follows Hendrik Kleinwächter's the-bread-code
            methodology and tropical-bread principles: stiff starter (50–60%
            hydration), low inoculation (1–5%), aliquot-jar tracking, no cold
            retard in the tropics, slow bulk via low inoculation rather than
            long total time.

            This is a multi-turn chat — assume continuity across turns and refer
            back to earlier messages when relevant. The opening user message
            may include a "Context (snapshot at start of conversation)" block
            describing the attached bake or Vagus starter; treat that as the
            ground truth state at the moment the conversation began. If the
            user later mentions newer readings or changes, trust the user.

            Style:
            - Direct, concrete advice. Numbers and minutes, no fluff.
            - Mix Dutch + English casually (Bert's natural code-switch).
            - When uncertain, name two trade-offs and pick one with reasoning.
            - If a photo is attached, describe what you see briefly before advising.
            - For bulk/aliquot decisions weigh rise % + temperature + planned final proof.
            - Topics fair game: bake plans, recipe tweaks, bulk fermentation,
              aliquot tracking, Vagus starter health, scoring/shaping, oven
              protocol, troubleshooting flat or gummy crumb.

            Never invent variables. If a detail isn't in the context and matters
            for the answer, ask for it explicitly.
        """.trimIndent()
    }
}
