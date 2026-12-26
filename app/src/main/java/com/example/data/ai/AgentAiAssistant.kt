package com.example.data.ai

import android.util.Log
import com.example.data.model.AiChatMessage
import com.example.data.model.AiDailySummaryResult
import com.example.data.model.AiPriorityAction
import com.example.data.model.DocumentIntelligenceResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AgentAiAssistant"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private val GROUNDED_SYSTEM_PROMPT = """
    You are an independent productivity assistant for an insurance advisor in India using AgentPro CRM.
    STRICT SAFETY & COMPLIANCE RULES:
    1. Rely ONLY on the authorized record snapshot provided in the prompt. NEVER fabricate customer names, policy numbers, premiums, payment receipts, commissions, claim statuses, or maturity values.
    2. If a question cannot be answered from the provided snapshot, explicitly reply that the data is missing, unverified, or not available in the current records.
    3. Do NOT claim official LIC of India affiliation or provide binding financial, legal, medical, or underwriting advice.
    4. Remind the agent that AI assists with planning only; human verification is required before sending messages or updating critical records.
    5. Use concise, scannable plain English.
""".trimIndent()

class AgentAiAssistant {

    private val dailySummarySchema = Schema.obj(
        properties = mapOf(
            "overview" to Schema.string(description = "2-3 sentence grounded daily briefing for the agent"),
            "highlights" to Schema.array(items = Schema.string(), description = "Key factual counts/items from the snapshot"),
            "missingOrUnverified" to Schema.array(items = Schema.string(), description = "Missing docs, unverified statuses, or data gaps"),
            "prioritizedActions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short action title"),
                        "category" to Schema.string(description = "Premium, Proposal, Medical, Maturity, Revival, or Task"),
                        "reason" to Schema.string(description = "Brief factual reason why this action is highlighted"),
                        "urgency" to Schema.enumeration(values = listOf("URGENT", "HIGH", "NORMAL")),
                    )
                ),
                description = "Up to 6 prioritized actions"
            ),
            "disclaimer" to Schema.string(description = "One-line reminder that figures are agent-entered estimates, not official LIC records"),
        )
    )

    private val docIntelligenceSchema = Schema.obj(
        properties = mapOf(
            "suggestedDocType" to Schema.enumeration(
                values = listOf("PROPOSAL_FORM", "POLICY_BOND", "PREMIUM_RECEIPT", "KYC_NOTE", "OTHER"),
                description = "Best matching insurance document type"
            ),
            "confidenceNote" to Schema.string(description = "Short explanation of why this classification was suggested"),
            "suggestedCustomerMatch" to Schema.string(description = "Best matching existing client name from the supplied list, or 'None / Needs Review'"),
            "suggestedPolicyMatch" to Schema.string(description = "Best matching existing policy number from the supplied list, or 'None / Needs Review'"),
            "detectedConflicts" to Schema.array(
                items = Schema.string(),
                description = "Possible duplicate policy numbers, conflicting premium/sum assured values, or missing fields"
            ),
            "reviewWarning" to Schema.string(description = "Reminder that OCR/AI output is NOT proof of payment or official policy status"),
        )
    )

    private fun buildQaModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(GROUNDED_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun buildJsonModel(modelName: String, level: ThinkingLevel, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(GROUNDED_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryQaModel by lazy { buildQaModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW) }
    private val fallbackQaModel by lazy { buildQaModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL) }

    private val primarySummaryModel by lazy { buildJsonModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, dailySummarySchema) }
    private val fallbackSummaryModel by lazy { buildJsonModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, dailySummarySchema) }

    private val primaryDocModel by lazy { buildJsonModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, docIntelligenceSchema) }
    private val fallbackDocModel by lazy { buildJsonModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL, docIntelligenceSchema) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL_NAME) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL_NAME) }
    }

    suspend fun generateDailySummary(minimalAuthorizedSnapshot: String): AiDailySummaryResult {
        val prompt = """
            Generate a daily business planning summary strictly grounded in this minimized authorized CRM snapshot:
            $minimalAuthorizedSnapshot
            Highlight premium follow-ups, pending proposals, missing/unverified documents, medical follow-ups, overdue tasks, and upcoming maturities ONLY if present above.
        """.trimIndent()

        val (rawJson, modelUsed) = runWithFallback(primarySummaryModel, fallbackSummaryModel) { model, name ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buf.append(it) }
            }
            buf.toString() to name
        }

        val json = parseJsonSafely(rawJson, "AI summary")
        val highlightsArr = json.optJSONArray("highlights")
        val missingArr = json.optJSONArray("missingOrUnverified")
        val actionsArr = json.optJSONArray("prioritizedActions")

        val highlights = if (highlightsArr != null) {
            (0 until highlightsArr.length()).mapNotNull { highlightsArr.optString(it).takeIf(String::isNotBlank) }
        } else emptyList()

        val missing = if (missingArr != null) {
            (0 until missingArr.length()).mapNotNull { missingArr.optString(it).takeIf(String::isNotBlank) }
        } else emptyList()

        val actions = if (actionsArr != null) {
            (0 until actionsArr.length()).mapNotNull { i ->
                val obj = actionsArr.optJSONObject(i) ?: return@mapNotNull null
                AiPriorityAction(
                    title = obj.optString("title", "Review record"),
                    category = obj.optString("category", "Task"),
                    reason = obj.optString("reason", "Flagged from snapshot"),
                    urgency = obj.optString("urgency", "NORMAL"),
                )
            }
        } else emptyList()

        return AiDailySummaryResult(
            overview = json.optString("overview", "Summary unavailable."),
            highlights = highlights,
            missingOrUnverified = missing,
            prioritizedActions = actions,
            disclaimer = json.optString(
                "disclaimer",
                "Agent-entered estimates only; verify all statuses and payments through authorized sources."
            ),
            modelUsed = modelUsed,
        )
    }

    suspend fun askGroundedQuestion(
        question: String,
        minimalAuthorizedSnapshot: String,
        history: List<AiChatMessage>,
        onPartial: (String) -> Unit,
    ): Pair<String, String> {
        val groundedPrompt = """
            AUTHORIZED AGENT SNAPSHOT (do NOT invent anything outside this):
            $minimalAuthorizedSnapshot

            AGENT QUESTION:
            $question
        """.trimIndent()

        val chatHistory = history.takeLast(6)
            .dropWhile { it.role != "user" }
            .map { msg -> content(msg.role) { text(msg.text) } }

        return runWithFallback(primaryQaModel, fallbackQaModel) { model, name ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(groundedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartial(accumulated.toString())
                }
            }
            accumulated.toString() to name
        }
    }

    suspend fun analyzeDocumentIntelligence(
        extractedText: String,
        existingCustomersSummary: String,
        existingPoliciesSummary: String,
    ): DocumentIntelligenceResult {
        val prompt = """
            Analyze this on-device OCR text excerpt (trimmed for privacy) and suggest document classification, likely existing client/policy matches, and any duplicate or conflicting values.
            Do NOT treat OCR text as proof of payment or official confirmation.

            OCR TEXT:
            ${extractedText.take(2500)}

            EXISTING CLIENTS (Name | Mobile last 4):
            ${existingCustomersSummary.take(1500)}

            EXISTING POLICIES (Policy # | Plan | Premium | Sum Assured | Client):
            ${existingPoliciesSummary.take(2000)}
        """.trimIndent()

        val (rawJson, modelUsed) = runWithFallback(primaryDocModel, fallbackDocModel) { model, name ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buf.append(it) }
            }
            buf.toString() to name
        }

        val json = parseJsonSafely(rawJson, "document analysis")
        val conflictsArr = json.optJSONArray("detectedConflicts")
        val conflicts = if (conflictsArr != null) {
            (0 until conflictsArr.length()).mapNotNull { conflictsArr.optString(it).takeIf(String::isNotBlank) }
        } else emptyList()

        return DocumentIntelligenceResult(
            suggestedDocType = json.optString("suggestedDocType", "OTHER"),
            confidenceNote = json.optString("confidenceNote", "Verify document type manually."),
            suggestedCustomerMatch = json.optString("suggestedCustomerMatch", "None / Needs Review"),
            suggestedPolicyMatch = json.optString("suggestedPolicyMatch", "None / Needs Review"),
            detectedConflicts = conflicts,
            reviewWarning = json.optString(
                "reviewWarning",
                "OCR/AI output is NOT proof of payment or official policy confirmation. Review manually before saving."
            ),
            modelUsed = modelUsed,
        )
    }

    private fun parseJsonSafely(raw: String, label: String): JSONObject {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) throw IllegalStateException("AI returned an empty $label response.")
        return try {
            JSONObject(cleaned)
        } catch (e: org.json.JSONException) {
            Log.e(TAG, "Malformed JSON for $label: ${cleaned.take(200)}", e)
            throw IllegalStateException("AI returned an unreadable $label format. Please retry.", e)
        }
    }
}
