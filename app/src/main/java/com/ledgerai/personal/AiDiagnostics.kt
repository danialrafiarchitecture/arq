package com.ledgerai.personal

/** Privacy-safe telemetry for AI routing, model backend, token budget, and tool orchestration.
 *  Never stores raw prompts, financial amounts, account names, or model output text. */
data class AiTurnDiagnostics(
    val timestampMs: Long,
    val route: String,
    val arbitratedIntent: String,
    val modelId: String,
    val backend: String,
    val modelInstalled: Boolean,
    val contextTokensRequested: Int,
    val outputBudgetTokens: Int,
    val thinkingEnabled: Boolean,
    val initMs: Long,
    val generationMs: Long,
    val toolCalls: List<String>,
    val fallbackReason: String? = null
)

object AiDiagnostics {
    private const val MAX_HISTORY = 50
    private val lock = Any()
    private val buffer = ArrayDeque<AiTurnDiagnostics>(MAX_HISTORY)

    fun record(entry: AiTurnDiagnostics) {
        val safeEntry = entry.copy(
            route = entry.route.take(64),
            arbitratedIntent = entry.arbitratedIntent.take(64),
            modelId = entry.modelId.take(48),
            backend = entry.backend.take(24),
            toolCalls = entry.toolCalls.map { it.take(48) }.take(16),
            fallbackReason = entry.fallbackReason?.take(80)
        )
        synchronized(lock) {
            if (buffer.size >= MAX_HISTORY) buffer.removeFirst()
            buffer.addLast(safeEntry)
        }
    }

    fun latest(): AiTurnDiagnostics? = synchronized(lock) { buffer.lastOrNull() }

    fun history(): List<AiTurnDiagnostics> = synchronized(lock) { buffer.toList() }

    fun clear() {
        synchronized(lock) { buffer.clear() }
    }
}
