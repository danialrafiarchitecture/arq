# ARQ-ONEPATCH-AIUX-01 — unreleased integration

## Device-verified candidate source — 9 November

- Use separate model contracts for installment edits, future bill edits, actual bill payments and new reminders.
- Preserve explicitly named payment accounts despite unrelated “do not change” clauses; normalize account handles before comparing unchanged values.
- Keep future price effective dates from becoming due-date changes; omit known but unrequested category defaults.
- Trim merchant separators left after removing price clauses; preserve internal punctuation.
- Bound general planner recovery and record per-case QA progress; skip unchanged test APK installation/dependent failed scenarios.
-273 JVM tests,9 emulator mutation/review tests,3 S25 review tests and7 targeted actual-model expectations pass. QA cleanup verified; primary app preserved. Failed RC1 rejected; signed RC2 verified. User requested candidate delivery only; primary upgrade/restore and final release acceptance remain deferred.

## Candidate preparation — 9 November

- Bind bill account/category/due edits and future effective dates; bank-only changes retain actual future prices.
- Apply supported loan account/due/method edits, retain fees, and recalculate unpaid interest only after partial payment.
- Preserve prior edit fields across follow-ups; supersede old review IDs and reject stale reviews/concurrent changes.
- Add literal merchant correction, supplied-slot metadata and legacy compatibility.
- Remove unrelated category headings from named-record insight prose while preserving legitimate names.
- Add reproducible existing-key candidate signing and APK identity/hash checks.
- Local gate:267 JVM tests and nine affected emulator review/mutation tests pass; lint has0 errors,506 warnings,1 hint. Renewed device checks and signed candidate results are recorded separately in QA-REPORT.md.

## Unreleased continuation — 7 November

- Add adaptive regex/JSON recovery with native LiteRT output formats; short requests still use the LLM.
- Fix saved-bill settlement/edit/reminder routing and preserve legacy target aliases.
- Apply the master flag at the orchestration boundary; verify legacy navigation and encrypted process recovery on S25 Edge.
- Reject invented edit categories, preserve unknown new-draft classification for review, and keep price/currency clauses out of English merchant names.
- Separate structured data extraction from prose language instructions.
- Ground insight names, savings account links and next-payment advice; reject unsupported free-spending guarantees.
-253 JVM tests and latest18-case varied agent matrix pass. Affected ID/EN insight checks pass; CPU heading quality, bill/loan review field completion and final signed-upgrade/release gates remain open. QA phone apps/files were removed and verified; no final APK or merge.

## Device-driven fixes under verification

- Fix a recursive platform speech-error callback that caused immediate microphone force-close; ignore late events after disposal.
- Probe installed offline speech language without recording/downloading; route unavailable languages to the local multimodal recorder. Keep transcript review and use speech-oriented capture plus lower-variation transcription. Live accuracy validation remains open.
- Narrow model turns by semantic goal before native tool execution; keep verified read/calculation fallback distinct from model narration.
- Keep short Ask arq. inputs on the model conversation path; adapt complete typed model argument objects through the existing native skills, preserving review and rejecting quoted examples. Include bounded tool-attempt diagnostics in encrypted feedback.
- Separate semantic new-transaction capture from other reviews; preserve explicit transfer principal/fee independently, canonicalize stated financing and sum one explicit additional delivery charge natively.
- Add offline OCR evidence to image extraction, keep unprinted funding unknown, and pair receipt clarification copy in ID/EN.
- Allow one revalidated compact-language rewrite for AI insight cards; retain strict factual checks and distinct native fallback labels.

- Preserve active-draft identity and explicit transfer fees; use short model-facing references without changing stored IDs.
- Reject creating a replacement bill for an edit; preserve explicitly stated bill payment accounts, recurring day and unambiguous amount.
- Ground due dates as well as monetary claims, normalize all-record queries and retain native read context.
- Bound structured recovery, accept ordinary model answers and avoid treating negated writes as promised actions.
- Restore foreground automatic insight generation after readiness/setting/thermal changes; replace count-only fallback with a specific domain finding.
- Use separate English/Indonesian insight prompts, localized category prose and a mixed-language guard.
- Support native percentage conversion and additional decimal-display spellings without changing stored money.

Unreleased: actual-model/UX/release gates remain open. No new versioned release APK is claimed.

Historical checkpoint evidence follows; earlier pre-device statements describe those earlier stages.

- Add typed financial proposal compatibility adapters and explicit fee/installment/recurrence rules.
- Add additive encrypted persistence for conversations, tasks, draft revisions and financial audit.
- Start a new chat on explicit reopen, retain five histories and preserve open chat through configuration recreation.
- Keep voice transcripts editable before Send and separate image/OCR instructions from displayed conversation.
- Add task-specific native skill documentation/discovery and keep legacy tool names supported.
- Add reviewed atomic transaction idempotency, existing-bill settlement and audited balance reconciliation.
- Add stable category identities, account icon/type editing and backup metadata compatibility.
- Add shared amount-first/manual controls and keyed ID/EN static copy.

Release, real-device/model/ASR QA, complete localization and performance gates remain pending. Version/signing/model assets have not been replaced.

Continued checkpoint (6 November): durable review coordinator for more financial edit domains; stable manual/AI review IDs; applied-state recovery from commit log; inline native validation; unknown bill-date selection; unsent transcript recreation recovery; paired native error/status copy and offline locale packaging; Scan/Assistant launch routing; portable installment review hash; lean prompt metadata and visible dialogue retained despite large tool results. Global release/device/model gates remain open.

- Retain and validate typed edit details; support explicit zero budget allocations.
- Audit/retry installment schedule edits, cashback receipt and transaction deletion; reject superseded AI reviews and stale deletions.
- Prevent deleted-chat resurrection and avoid restoring committed proposals as unsaved.
- Ground numeric conceptual answers without substituting unrelated ledger data.
- Localize task/bill/check-in/download/biometric copy and additional dynamic finance labels.
- Apply decimal preference to transaction rows, metrics and canonical assistant prose.
- Verify camera route/controls locally, add process-recovery QA and seeded real-model evaluation groups.
- Make budget allocation movement use a stable reviewed request instead of repeating on double confirmation.
