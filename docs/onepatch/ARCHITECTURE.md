# ARQ-ONEPATCH-AIUX-01 architecture

Baseline: commit 0ee3dbc, Room/SQLCipher schema 9, Kotlin/Compose modular monolith. Integration branch: integration/ARQ-ONEPATCH-AIUX-01. Existing entry points remain compatible; no destructive migration or signing/model replacement.

## Current integration

- Room schema 10: additive account icon/category identity columns plus encrypted SQL-backed sessions, messages, task context, versioned drafts, commit audit, merchant aliases and balance adjustment audit. Legacy name references remain valid. Canonical category keys do not depend on UI locale; renaming retains the key.
- AgentInput separates source, raw user text and processing evidence. Voice transcription is editable before Send; image/OCR instructions are not chat bubbles.
- HybridUnderstanding is conservative: known unambiguous simple capture may use a parser; pending corrections, financing, generic unknown categories and ambiguity use the model. Financial validation remains native.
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
