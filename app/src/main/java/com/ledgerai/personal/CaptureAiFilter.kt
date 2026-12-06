package com.ledgerai.personal

import android.content.Context
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class CaptureAiVerdict {
    TRANSACTION,
    PROMO_OR_NOISE,
    UNCERTAIN
}

data class CaptureAiResult(
    val verdict: CaptureAiVerdict,
    val kind: String = "",
    val amount: Long = 0L,
    val merchant: String = "",
    val category: String = "",
    val suggestedAccountId: String = "",
    val reason: String = ""
)

data class CaptureAiBatchSummary(
    val processed: Int = 0,
    val refinedTransactions: Int = 0,
    val filteredPromos: Int = 0,
    val uncertain: Int = 0,
    val skippedReason: String = ""
)

data class CaptureAiMeta(
    val candidateId: String,
    val rawText: String = "",
    val source: String = "",
    val aiRefined: Boolean = false,
    val aiVerdict: String = "",
    val aiReason: String = "",
    val aiSuggestedAccountId: String = "",
    val aiSuggestedCategory: String = "",
    val previousState: String = "NEEDS_REVIEW",
    val userRestored: Boolean = false,
    val updatedAt: Long = 0L
)

/**
 * Encrypted local metadata sidecar for Tier 2 foreground AI refinement.
 * Uses SQLCipher Vault key + AES-256-GCM so Room DB stays on v14 with zero schema changes.
 */
internal object CaptureAiMetaStore {
    private val json = Gson()
    private val type = object : TypeToken<Map<String, CaptureAiMeta>>() {}.type
    private val fileLock = Any()
    private val sensitive = Regex(
        "(?i)\\b(otp|one.time.password|verification code|kode (?:verifikasi|otp|keamanan)|security code|password|kata sandi|pin|cvv|cvc)\\b"
    )
    private var cachedKey: SecretKeySpec? = null

    private fun metaFile(context: Context) = File(context.noBackupFilesDir, "capture-ai-meta.enc")

    private fun keySpecLocked(context: Context): SecretKeySpec =
        cachedKey ?: SecretKeySpec(Vault.key(context), "AES").also { cachedKey = it }

    fun recordRawText(context: Context, candidateId: String, event: CapturedEvent) {
        val merged = listOf(event.title.trim(), event.text.trim())
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1024)
        if (merged.isBlank() || sensitive.containsMatchIn(merged) || merged.contains("content hidden", true)) return
        synchronized(fileLock) {
            val map = readLocked(context).toMutableMap()
            val prev = map[candidateId]
            val now = System.currentTimeMillis()
            map[candidateId] = (prev ?: CaptureAiMeta(candidateId = candidateId)).copy(
                rawText = merged,
                source = event.source,
                updatedAt = now
            )
            trimLocked(map)
            writeLocked(context, map)
        }
    }

    fun all(context: Context): Map<String, CaptureAiMeta> = synchronized(fileLock) {
        readLocked(context)
    }

    fun get(context: Context, candidateId: String): CaptureAiMeta? = synchronized(fileLock) {
        readLocked(context)[candidateId]
    }

    fun markRefined(
        context: Context,
        candidateId: String,
        verdict: CaptureAiVerdict,
        reason: String,
        suggestedAccountId: String,
        suggestedCategory: String,
        previousState: String
    ) {
        synchronized(fileLock) {
            val map = readLocked(context).toMutableMap()
            val prev = map[candidateId] ?: CaptureAiMeta(candidateId = candidateId)
            map[candidateId] = prev.copy(
                aiRefined = true,
                aiVerdict = verdict.name,
                aiReason = reason.take(240),
                aiSuggestedAccountId = suggestedAccountId,
                aiSuggestedCategory = suggestedCategory,
                previousState = if (verdict == CaptureAiVerdict.PROMO_OR_NOISE) previousState else prev.previousState,
                userRestored = false,
                updatedAt = System.currentTimeMillis()
            )
            trimLocked(map)
            writeLocked(context, map)
        }
    }

    fun markUserRestored(context: Context, candidateId: String) {
        synchronized(fileLock) {
            val map = readLocked(context).toMutableMap()
            val prev = map[candidateId] ?: CaptureAiMeta(candidateId = candidateId)
            map[candidateId] = prev.copy(
                aiRefined = true,
                aiVerdict = CaptureAiVerdict.UNCERTAIN.name,
                aiReason = "",
                userRestored = true,
                updatedAt = System.currentTimeMillis()
            )
            writeLocked(context, map)
        }
    }

    fun resetForRerun(context: Context, candidateIds: Collection<String>) {
        if (candidateIds.isEmpty()) return
        synchronized(fileLock) {
            val map = readLocked(context).toMutableMap()
            var changed = false
            for (id in candidateIds) {
                val prev = map[id] ?: continue
                if (prev.aiRefined && !prev.userRestored) {
                    map[id] = prev.copy(aiRefined = false, aiVerdict = "", aiReason = "", updatedAt = System.currentTimeMillis())
                    changed = true
                }
            }
            if (changed) writeLocked(context, map)
        }
    }

    fun prune(context: Context, validCandidateIds: Set<String>) {
        synchronized(fileLock) {
            val map = readLocked(context).toMutableMap()
            val before = map.size
            map.keys.retainAll(validCandidateIds)
            if (map.size != before) writeLocked(context, map)
        }
    }

    private fun trimLocked(map: MutableMap<String, CaptureAiMeta>) {
        if (map.size <= 250) return
        val keep = map.entries.sortedByDescending { it.value.updatedAt }.take(200).map { it.key }.toSet()
        map.keys.retainAll(keep)
    }

    private fun readLocked(context: Context): Map<String, CaptureAiMeta> = runCatching {
        val file = metaFile(context)
        if (!file.isFile) return@runCatching emptyMap()
        val raw = file.readBytes()
        if (raw.size < 13) return@runCatching emptyMap()
        val iv = raw.copyOfRange(0, 12)
        val ciphertext = raw.copyOfRange(12, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keySpecLocked(context), GCMParameterSpec(128, iv))
        val plaintext = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        json.fromJson<Map<String, CaptureAiMeta>>(plaintext, type).orEmpty()
    }.getOrDefault(emptyMap())

    private fun writeLocked(context: Context, map: Map<String, CaptureAiMeta>) = runCatching {
        val file = metaFile(context)
        if (map.isEmpty()) {
            file.delete()
            return@runCatching
        }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpecLocked(context), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(json.toJson(map).toByteArray(Charsets.UTF_8))
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeBytes(iv + encrypted)
        if (!tmp.renameTo(file)) {
            file.writeBytes(iv + encrypted)
            tmp.delete()
        }
    }
}

data class BatchTriageItem(
    val index: Int,
    val candidateId: String,
    val sourceLabel: String,
    val evidenceText: String,
    val bindingAccountId: String
)

private data class PendingBatchItem(
    val candidate: CaptureCandidate,
    val item: BatchTriageItem
)

/**
 * Tier 2 foreground-only local Gemma classifier & extractor for notification capture candidates.
 * Runs exclusively in foreground when the user views Notifications or taps AI refine, then releases immediately.
 */
object CaptureAiFilter {
    private const val MAX_AI_BATCH = 4
    private const val MAX_FAST_BATCH = 24
    private const val AI_BATCH_TIMEOUT_MS = 25_000L
    private val validKinds = listOf("Expense", "Income", "Transfer", "Refund")
    private val genericMerchantPlaceholders = setOf(
        "notification", "transaksi", "pembayaran", "transfer", "payment", "pending"
    )
    private val ambiguousReasonCues = listOf(
        "unconfirmed", "ambiguous", "missing", "conflict", "review type"
    )
    private val borderlinePromoCueRegex = Regex(
        "(?i)(?:\\b(?:promo|voucher|diskon|cashback|klaim|kupon|jatuh tempo|segera bayar|belum lunas|limit|disetujui|hadiah|bonus|poin|otp|login|e-?statement|syarat|undang|gratis|menang|undian)\\b|(?<![\\p{L}\\p{N}])s\\s*&\\s*k(?![\\p{L}\\p{N}])|\\bcicilan\\s+0%)"
    )

    private val responseSchema: Map<String, Any> = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "verdict" to mapOf("type" to "string", "enum" to listOf("TRANSACTION", "PROMO_OR_NOISE", "UNCERTAIN")),
            "kind" to mapOf("type" to "string", "enum" to listOf("", "Expense", "Income", "Transfer", "Refund")),
            "amount" to mapOf("type" to "integer", "minimum" to 0),
            "merchant" to mapOf("type" to "string"),
            "category" to mapOf("type" to "string"),
            "suggested_account" to mapOf("type" to "string"),
            "reason" to mapOf("type" to "string")
        ),
        "required" to listOf("verdict", "kind", "amount", "merchant", "category", "suggested_account", "reason"),
        "additionalProperties" to false
    )

    fun buildPrompt(
        candidateText: String,
        sourceLabel: String,
        accounts: List<Account>,
        categories: List<Category>,
        bindingAccountId: String
    ): Pair<String, String> {
        val system = """
            You are an on-device Indonesian and English financial notification classifier.
            Decide whether a captured notification is an actual completed/pending financial TRANSACTION, PROMO_OR_NOISE, or UNCERTAIN.

            Classification rules:
            1. Classify as PROMO_OR_NOISE for marketing promos, discounts, voucher/kupon claims, cashback offers ("cashback hingga", "berhasil dibuka"), credit/loan limit approvals ("berhasil disetujui", "limit hingga"), bill due-date reminders ("akan jatuh tempo", "segera bayar", "belum lunas", "e-statement tersedia"), OTP/PIN/verification codes, login/new-device alerts, or maintenance/app update notices — EVEN IF the text contains "berhasil", "diterima", or an "Rp" amount.
            2. Classify as TRANSACTION only for genuine monetary movements (payment, QRIS, debit, transfer, top-up, incoming funds, refund).
            3. Classify as UNCERTAIN if you cannot tell reliably.
            4. For PROMO_OR_NOISE, set kind="", amount=0, merchant="", category="", suggested_account="".
            5. For TRANSACTION:
               - kind: one of Expense, Income, Transfer, Refund.
               - amount: whole Rupiah integer (e.g. 35000 for Rp35.000). Use 0 if unknown or non-IDR.
               - merchant: clean merchant or counterparty name without trailing dates, reference IDs, or balance text.
               - category: exact name from the provided user categories list, or "" if unsure.
               - suggested_account: ONLY output an account name/id if that exact account/bank/e-wallet literally appears in the notification text OR matches the user's explicit bound account. NEVER infer an account solely from the source app name. Otherwise "".
            6. Output ONLY a single valid JSON object matching:
               {"verdict":"TRANSACTION|PROMO_OR_NOISE|UNCERTAIN","kind":"Expense|Income|Transfer|Refund","amount":0,"merchant":"","category":"","suggested_account":"","reason":""}
        """.trimIndent()

        val activeCategories = categories.filter { !it.archived }
        val expenseCats = activeCategories.filter { it.group != "Income" }.joinToString(", ") { it.name }.ifBlank { "none" }
        val incomeCats = activeCategories.filter { it.group == "Income" }.joinToString(", ") { it.name }.ifBlank { "none" }
        val accountLines = if (accounts.isEmpty()) "none" else accounts.joinToString("; ") { a ->
            val provider = a.provider.takeIf { it.isNotBlank() }?.let { ", provider=$it" }.orEmpty()
            "${a.name} (id=${a.id}, type=${a.type}$provider)"
        }
        val boundText = accounts.firstOrNull { it.id == bindingAccountId }?.let { "${it.name} (id=${it.id})" } ?: "none"

        val user = """
            Source app: ${sourceLabel.ifBlank { "Unknown" }}
            Explicit user bound account: $boundText
            User accounts: $accountLines
            Expense/Refund categories: $expenseCats
            Income categories: $incomeCats
            Notification text: ${candidateText.replace(Regex("\\s+"), " ").trim().take(1024)}
        """.trimIndent()

        return system to user
    }

    fun parseVerdict(
        rawJson: String,
        accounts: List<Account>,
        categories: List<Category>,
        evidenceText: String,
        bindingAccountId: String
    ): CaptureAiResult {
        val jsonSlice = extractJsonObject(rawJson)
            ?: return CaptureAiResult(CaptureAiVerdict.UNCERTAIN, reason = "Unparseable AI response")
        val obj = runCatching { JsonParser.parseString(jsonSlice).asJsonObject }.getOrNull()
            ?: return CaptureAiResult(CaptureAiVerdict.UNCERTAIN, reason = "Invalid JSON object")

        val rawVerdict = obj.stringOrEmpty("verdict").trim().uppercase()
        val verdict = when {
            rawVerdict == "TRANSACTION" -> CaptureAiVerdict.TRANSACTION
            rawVerdict in setOf("PROMO_OR_NOISE", "PROMO", "NOISE", "SPAM") -> CaptureAiVerdict.PROMO_OR_NOISE
            else -> CaptureAiVerdict.UNCERTAIN
        }
        val reason = obj.stringOrEmpty("reason").replace(Regex("\\s+"), " ").trim().take(200)

        if (verdict == CaptureAiVerdict.PROMO_OR_NOISE) {
            return CaptureAiResult(
                verdict = CaptureAiVerdict.PROMO_OR_NOISE,
                reason = reason
            )
        }

        val rawKind = obj.stringOrEmpty("kind").trim()
        val kind = validKinds.firstOrNull { it.equals(rawKind, ignoreCase = true) }.orEmpty()

        val amount = parseWholeRupiahToHundredths(obj)
        val merchant = sanitizeMerchant(obj.stringOrEmpty("merchant"))
        val category = resolveCategory(obj.stringOrEmpty("category"), kind, categories)
        val rawSuggestedAccount = obj.stringOrEmpty("suggested_account")
            .ifBlank { obj.stringOrEmpty("suggestedAccountId") }
        val suggestedAccountId = resolveAccountWithInvariant(rawSuggestedAccount, accounts, evidenceText, bindingAccountId)

        return CaptureAiResult(
            verdict = verdict,
            kind = kind,
            amount = amount,
            merchant = merchant,
            category = category,
            suggestedAccountId = suggestedAccountId,
            reason = reason
        )
    }

    private fun selectFastPack(ai: LocalAi): AiModelPack =
        if (ai.installed(AiModels.quality)) AiModels.quality else ai.model

    fun hasBorderlinePromoCue(evidenceText: String): Boolean =
        evidenceText.isNotBlank() && borderlinePromoCueRegex.containsMatchIn(evidenceText)

    fun needsAiTriage(candidate: CaptureCandidate, entry: Entry?, evidenceText: String): Boolean {
        if (candidate.state != "NEEDS_REVIEW") return true
        if (entry == null) return true
        if (entry.type !in validKinds) return true
        if (entry.amount <= 0L) return true
        val cleanMerchant = sanitizeMerchant(entry.merchant)
        if (cleanMerchant.length < 2 || cleanMerchant.lowercase() in genericMerchantPlaceholders) return true
        val reasonLower = candidate.reason.lowercase()
        if (ambiguousReasonCues.any { reasonLower.contains(it) }) return true
        return hasBorderlinePromoCue(evidenceText)
    }

    fun deterministicEnrich(
        entry: Entry,
        evidenceText: String,
        accounts: List<Account>,
        categories: List<Category>,
        rules: List<Rule>,
        bindingAccountId: String
    ): Entry {
        val nextCategory = if (entry.type == "Transfer") {
            entry.category
        } else {
            val ruleCat = matchRuleCategory(entry.merchant, entry.type, rules, categories)
            val fallbackCat = if (ruleCat.isBlank()) {
                resolveCategory(Finance.category(entry.merchant, rules), entry.type, categories)
            } else {
                ""
            }
            ruleCat.ifBlank { fallbackCat }.ifBlank { entry.category }
        }
        val nextAccount = entry.account.ifBlank {
            resolveUniqueEvidenceAccount(accounts, evidenceText, bindingAccountId)
        }
        return entry.copy(category = nextCategory, account = nextAccount)
    }

    fun buildBatchPrompt(
        items: List<BatchTriageItem>,
        categories: List<Category>
    ): Pair<String, String> {
        val system = """
            Classify each numbered financial notification. Output ONLY one line per item, no extra text:
            #N|PROMO|<short reason>
            #N|TX|<Expense/Income/Transfer/Refund>|<category or empty>|<clean merchant>
            #N|UNSURE|<short reason>
            PROMO = ads, vouchers, cashback offers, loan/limit approvals, due-date reminders, OTP, login alerts.
            TX = real completed/pending payment, transfer, top-up, incoming funds, or refund.
        """.trimIndent()

        val activeCategories = categories.filter { !it.archived }
            .joinToString(", ") { it.name }
            .ifBlank { "none" }
        val itemLines = items.joinToString("\n") { item ->
            val collapsed = item.evidenceText.replace(Regex("\\s+"), " ").trim().take(160)
            val source = item.sourceLabel.ifBlank { "Unknown" }
            "#${item.index} [$source] $collapsed"
        }
        val user = if (itemLines.isBlank()) {
            "Categories: $activeCategories"
        } else {
            "Categories: $activeCategories\n$itemLines"
        }
        return system to user
    }

    fun parseBatchVerdicts(
        rawOutput: String,
        items: List<BatchTriageItem>,
        accounts: List<Account>,
        categories: List<Category>
    ): Map<String, CaptureAiResult> {
        val itemsByIndex = items.associateBy { it.index }
        val results = mutableMapOf<String, CaptureAiResult>()
        val cleaned = rawOutput
            .replace(Regex("(?is)```[a-z]*"), "")
            .replace("```", "")
        val lineRegex = Regex("^\\s*(?:[-*•]\\s*)?#(\\d+)\\s*\\|\\s*(.+)$")

        for (line in cleaned.lineSequence()) {
            val match = lineRegex.matchEntire(line) ?: continue
            val index = match.groupValues[1].toIntOrNull() ?: continue
            val item = itemsByIndex[index] ?: continue
            val parts = match.groupValues[2].split("|").map { it.trim() }
            val tag = parts.getOrNull(0)?.uppercase().orEmpty()
            val parsed = when (tag) {
                "PROMO", "PROMO_OR_NOISE", "NOISE", "SPAM" -> {
                    val reason = parts.drop(1).joinToString(" ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .take(200)
                    CaptureAiResult(verdict = CaptureAiVerdict.PROMO_OR_NOISE, reason = reason)
                }
                "TX", "TRANSACTION" -> {
                    val rawKind = parts.getOrNull(1).orEmpty()
                    val kind = validKinds.firstOrNull { it.equals(rawKind, ignoreCase = true) }.orEmpty()
                    val category = resolveCategory(parts.getOrNull(2).orEmpty(), kind, categories)
                    val merchant = sanitizeMerchant(parts.drop(3).joinToString(" "))
                    val suggestedAccountId = resolveUniqueEvidenceAccount(
                        accounts = accounts,
                        evidenceText = item.evidenceText,
                        bindingAccountId = item.bindingAccountId
                    )
                    CaptureAiResult(
                        verdict = CaptureAiVerdict.TRANSACTION,
                        kind = kind,
                        merchant = merchant,
                        category = category,
                        suggestedAccountId = suggestedAccountId
                    )
                }
                "UNSURE", "UNCERTAIN" -> {
                    val reason = parts.drop(1).joinToString(" ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .take(200)
                    CaptureAiResult(verdict = CaptureAiVerdict.UNCERTAIN, reason = reason)
                }
                else -> continue
            }
            results[item.candidateId] = parsed
        }

        for (item in items) {
            results.putIfAbsent(
                item.candidateId,
                CaptureAiResult(CaptureAiVerdict.UNCERTAIN, reason = "No valid AI triage line")
            )
        }
        return results
    }

    suspend fun pendingUnrefinedCount(context: Context, db: LedgerDatabase): Int = withContext(Dispatchers.IO) {
        val meta = CaptureAiMetaStore.all(context)
        val candidates = db.capture().allCandidates()
        candidates.count { isEligiblePending(it, meta[it.id]) }
    }

    suspend fun refinePendingBatch(
        context: Context,
        db: LedgerDatabase,
        ai: LocalAi,
        accounts: List<Account>,
        categories: List<Category>,
        rules: List<Rule>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): CaptureAiBatchSummary {
        val repo = CaptureRepository(db)
        val allCandidates = withContext(Dispatchers.IO) { repo.dao.allCandidates() }
        withContext(Dispatchers.IO) { CaptureAiMetaStore.prune(context, allCandidates.map { it.id }.toSet()) }

        val metaMap = withContext(Dispatchers.IO) { CaptureAiMetaStore.all(context) }
        val eligible = allCandidates
            .filter { isEligiblePending(it, metaMap[it.id]) }
            .sortedByDescending { it.updatedAt }

        if (eligible.isEmpty()) {
            return CaptureAiBatchSummary()
        }

        var processed = 0
        var refinedTransactions = 0
        var filteredPromos = 0
        var uncertain = 0
        var fastCount = 0
        val ambiguous = mutableListOf<PendingBatchItem>()

        // Step A: deterministic fast pass (<5ms, zero AI) for clear Tier 1 transactions.
        for (candidate in eligible) {
            if (fastCount >= MAX_FAST_BATCH && ambiguous.size >= MAX_AI_BATCH) break

            val evidence = withContext(Dispatchers.IO) { repo.dao.evidenceFor(candidate.id) }
            val primarySource = evidence.firstOrNull()?.source.orEmpty()
            val sourceLabel = CaptureSources.label(primarySource)
            val binding = withContext(Dispatchers.IO) {
                primarySource.takeIf { it.isNotBlank() }?.let { repo.dao.binding(it) }
            }
            val bindingAccountId = binding?.account.orEmpty()
            val draftEntry = runCatching { repo.entry(candidate) }.getOrNull()
            val evidenceText = metaMap[candidate.id]?.rawText?.takeIf { it.isNotBlank() }
                ?: synthesizeFallbackText(candidate, draftEntry, evidence)

            if (!needsAiTriage(candidate, draftEntry, evidenceText)) {
                if (fastCount < MAX_FAST_BATCH && draftEntry != null) {
                    val enriched = deterministicEnrich(
                        entry = draftEntry,
                        evidenceText = evidenceText,
                        accounts = accounts,
                        categories = categories,
                        rules = rules,
                        bindingAccountId = bindingAccountId
                    )
                    withContext(Dispatchers.IO) {
                        val latest = repo.resolve(candidate.id)
                        if (latest != null && !latest.edited && latest.entryId.isBlank() &&
                            latest.state in listOf("NEEDS_REVIEW", "CONFLICT")
                        ) {
                            repo.applyAiEnrichment(latest.id, enriched)
                        }
                        CaptureAiMetaStore.markRefined(
                            context = context,
                            candidateId = candidate.id,
                            verdict = CaptureAiVerdict.TRANSACTION,
                            reason = "Terverifikasi cepat",
                            suggestedAccountId = enriched.account,
                            suggestedCategory = enriched.category,
                            previousState = candidate.state
                        )
                    }
                    fastCount++
                    refinedTransactions++
                    processed++
                }
            } else if (ambiguous.size < MAX_AI_BATCH) {
                ambiguous += PendingBatchItem(
                    candidate = candidate,
                    item = BatchTriageItem(
                        index = ambiguous.size + 1,
                        candidateId = candidate.id,
                        sourceLabel = sourceLabel,
                        evidenceText = evidenceText,
                        bindingAccountId = bindingAccountId
                    )
                )
            }
        }

        // Step B: single-shot Gemma batch triage on ambiguous items only.
        if (ambiguous.isEmpty()) {
            return CaptureAiBatchSummary(
                processed = processed,
                refinedTransactions = refinedTransactions,
                filteredPromos = filteredPromos,
                uncertain = uncertain
            )
        }
        if (!ai.installed()) {
            return CaptureAiBatchSummary(
                processed = processed,
                refinedTransactions = refinedTransactions,
                filteredPromos = filteredPromos,
                uncertain = uncertain,
                skippedReason = "Model not installed"
            )
        }
        if (!AiThermalPolicy.allowsAutomaticTask(AiBenchmark.thermal(context))) {
            return CaptureAiBatchSummary(
                processed = processed,
                refinedTransactions = refinedTransactions,
                filteredPromos = filteredPromos,
                uncertain = uncertain,
                skippedReason = "Thermal limit"
            )
        }

        val pack = selectFastPack(ai)
        val activityLabel = v6Text("Menyaring notifikasi", "Sorting notifications")
        val activityDetail = v6Text(
            "${pack.name} · ${ambiguous.size} notifikasi",
            "${pack.name} · ${ambiguous.size} notifications"
        )
        val (sys, usr) = buildBatchPrompt(ambiguous.map { it.item }, categories)

        try {
            withContext(Dispatchers.Main) { onProgress(0, ambiguous.size) }
            ai.beginActivity(
                label = activityLabel,
                detail = activityDetail,
                progress = 0 to ambiguous.size
            )

            val rawOutput = try {
                withTimeout(AI_BATCH_TIMEOUT_MS) {
                    ai.infer(
                        system = sys,
                        input = usr,
                        thinking = false,
                        outputTokens = (ambiguous.size * 36).coerceIn(64, 180),
                        localizeProse = false,
                        structured = true,
                        responseSchema = null,
                        preferredPack = pack,
                        activityLabel = activityLabel
                    )
                }
            } catch (_: TimeoutCancellationException) {
                null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }

            if (rawOutput == null) {
                uncertain += ambiguous.size
                processed += ambiguous.size
            } else {
                val verdicts = parseBatchVerdicts(
                    rawOutput = rawOutput,
                    items = ambiguous.map { it.item },
                    accounts = accounts,
                    categories = categories
                )
                for (pending in ambiguous) {
                    val candidate = pending.candidate
                    val parsed = verdicts[candidate.id]
                        ?: CaptureAiResult(CaptureAiVerdict.UNCERTAIN, reason = "No valid AI triage line")
                    when (parsed.verdict) {
                        CaptureAiVerdict.PROMO_OR_NOISE -> {
                            val applied = withContext(Dispatchers.IO) {
                                repo.applyAiPromoFilter(candidate.id, parsed.reason)
                            }
                            if (applied) {
                                withContext(Dispatchers.IO) {
                                    CaptureAiMetaStore.markRefined(
                                        context = context,
                                        candidateId = candidate.id,
                                        verdict = CaptureAiVerdict.PROMO_OR_NOISE,
                                        reason = parsed.reason,
                                        suggestedAccountId = "",
                                        suggestedCategory = "",
                                        previousState = candidate.state
                                    )
                                    CaptureNotifications.cancel(context, candidate.id)
                                }
                                filteredPromos++
                            } else {
                                withContext(Dispatchers.IO) {
                                    CaptureAiMetaStore.markRefined(
                                        context = context,
                                        candidateId = candidate.id,
                                        verdict = CaptureAiVerdict.UNCERTAIN,
                                        reason = parsed.reason,
                                        suggestedAccountId = "",
                                        suggestedCategory = "",
                                        previousState = candidate.state
                                    )
                                }
                                uncertain++
                            }
                        }

                        CaptureAiVerdict.TRANSACTION -> {
                            withContext(Dispatchers.IO) {
                                val latest = repo.resolve(candidate.id)
                                if (latest != null && !latest.edited && latest.entryId.isBlank() &&
                                    latest.state in listOf("NEEDS_REVIEW", "CONFLICT")
                                ) {
                                    val row = repo.entry(latest)
                                    val nextType = when {
                                        row.type in listOf("Unknown", "") && parsed.kind.isNotBlank() -> parsed.kind
                                        parsed.kind.isNotBlank() && latest.reason == "Transaction type is unconfirmed" -> parsed.kind
                                        else -> row.type
                                    }
                                    val nextAmount = if (row.amount <= 0L && parsed.amount > 0L) parsed.amount else row.amount
                                    val nextMerchant = parsed.merchant.ifBlank { row.merchant }
                                    val ruleCat = matchRuleCategory(nextMerchant, nextType, rules, categories)
                                    val nextCategory = when {
                                        nextType == "Transfer" -> row.category
                                        ruleCat.isNotBlank() -> ruleCat
                                        parsed.category.isNotBlank() -> parsed.category
                                        else -> row.category
                                    }
                                    val nextAccount = row.account.ifBlank { parsed.suggestedAccountId }
                                    val updatedRow = row.copy(
                                        type = nextType,
                                        amount = nextAmount,
                                        merchant = nextMerchant,
                                        category = nextCategory,
                                        account = nextAccount
                                    )
                                    repo.applyAiEnrichment(latest.id, updatedRow)
                                }
                                CaptureAiMetaStore.markRefined(
                                    context = context,
                                    candidateId = candidate.id,
                                    verdict = CaptureAiVerdict.TRANSACTION,
                                    reason = parsed.reason,
                                    suggestedAccountId = parsed.suggestedAccountId,
                                    suggestedCategory = parsed.category,
                                    previousState = candidate.state
                                )
                            }
                            refinedTransactions++
                        }

                        CaptureAiVerdict.UNCERTAIN -> {
                            withContext(Dispatchers.IO) {
                                CaptureAiMetaStore.markRefined(
                                    context = context,
                                    candidateId = candidate.id,
                                    verdict = CaptureAiVerdict.UNCERTAIN,
                                    reason = parsed.reason,
                                    suggestedAccountId = "",
                                    suggestedCategory = "",
                                    previousState = candidate.state
                                )
                            }
                            uncertain++
                        }
                    }
                    processed++
                }
            }
            withContext(Dispatchers.Main) { onProgress(ambiguous.size, ambiguous.size) }
        } finally {
            withContext(NonCancellable) {
                runCatching { ai.endActivity() }
                runCatching { ai.release() }
            }
        }

        return CaptureAiBatchSummary(
            processed = processed,
            refinedTransactions = refinedTransactions,
            filteredPromos = filteredPromos,
            uncertain = uncertain
        )
    }

    private fun isEligiblePending(candidate: CaptureCandidate, meta: CaptureAiMeta?): Boolean =
        candidate.redirect.isBlank() &&
            candidate.entryId.isBlank() &&
            candidate.state in listOf("NEEDS_REVIEW", "CONFLICT") &&
            meta?.aiRefined != true &&
            meta?.userRestored != true

    private fun synthesizeFallbackText(
        candidate: CaptureCandidate,
        entry: Entry?,
        evidence: List<CaptureEvidence>
    ): String {
        val parts = buildList {
            if (entry != null) {
                if (entry.type.isNotBlank() && entry.type != "Unknown") add(entry.type)
                if (entry.amount > 0L) add("Rp${entry.amount / 100L}")
                if (entry.merchant.isNotBlank()) add(entry.merchant)
            }
            evidence.forEach { ev ->
                if (ev.status.isNotBlank()) add(ev.status)
                if (ev.reference.isNotBlank()) add("Ref ${ev.reference}")
            }
            if (candidate.reason.isNotBlank()) add(candidate.reason)
        }
        return parts.distinct().joinToString(" · ").ifBlank { "Pending capture candidate" }
    }

    private fun extractJsonObject(raw: String): String? {
        if (raw.isBlank()) return null
        val fenced = Regex("(?is)```(?:json)?\\s*(\\{.*?})\\s*```").find(raw)?.groupValues?.get(1)
        val source = fenced ?: raw
        var depth = 0
        var start = -1
        var inString = false
        var escaped = false
        for (i in source.indices) {
            val ch = source[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) start = i
                    depth++
                }
                '}' -> {
                    if (depth > 0) {
                        depth--
                        if (depth == 0 && start >= 0) {
                            return source.substring(start, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    private fun JsonObject.stringOrEmpty(key: String): String {
        val el = get(key) ?: return ""
        if (el.isJsonNull || !el.isJsonPrimitive) return ""
        return runCatching { el.asString }.getOrDefault("")
    }

    private fun parseWholeRupiahToHundredths(obj: JsonObject): Long {
        val el = obj.get("amount") ?: return 0L
        if (el.isJsonNull || !el.isJsonPrimitive) return 0L
        val prim = el.asJsonPrimitive
        val maxWholeRupiah = Money.MAX / 100L
        val wholeRupiah = when {
            prim.isNumber -> runCatching {
                BigDecimal(prim.asString).setScale(0, RoundingMode.HALF_UP).longValueExact()
            }.getOrNull()
            prim.isString -> runCatching {
                Money.parseRoundedRupiah(prim.asString) / 100L
            }.getOrNull()
            else -> null
        } ?: return 0L
        if (wholeRupiah <= 0L || wholeRupiah > maxWholeRupiah) return 0L
        return wholeRupiah * 100L
    }

    private fun sanitizeMerchant(raw: String): String {
        val clean = raw.replace(Regex("\\s+"), " ").trim().trimEnd('.', ',', ';', '-', '!').take(100)
        if (clean.isBlank()) return ""
        if (Regex("^[0-9\\s\\-.*•]+$").matches(clean)) return ""
        if (Regex("\\b[0-9]{8,}\\b").containsMatchIn(clean)) return ""
        return clean
    }

    private fun resolveCategory(rawCategory: String, kind: String, categories: List<Category>): String {
        val trimmed = rawCategory.trim()
        if (trimmed.isBlank()) return ""
        val active = categories.filter { !it.archived }
        if (active.isEmpty()) return ""
        val normalizedInput = Taxonomy.normalized(trimmed)
        val canonicalInput = Taxonomy.canonical(trimmed)
        val matched = active.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
            ?: active.firstOrNull { Taxonomy.normalized(it.name) == normalizedInput }
            ?: active.firstOrNull { it.name.equals(canonicalInput, ignoreCase = true) }
            ?: return ""

        return when (kind) {
            "Income" -> if (matched.group == "Income") matched.name else ""
            "Expense", "Refund" -> if (matched.group != "Income") matched.name else ""
            "Transfer" -> ""
            else -> matched.name
        }
    }

    /**
     * Enforces the strict account invariant:
     * suggestedAccountId is ONLY accepted if (a) it matches bindingAccountId, OR
     * (b) the matched account's name or provider literally appears in evidenceText.
     */
    private fun resolveAccountWithInvariant(
        rawAccount: String,
        accounts: List<Account>,
        evidenceText: String,
        bindingAccountId: String
    ): String {
        val candidate = rawAccount.trim()
        if (candidate.isBlank() || accounts.isEmpty()) return ""
        val normalizedCandidate = Taxonomy.normalized(candidate)
        val matched = accounts.firstOrNull { it.id.equals(candidate, ignoreCase = true) }
            ?: accounts.firstOrNull {
                it.name.isNotBlank() && (
                    it.name.equals(candidate, ignoreCase = true) ||
                        Taxonomy.normalized(it.name) == normalizedCandidate
                    )
            }
            ?: accounts.filter {
                it.provider.isNotBlank() && (
                    it.provider.equals(candidate, ignoreCase = true) ||
                        Taxonomy.normalized(it.provider) == normalizedCandidate
                    )
            }.singleOrNull()
            ?: return ""

        if (bindingAccountId.isNotBlank() && matched.id == bindingAccountId) {
            return matched.id
        }
        return if (accountLiterallyInEvidence(matched, evidenceText)) matched.id else ""
    }

    private fun matchRuleCategory(
        merchant: String,
        kind: String,
        rules: List<Rule>,
        categories: List<Category>
    ): String = rules.firstOrNull {
        it.contains.isNotBlank() && merchant.contains(it.contains, ignoreCase = true)
    }?.category?.let { resolveCategory(it, kind, categories) }.orEmpty()

    private fun resolveUniqueEvidenceAccount(
        accounts: List<Account>,
        evidenceText: String,
        bindingAccountId: String
    ): String {
        if (bindingAccountId.isNotBlank() && accounts.any { it.id == bindingAccountId }) {
            return bindingAccountId
        }
        return accounts.filter { accountLiterallyInEvidence(it, evidenceText) }
            .singleOrNull()?.id.orEmpty()
    }

    private fun accountLiterallyInEvidence(account: Account, evidenceText: String): Boolean {
        if (evidenceText.isBlank()) return false
        val tokens = listOf(account.name, account.provider)
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
        return tokens.any { token ->
            Regex("(?i)(?:^|[^\\p{L}\\p{N}])${Regex.escape(token)}(?:$|[^\\p{L}\\p{N}])")
                .containsMatchIn(evidenceText)
        }
    }
}
