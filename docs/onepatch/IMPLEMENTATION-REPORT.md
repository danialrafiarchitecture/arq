# Implementation status

## Current result — 9 November, renewed device QA finished

273 JVM tests, nine affected emulator financial/review tests, three actual S25 review UI tests and seven targeted real-model expectations pass. Scoped review understanding separates future edits, already-paid bills and new reminders; each gets a compact contract rather than transfer/loan/recurrence fields in one extraction. Native account-reference comparison, explicit payment-account/date evidence and unchanged due/category guards close the observed omissions. Record identity is verified before native preparation; no model reply performs a financial write. General planner recovery is bounded. No weights were fine-tuned.

The failed first signed candidate was rejected/deleted. Phone QA applications, copied model and results are now removed/verified; primary0.3.0.7 and its model remain intact. The local emulator is also cleaned/shut down. The updated0.3.0.8-rc2/code20 candidate is built and its package/signature/hash verified from clean source87204a0. Primary backup/upgrade/restore validation and final visual acceptance remain; these are not silently counted complete. Historical sections retain the failures and earlier checkpoint scope.

## Current continuation — 9 November

The identified merchant/bill/loan review gaps are implemented and pass the local gate:267 JVM tests, nine API35 review/mutation tests and lint with zero errors. Pending edits retain earlier requested fields across corrections. Legacy proposal payloads remain readable. Frozen snapshots/stored proposal binding reject superseded and concurrently modified reviews. Account/date-only plan changes retain exact parts/fees; recalculation excludes paid interest. Bill effective dates remain separate from due dates and sparse edits retain actual occurrence prices. The CPU extra-heading formatter has a targeted unit regression, not a new CPU performance measurement.

Renewed authorized S25 testing is limited to changed paths. Existing offline, media and screen-off evidence is not repeatedly rerun or relabelled as new. Candidate tooling prepares an explicit versioned/V2-enabled signed APK while stable defaults stay unchanged. Primary-app upgrade/real-ledger backup/restore and release acceptance remain gates. No weight fine-tuning, production install or merge is claimed.

Historical sections below describe dated checkpoints; earlier unresolved-field/cleanup statements are superseded by current evidence.

## Verified continuation — 7 November, release gates open

V2 now uses adaptive output contracts: all short inputs/follow-ups still use model understanding; native decoding grammar is used for malformed/rejected structured recovery rather than charged to every successful label/slot extraction. Query evidence retains explicit constrained fields. Sampling and syntax constraints are separate, so ASR/prose remain text. Runtime JSON grammar failures get at most one basic-JSON retry under the existing cancellation/thermal/time limits. Registered native skills, financial validation and mandatory review remain authoritative.

The master flag now controls production orchestration as well as UI/session behavior; disabling V2 preserves the usable legacy native tool bridge. Its real-phone navigation/data-preservation check passed. Saved-bill identity context and legacy target aliases fix the observed settlement/edit routing failures. Unknown edit categories are rejected; unknown new-draft classifications remain empty for review. English price/currency clauses do not become merchant names. Structured data extraction is separated from response-language instructions.

253 JVM tests and the latest varied18-case phone agent matrix pass. Legacy rollback, real phone process recovery and mounted insight/stale-review UI tests pass. Insight content now checks exact bill/goal/loan names and rejects unsupported assurances that balances are free/safe to spend. Linked-account evidence determines savings advice. Affected ID/EN insight name/link cases pass after native prerequisite/formatting corrections; CPU still has a heading-quality issue. Some existing bill/loan review fields are not bound end-to-end and require further implementation. Signed primary upgrade/restore and final release verification remain incomplete. No model weights, database schema, signing credentials or assets were replaced.

## Current device checkpoint — NOT RELEASE READY

S25 Edge device QA is authorized. Tablet testing was explicitly waived by the user; it is not a remaining approval request. The primary application/ledger/settings were not changed. A verified model copy and synthetic test state are isolated in the temporary benchmark package; cleanup evidence is recorded in QA-REPORT.md when finished.

Device findings drove fixes for direction/category mismatch, active-draft UUID corruption, explicit fee omission, new-versus-existing bill tools, literal account/amount preservation, recurrence anchors, date hallucination, excessive recovery loops and rejection of ordinary prose. Specific native fallback findings and foreground AI-insight readiness were added. English insight prompts are now independent from Indonesian instructions, with a guard against mixed paragraphs. Existing model assets, signing and schema remain unchanged.

242 JVM tests, application/instrumentation assembly and lint pass at the media-grounding checkpoint (497 warnings +1 hint, no errors); two on-device speech callback/support tests pass without recording. Latest normalized voice-input and OCR-assisted photo tests pass without financial writes. Three modified task guides passed skill-creator structural validation. Actual-model history includes both passes and failures; the varied latest routing matrix is still pending, and cross-menu grounding/locale quality remains a gate. No weight fine-tuning was performed.

The user-assisted voice test found an immediate microphone crash: the recognition error listener recursively invoked itself. Explicit enclosing-callback dispatch, idempotent disposal and late-event suppression fix this. The first live retry had transcription errors. Language preflight now selects local capture directly when the offline pack is absent; capture uses the speech profile and transcription has lower variation. A different live sentence correctly preserved both accounts, transfer amount and admin fee in the editable composer. Broad/noisy ASR accuracy remains unverified.

The separately verified transcript now also passes the real normalized VOICE input-to-proposal path after isolating semantic capture and enforcing native principal/fee separation. Photo input combines the actual image with offline OCR evidence, preserving the printed retailer/total and leaving unprinted funding unknown. Both stop at review; no automatic commit was added. Tests and source retain original media outside Git, with mandatory phone cleanup still pending.

Historical checkpoint evidence follows; earlier pre-device statements describe those earlier stages.

NOT RELEASE READY. Approximate overall progress communicated to user: 50%, an engineering estimate rather than a QA pass percentage.

Baseline debug assembly and 174 JVM tests passed. Local integration adds typed proposals, native skill registry, durable reviewed transaction writes, bill settlement, SQL chat/task/draft storage, five-session lifecycle, reconciliation/account editing, portable audit metadata, resource-key localization and shared compact financial controls.

## Checkpoints

- CP-00 audit/baseline: repository/runtime/schema/navigation audited; baseline reproducible. Synthetic backup-copy readability verified. Actual user backup/restore still requires device-stage authorization.
- CP-01 contracts/schema: schema10 additive path and broad row-preservation fixture pass on emulator. Session/task/draft and financial-audit separation verified.
- CP-02 financial/agent: transaction idempotency/retry and reconciliation integration checks pass. Full model evaluation and global reviewed-write coverage for remaining legacy edit types are incomplete.
- CP-03 multimodal: normalized input and editable transcription wired; speech engine events/fallback separated. Real/noisy audio and receipt accuracy unverified.
- CP-04 lifecycle/localization: open/reopen/recreation UI check and resource parity pass; deeper dynamic strings and process-death coverage incomplete.
- CP-05 UX: shared amount-first composer, selectors, adaptive review, inline errors and account context menu integrated. Full screen/design/motion QA incomplete.
- CP-06/07: actual inference/performance/tablet/offline/reliability QA, final version/signature and release APK pending. Main branch unchanged.

## Feedback

Private 2026-11-05 export has 50 events: 13 negative, 7 positive, 30 unrated. Raw export remains outside Git. feedback-regression-index.json accounts for every source ordinal without publishing private conversation content. Synthetic gold fixtures distinguish executor contracts from model-selected arguments. Positive ratings are not accepted as complete ground truth. Original media missing from feedback cannot be graded for recognition accuracy without source media.

## Latest requests

User requested detailed task skills using skill-creator / Gallery examples. Eight per-task guides plus a shared routing contract were authored, structurally validated with skill-creator and connected to bounded native load_skill discovery. This is prompting/tool-contract work, not fine-tuning model weights or proof of improved device accuracy.

User requested automatic continuation after account limit reset. Durable resume notes are provided; no quota bypass or automatic-reset guarantee is claimed. No recurring automation was created to watch this task.

## Continued implementation — 6 November

ReviewedMutation extends durable atomic request logging to account, bill, budget, goal, merchant-rule and bill-change reviews while preserving old save APIs. Review IDs/entities remain stable for a form/session. Saved proposal state reloads from the commit log. Global coverage for plan edits/deletions/rewards still needs its final audit.

Shared FormFeedback displays native validation within review forms under the master flag. Unknown bill due dates remain unselected and cannot be saved. Voice drafts survive configuration recreation, with local transcription results owned by the ViewModel. Scan/Assistant routing now distinguishes opening the capture interface from opening ordinary chat; final camera routing QA remains pending.

A concrete context bug was fixed: visible-dialogue extraction previously applied a budget to the entire tool turn before filtering tool data, so a large result could erase the human question/answer. The new budget filters visible dialogue first. Initial routing metadata is leaner and contains last-read arguments; full ledger data must be retrieved through native reads. Detailed skill loading remains allowlisted and focused. Context estimates are character heuristics because the installed SDK surface does not expose a token-count API; device validation remains essential.

## Latest continuation

The checked 0c656da checkpoint is synchronized with GitHub. Additional work expands typed edits and guards invalid or unknown fields; extends atomic audit/retry handling to plan edits, reward receipt and deletion; blocks superseded AI reviews; fixes queued-chat resurrection and committed-draft context; localizes background notifications/biometrics and dynamic finance copy; and fixes remaining transaction/assistant decimal rendering.

The numerical-evidence recovery path now uses semantic model tool selection rather than blindly reading a monthly ledger for general percentage questions. A real-model harness has six small, thermally guarded groups with seeded unfamiliar names, amounts, language variants and follow-ups. It has compiled, but has NOT been executed on a model/device.

The last local integration run passed 206 JVM tests, lint with no errors, ten native/UI tests and two process-recovery phases. A subsequent audit found allocation moves could execute twice after a rapid repeated confirmation; the composer now has a stable request ID and the move is audited/idempotent. Its final focused validation is recorded in QA-REPORT.md.

No final release APK or on-device performance/accuracy claim is made. Full real-model, speech/photo, actual upgrade/restore, all-menu visual/motion, tablet and release validation remain required.
