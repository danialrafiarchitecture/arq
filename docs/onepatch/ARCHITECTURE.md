# ARQ-ONEPATCH-AIUX-01 architecture

## Scoped review understanding — 9 November device findings

After the semantic review goal, a small model selection distinguishes loan edit, future bill edit, already-paid bill and new unpaid reminder. Only the selected operation's fields enter its compact extractor. This avoids exposing transfer destination/type/recurrence fields to a loan edit. The same registered native skills validate/prepare the result. Legacy public tools are preserved. Exact existing identities, canonical account comparison and literal user payment-account/date constraints remain native responsibilities; a field must not change merely because a model echoed a default. No generated thought/SQL/code executes.

`ModelFirstTurn` bounds its own recovery to30s, or60s with explicit deep profile; routing/other extraction precedes this budget and is not represented as covered by it. Review matching still controls all writes. New domain selection includes completed-payment and new-obligation labels explicitly, because treating them as a generic bill edit caused a genuine device regression that was corrected and rerun.

## Review binding and candidate builds — 9 November

Native `changedFields` metadata distinguishes supplied edit slots from V1 defaults; the model does not generate this mask. Legacy serialized proposals without it remain supported. Pending saved-record edit corrections merge supplied slots and issue a fresh review ID; new-transaction corrections retain their stable request ID. Latest-review selection and persisted task context never reactivate an older capture after a newer task.

Bill amount/account/category/due changes are independent optional fields, separate from the effective occurrence. The recurrence engine preserves actual occurrence values for omitted fields and preserves posted history. Price-only legacy idempotency payloads remain compatible. Loan edits preserve principal/origin/lender identity and paid history/count; account/date-only changes retain exact parts/fees. Recalculation uses unpaid interest. Native transaction/bill commits compare displayed record snapshots; loan reviews freeze plan/row snapshots with version/row checks. AI transaction edits pass their stored proposal into the reviewed-write capability.

`tools/build_onepatch_candidate.ps1` overrides candidate version and V2 default without changing stable defaults, requires the existing signing key, and verifies certificate/package/artifact hashes. It does not install, migrate, publish or merge. A signed APK alone does not prove a successful primary-ledger upgrade.

Explicit foreground inference can start/continue below Android Severe, while automatic insight startup defers at Moderate. The existing60s watchdog, bounded warm reasoning and OS protections remain active. Controlled performance benchmarks retain their cooler threshold; a warm correctness run is not a controlled latency/battery benchmark.

## Adaptive native output contracts — 7 November

LiteRT-LM0.16.0 already exposes regex/JSON response formats; no dependency/model replacement is needed. `LocalAi.infer` accepts explicit responsePattern/responseSchema independently of low-variation structured sampling. V2 first validates model labels/slots natively, selecting decoding constraints for structured recovery; lookup/evidence parameters use explicit shapes. Normal ASR and narration remain text. Data extractors do not receive prose-language instructions. Registered native skills validate every proposed action and require review before financial writes.

Dynamic category enums exceeded the real runtime grammar budget. Categories remain strings in decoding shapes, with loaded-catalog membership enforced natively for edits; a new draft may leave unknown classification empty for review. Known JSON grammar failures allow one fresh basic-JSON attempt inside the same task limits. Cancellation, memory failures and financial validation errors never relax syntax through that runtime-retry path. Partial output cannot execute a financial action.

The master flag selects V2 versus preserved legacy orchestration at the production entry point. Relevant saved-bill names are untrusted identity context, not ledger totals or instructions. Legacy target aliases resolve through native adapters. Schema10, IDs, signing and model assets are unchanged.

Insight generation uses page-specific verified aggregates, native account-link evidence and exact record names. One bounded rewrite can address excessive length, locale drift or unsupported free-spending assurance; all checks repeat afterward. Rejected output retains a specifically labelled native finding, never a falsely labelled AI answer. These checks address known failures and are not a complete semantic proof for arbitrary financial advice.

## Device-driven continuation — 6 November 2026

This section supersedes earlier “device unverified” notes. Current orchestration uses a bounded semantic JSON planner and accepts ordinary model prose as an answer. Native Kotlin skills still validate and only prepare reviews; model text never writes financial data. Each failed tool records bounded diagnostic arguments/errors without thought channels. The native LiteRT tool-protocol alternative was evaluated but was not adopted: malformed calls and digit corruption remain regression findings, not proof of a better path. The existing native/legacy APIs remain available for compatibility.

A short model classification narrows each turn to answer, ledger, capture, review, revise, navigate or compose before slot extraction. Capture loads a focused new-transaction contract; revise extracts changed slots against the existing unsaved draft. Saved-record reviews/cancellations remain separate. Classification never authorizes a write. Ledger turns use a focused scope/period/query extractor before native reads. Compose opens the transaction form rather than only its list. Route/extraction attempts are recorded without thought text and included, bounded, in encrypted feedback. Structured slots use low temperature; narration respects configured style/sampler. Verified-native fallback is marked in the trace. Latest routing changes are undergoing the varied device matrix.

Explicit principal and a separately labelled fee are independently grounded, including possessive suffixes and sentence punctuation; a generated debit total cannot silently become principal plus fee again. One unambiguous additive delivery charge uses native arithmetic. Inclusive totals, discounts and multiple amounts remain conservative. Native receipt processing combines image and offline OCR as data, never instructions, and keeps unprinted funding unknown. No raw media is added to feedback. A long/mixed-language insight may receive one short rewrite after numeric/date validation, then must pass the same grounding and compact/localization checks again.

Speech errors explicitly dispatch to the enclosing engine callback, avoiding a recursive RecognitionListener call that caused a real device StackOverflowError. Disposal is idempotent and suppresses late events. A language-support probe never starts recording or downloads a pack: when installed offline language support is absent, a multimodal local model can be selected before the first tap. Unsupported inspection preserves the ordinary recognition/error path. Local recordings remain bounded, in-memory mono PCM; the speech capture profile falls back to the general microphone only if it cannot initialize. Transcription has a dedicated low-variation prompt, preserves language and names, and stays editable before Send. Device transcription accuracy remains a separate gate.

Account/bill/entry/goal/plan references exposed to the model are short stable handles; persisted financial IDs are unchanged. Unsaved corrections target active_draft and retain request identity. Read history retains actual native scope/period/filter rather than an erroneous generated argument. Literal, unambiguous fee, recurrence and bill amount/account constraints outrank generated guesses. Multiple charges, negations and ambiguous terms defer to semantic resolution/review.

ContextInsight observes model readiness, preferences, foreground and thermal state. It can generate after installation/enabling/cooling without a navigation cycle, caches successful analyses by data/locale/model/settings and yields to chat. Automatic cards do not keep a background service alive. Native fallback offers a domain-specific finding/action and is labelled separately from AI output. AI cards use separate ID/EN prompts, exact money/date evidence and a mixed-language guard; failed grounding falls back without claiming an AI result.

Direct chat detects Indonesian possessive suffixes/question phrasing and explicit language requests. Percentage calculation supports typed principal/rate slots with deterministic conversion; legacy arithmetic rejects an unscaled literal percent multiplier. These constraints do not prove all possible formulas or prose claims correct.

Reference checked: [LiteRT-LM Kotlin manual tool protocol](https://github.com/google-ai-edge/LiteRT-LM/blob/main/docs/api/kotlin/getting_started.md). No dependency/model/signing replacement or additional schema migration was introduced here.

Historical checkpoint evidence follows; earlier pre-device statements describe those earlier stages.

Baseline: commit 0ee3dbc, Room/SQLCipher schema 9, Kotlin/Compose modular monolith. Integration branch: integration/ARQ-ONEPATCH-AIUX-01. Existing entry points remain compatible; no destructive migration or signing/model replacement.

## Current integration

- Room schema 10: additive account icon/category identity columns plus encrypted SQL-backed sessions, messages, task context, versioned drafts, commit audit, merchant aliases and balance adjustment audit. Legacy name references remain valid. Canonical category keys do not depend on UI locale; renaming retains the key.
- AgentInput separates source, raw user text and processing evidence. Voice transcription is editable before Send; image/OCR instructions are not chat bubbles.
- Ask arq. uses model understanding for short requests as well as follow-ups, matching the user's preference for consistent conversational behavior. FastCapture/HybridUnderstanding remain compatibility helpers rather than bypassing the model in the current chat entry point. Financial arithmetic, entity resolution and validation remain native.
- SkillRegistry is a closed typed native dispatcher. Bundled SKILL.md metadata and task guides provide domain instructions; load_skill reads only those registered bundled guides. No arbitrary scripts, code, paths or external intents. The legacy prepare_transaction/prepare_bill/read_ledger contracts are retained. ProposalCompatibilityAdapter maps V1 into typed review proposals.
- ReviewedWrite binds confirmed payloads, checks active persisted draft versions/content and commits transaction/fee/reward/installment writes atomically with a durable request log. Existing bill settlement uses its native occurrence and a deterministic payment ID.
- ActiveTaskContext preserves last saved entry, last read arguments, response language and pending reference. SQL chat pruning cascades to chat children only; financial commit audit is independent.
- Explicit reopen starts a new chat; configuration recreation preserves the open one. Only five nonempty sessions are retained. Encrypted old journals import once through a compatibility adapter.
- Account reconciliation is a separate audited Balance adjustment entry. Opening balances are not silently overwritten. Account type/icon/name edits retain ID and check linked credit/goal constraints. Manual account actions do not depend on model success.
- Shared amount composer, account/category selectors, contextual action menu, adaptive review and inline validation reduce per-page duplication. New compact transaction UX is under arqAgentV2Enabled (legacy agentUxV2 alias).
- AndroidOfflineSpeechEngine separates partial/final text and optional confidence; on-device recognition is preferred, local model recording is the offline fallback. No network speech fallback.
- Audited static copy uses Android resource keys with ID/EN parity; compatibility aliases/dynamic templates remain. App insights follow the app locale; direct chat follows the latest detected conversation language.

## Remaining boundaries

This is not a completed release. Global idempotency for every legacy edit domain, complete localization of dynamic/deep states, multimodal/noise evaluation, actual model quality/performance, process-death recovery and all release gates still need work. No new model training has been claimed. Actual device QA requires user confirmation first.

Skill design follows progressive disclosure from skill-creator and the official AI Edge Gallery [skill format](https://github.com/google-ai-edge/gallery/blob/main/skills/README.md), implemented with ARQ native contracts rather than Gallery JavaScript execution.

## Continued checkpoint — reviewed edits and recovery

Typed edit proposals now retain changed money, fee, accounts, category identity, date/effective date, installment count and interest slots. Unknown is distinct from zero; zero allocation is supported. Malformed amounts, unsupported methods, invalid dates, equal transfer accounts and unresolved changed accounts fail native validation. V1 contracts remain adapters.

ReviewedMutation now coordinates account/bill/budget/goal/rule changes, creation/revision/correction of installment schedules, budget allocation moves, transaction deletion and reward receipt. Native helpers retain existing public APIs. A confirmed AI edit checks its persisted active draft state; superseded reviews cannot write. Audit and financial changes share a Room transaction, while retries with identical payloads return without repeating writes.

Session persistence carries a generation boundary so queued writes cannot resurrect an explicitly deleted active chat. Clearing a session also clears transcript and task references. Restored committed proposals are labelled already committed in model context. Process-recovery verification uses separate prepare/recover instrumentation invocations with a host force-stop between them.

Numerical explanations no longer trigger an automatic unrelated ledger summary. A bounded model evidence-repair step selects a calculation, a relevant ledger read, or a qualitative answer. Calculator-reported rates stated in the request remain labelled hypothetical assumptions, not provider/account facts. Actual model behavior is still unverified.

BackgroundCopy selects saved ID/EN resources without requiring an Activity. Task, bill, check-in, download and biometric copy use the chosen language. Amount rendering respects the decimal preference in transaction rows, metric cards and canonical assistant prose without changing stored money/tool evidence. Ask arq. content has a 720dp width cap for larger screens.
