# QA status — NOT RELEASE READY

## Current local gate — 9 November 2026

**267 JVM tests pass**, zero failures/errors. Application/instrumentation assembly and lint pass (0 errors,506 warnings,1 hint). Nine added warnings are resources reached through the literal/resource adapter. The change-record skill passes skill-creator validation. One compilation smart-cast failure and one interest-method regression were corrected before the passing batch; failures were not ignored.

Focused API35 emulator run: **9/9 tests pass in104.259s**, three actual review-dispatch tests plus six affected mutation tests. Coverage includes future bill amount/account/category changes, bank-only retention of future prices, unchanged payment entries/balances, paid-loan parts/fees/history, account/date edits, stale-row rejection, superseded transaction reviews even after a newer commit, and existing allocation/reward/account/plan/bill idempotency. No model, microphone, receipt or real ledger is used in these fixtures. Native unit tests cover serialization and follow-up slot merging; they do not prove arbitrary model extraction.

Renewed S25 Edge review dispatch: **3/3 tests pass in7.16s**. These use the same changed bill/plan/transaction review implementation as the emulator and synthetic records only. No voice/camera test or full18-case matrix was repeated.

QA setup exposed shell-owned external model-parent permissions, not a model inference defect. Recreating the owned QA root and creating/copying through the QA UID fixed it; full model size/SHA verification then passed in4.951s. Earlier setup failures remain in private logs. Two model starts were blocked before inference by the old Moderate threshold, not scored as accuracy failures. Explicit foreground tasks now allow Moderate, stop at Severe, keep the60s watchdog and existing warm thinking-budget limit. Automatic insight startup still defers at Moderate; controlled benchmark limits remain unchanged. A policy regression passes. No Android thermal protection or global battery setting was modified. Targeted model results, current-stage cleanup and candidate verification remain to be recorded.

## Verified continuation — 7 November 2026

Latest financial/agent build: **253 JVM tests pass**, zero failures/errors; isolated app/instrumentation assembly and lint pass (0 errors,497 warnings,1 hint). No release build or primary-app upgrade is claimed. Later changes in this checkpoint affect insight validation/formatting only; the financial matrix implementation is unchanged.

Actual S25 Edge varied matrix, seed293: **18/18 expectations pass** across capture/correction/income, transfer/admin correction/savings, existing bill settlement/monthly reminder/edit, financed purchase/pending reward/delivery charges, navigation/no-write/hypothetical calculation/English follow-up, and contextual bill/weekly queries. Checks now also compare exact unfamiliar merchant names and unchanged category/date/fee during correction. This is a bounded regression corpus, not an accuracy estimate for all language or all future inputs.

Observed timings for these18 mixed cold/warm requests: median5.681s, range1.809–13.399s. The12 requests without initialization have observed median4.159s; they mix task types, not a statistically validated simple-input latency distribution. Fee-only correction1.809s, savings transfer4.380s, income3.937s; combined correction9.773s still needed recovery. The earlier always-constrained18-case policy had observed median11.310s, but differing seeds/prompt fixes make this **not a controlled A/B speedup claim**.

Real phone integration: flag-off legacy transfer-form navigation passed without changing the financial snapshot (11.093s). Separate prepare/force-stop/recover instrumentation passed in a different process, preserving encrypted account/entry/commit/chat/task records and removing its fixtures. Mounted fallback→actual AI card plus stale-review/double-confirmation UI tests both passed (11.636s combined); screenshot inspected, with amount privacy preserved. No microphone was opened for these tests.

Insight verification covers all nine menus in ID/EN. The first18 coarse passes were **not** accepted as content proof: manual review found a translated bill name, unsupported free-funds assurance and a transfer recommendation for an unlinked goal. Compact formatting now joins three short declarative clauses without removing evidence/actions, preserves questions and rejects controls/broken lines. Exact record identity must appear in the first sentence. An unlinked legacy goal retains the model finding but receives the native account-link prerequisite instead of an invented transfer destination. The12 unaffected GPU page/locale outputs passed; the6 affected Bills/Goals/Loans outputs were rerun and passed in ID/EN with manual content inspection. A CPU Bills/Goals/Loans rerun passed format/runtime checks and the corrected name/link rules, but Loans still included an unnecessary category heading; this is a remaining quality issue, not a perfect-quality claim.

Actual network-off capture/correction/income (new seed307) all passed with **Active default network: none**. Airplane/Wi-Fi/mobile-data states were restored and a default network returned. No network speech/model download was used. Latest full local validation at insight-prerequisites-build.log:253 JVM tests pass, app/test assembly and lint pass (0 errors,497 warnings,1 hint).


Earlier seed251/293 failures are retained privately: grammar complexity, reminder intent and an invented correction category exposed genuine gaps. Dynamic category enums were removed, edits now reject categories absent from the loaded catalog, and new drafts can leave unknown classification for review rather than invent it. Data contracts no longer receive prose-language instructions. A deliberate invalid category, legitimate category change and unfamiliar English merchant price clause are covered by regression tests.

**Phone cleanup completed and verified.** Both owned QA packages, their external roots (copied model, receipt, screenshots and result JSON) and both staging APKs were removed. Primary com.ledgerai.personal remains v0.3.0.7/code19; its model hash was unchanged by cleanup. The original PC receipt hash is unchanged. Radio state was restored; no screen-timeout, battery or thermal protection was changed. User ledger/settings were not modified. Private cleanup evidence remains under ignored .tools. Tablet testing was waived.

Release remains blocked: bill/loan review field binding still needs completion (some proposed date/account/amount fields are not applied by the existing UI), merchant-edit exposure is incomplete, CPU insight heading quality needs polishing, and signed real primary-app upgrade/restore plus final release verification remain unperformed. Do not deliver or label a final release from this checkpoint.

## Authoritative device checkpoint — 6 November 2026

This section supersedes earlier pre-device statements below. S25 Edge QA is authorized; tablet testing was explicitly waived. Only the separate benchmark application uses synthetic financial data and a verified copied model. The primary application, ledger, settings and signing identity have been preserved. Temporary phone applications/files still require cleanup; do not claim that cleanup is complete.

- Latest media-grounding build: debug JVM suite **242 tests, zero failures/errors**; isolated application/instrumentation assembly and lint succeeded (497 warnings and one hint, no errors). Two additional warnings are dynamically referenced receipt-clarification resources. On-device callback and language-probe tests both passed without opening the microphone.
- On-device native financial/migration/review/session batch: **12 passed**. Combined UI batch: **6 passed**, including native fallback changing to actual AI after enabling automatic analysis. These fixtures do not prove a real primary-app upgrade/restore.
- Actual model inference continued with the screen off (about 9.5 seconds); the request service closed afterward. Short GPU extraction copied two unfamiliar amounts correctly: cold 6.836 seconds including 4.823 seconds initialization, warm 1.227 seconds. Sampled post-inference PSS was about 2.65 GB, not peak usage or a battery measurement.
- API37 testing exposed an incompatible old Espresso reflection path. Test-only dependencies were updated; production runtime/model/signing remain unchanged.
- Actual model batches have **mixed outcomes**. Seed173 capture (three), bills (three) and conversation (four) cases passed. Query cases still asked for already available records or returned malformed output; transfer cases misread a completed top-up and emitted unsupported account aliases. Source corrections need their affected-device rerun. A credit batch stopped at thermal Moderate; cancellation is not an accuracy pass.
- Transactions/Budget/Income insight generation passed in ID and EN after language fixes. Accounts/Overview grounding and the later two-sentence, 45-word card changes still need final device checks. Native fallback is labelled separately and is not counted as model-generated analysis.
- **Live microphone regression:** tapping mic caused recursive `RecognitionListener.onError`, ending in `StackOverflowError`. Explicit enclosing-callback dispatch, idempotent close and late-event suppression are implemented. The first retry no longer crashed, but the Android offline language was unavailable and local model transcription misheard the opening word and merchant spelling while preserving amount/account. After language preflight, speech capture profile and lower-variation transcription changes, the mic selected local capture directly. The user spoke a different transfer sentence: the editable composer exactly preserved GoPay, BCA, Rp110,000 and Rp2,500 admin; this was verified in the QA UI before Send. One successful scripted utterance does not prove general/noisy ASR accuracy. No recording was saved to the gallery or collected into the repository.

Release remains blocked on affected actual-model regressions, live/noisy transcription and media validation, remaining locale/design states, actual signed upgrade/restore and final release verification. CPU fallback, peak RAM and energy are not yet measured. No final release APK or complete accuracy/latency claim is made. No model-weight fine-tuning occurred.

The post-transcription transfer execution check did **not** produce a review. A focused synthetic transfer batch (seed181) then passed new top-up and savings direction/amount checks but failed the fee-only follow-up. Diagnostics showed complete edit arguments with no function envelope, repeatedly rejected as malformed output. The compatibility decoder now accepts only complete standalone model JSON with an unambiguous native transaction/edit contract; quoted prose/unknown functions are excluded and native review validation still applies. This correction is undergoing its own build/device rerun. Ask arq.'s parser-only bypass was removed so short inputs use the same model conversation path as the QA harness. Encrypted feedback now includes bounded tool attempts to diagnose these failures in future exports; no thought channels or raw media are included.

Seed191 confirmed that envelope compatibility alone was insufficient: the model still confused a fee correction with creating a new transfer. The orchestrator now classifies an unsaved-draft revision separately and extracts changed slots through a focused correction contract, rather than presenting every unrelated skill. The same batch passed nearest-bill and actual weekly-period queries, while date follow-up narration produced invalid dates and was rejected. Verified-native fallback now also handles a valid read with unresolved classification; create/edit/navigation goals remain excluded. These latest changes require rerun.

The ID Accounts/Overview/Spending batch returned grounded values, but visual/content review found a stray English word and an extra sentence despite the harness's coarse pass. It is **not** counted as a complete UI-quality pass. Compact-card validation now enforces at most two sentences/45 words, strict language checks preserve user names, and built-in category names are localized without modifying custom names. Invalid cards keep the separately labelled specific native fallback; they are not counted as successful AI analysis.

## Latest continuation — 7 November 2026

- A separate capture classification now sends new transactions to a focused model extraction contract; unsaved revisions remain separate. Both normal short and unfamiliar inputs still use model understanding. Legacy parsing helpers remain available for compatibility. New capture recovery is bounded to two planner steps after focused extraction.
- A real production VOICE-input test initially failed despite the correct transcript: broad review planning chose Expense. After capture isolation it produced Transfer but included admin in principal. Native principal/fee separation now strips an unambiguous fee clause (including natural suffixes and sentence punctuation) and preserves the single stated principal; inclusive totals/ambiguous figures are not overwritten. Latest production-input rerun passed: BCA to GoPay, principal110000, fee2500, debit112500; no financial entries changed. It took about11.184s including cold model initialization. This test reuses the separately user-verified transcript; it does not claim a second end-to-end live recording or a warm-latency distribution.
- Supplied receipt vision initially returned the right total but merchant Alfamar. Production photo extraction now adds bundled offline OCR as untrusted auxiliary evidence, uses low-variation structured output and native receipt/funding checks. Fresh rerun passed: printed retailer and total matched, unknown funding stayed empty, no financial entries changed; about15.793s cold. The original receipt remains untouched; its owned QA copy must be cleaned with the benchmark package.
- Seed223 financed/reward and delivery-charge cases both passed; capture/correction/income all three passed before the latest capture-classifier change. Native explicit financing is canonicalized before method validation; one clear additive delivery charge is summed natively without subtracting pending cashback. Latest source routing is undergoing the varied seed239 matrix, not counted as a completed suite yet.
- Strict English Accounts/Overview/Spending generation rejected two long outputs and accepted Overview. One bounded surface rewrite is now allowed after initial amount/date grounding, followed by fresh grounding/language/compactness/specificity checks. Latest all-menu ID/EN generation remains pending.
- Per the user's latest permission, host model groups may start at thermal Light. Existing application/system thermal cancellation remains active; no Android thermal, battery or screen-timeout setting was changed.

### Varied seed239 results — completed, still blocking release

Transfer3, financed/delivery2, general conversation/navigation4 and contextual queries3 passed. Query date narration still required a correctly labelled native fallback. Bills passed new recurring creation but failed existing settlement and edit; capture passed novel merchant and income but failed its follow-up correction. Thus15 of18 fixture expectations passed in this batch, **not** an overall accuracy estimate or release pass. The variants include new sentence forms and generated merchant suffixes, not only the user's familiar examples.

Observed failures: the semantic classifier lacked relevant saved-bill identity and chose new capture for a settled bill; generated payment arguments used bill_id instead of target; bill edit picked the new-bill skill, then output malformed JSON; a correction got unresolved routing and repeated malformed output. No failed case committed financial data. These P0 functionality regressions remain open.

API inspection of the installed0.16.0 runtime confirms ResponseFormat.json/regex and ConversationConfig.enableResponseFormat are available. Current structured=true only reduces sampler variation; it is **not native constrained decoding**. A native-format probe/integration is the next checkpoint, together with relevant bill context and canonical target aliases. The master feature-flag rollback boundary for new orchestration also needs audit before finalization. No native-format benefit has been claimed without a device test.

Evidence is private and ignored under `.tools/onepatch-s25-20261106/`: speech build/regression logs, `native-integrity.log`, `ui-combined-api37.log`, `screen-off.json`, and seeded evaluation logs/results. Do not commit phone inventory, raw conversations, model files or recordings.

## Historical checkpoint evidence

Statements below describe earlier checkpoints, including periods before USB QA was authorized.

## Confirmed evidence

- Baseline: 174 JVM tests, zero failures/errors; debug assembly succeeded.
- Integration before detailed-skill loader changes: 196 JVM tests, zero failures/errors. Includes synthetic financial cases, typed review validation, backup roundtrip, language/context recovery and static ID/EN resource parity. These are not real-model accuracy measurements.
- API35 isolated local emulator: 6 tests passed in one run: reconciliation audit/idempotency, SQL five-session/task/draft retention, broad v9→10 migration, duplicate transaction confirmation/restart, chat explicit reopen/configuration recreation/compact UI locale switch, encrypted v5→10 migration/automation.
- Earlier encrypted legacy journal import/retention test passed separately.
- Skill-creator structural validation: shared contract plus eight guides passed. This checks metadata/scaffolding, not model behavior.

No USB device accessed. All ADB calls explicitly target emulator-5580; only com.ledgerai.personal.benchmark QA apps were installed. Disposable QA app data was reset only when the unreleased schema10 changed. No user ledger/model/signature was touched.

## Pending or incomplete

Detailed-skill loader integration: JVM/build passed; a follow-up 4-test emulator run passed native guide allowlisting and affected chat/UI behavior. Complete fifty-event model regression evaluation, missing-media ground truth, noisy/normal ASR, real receipt capture, financial edit-domain idempotency, deep localization audit, low-memory/process death, actual CPU/GPU latency/thermals and tablet layouts are incomplete. S25 Edge/Tab S10 FE+ validation requires explicit device-stage confirmation. Offline model execution and signed release upgrade are unverified for this patch.

No verified final APK exists yet. Current generated QA/debug APKs are development builds. Do not distribute them as a completed release or claim latency targets achieved.

## Continued checkpoint — 6 November 2026

- JVM suite: 200 tests, zero failures/errors. Added checks cover large tool evidence retaining visible conversation context, failed tools clearing invalid proposals, portable installment review fingerprints and rejection of duplicate backup IDs.
- Additional native integration: recurring bill confirmation/settlement retries create one schedule and one payment; failed mutations roll back both data and commit records; concurrent confirmations execute once. SQL recovery resolves a committed pending request even if its task context predates the commit.
- UI covers preserving an unsent transcript across configuration recreation, clearing it on explicit reopen, and refusing an unknown bill due date without silently showing today. The expanded UI test initially asserted combined text (which includes the placeholder) instead of EditableText; its selector was corrected. The corrected UI-only rerun passed (1 test, 8.754 seconds).
- Android lint passed after adding Indonesian shortcut labels and retaining both bundled languages offline. 495 warnings remain, mostly dynamic resource lookups (UnusedResources), legacy KTX suggestions and dependency findings. TrustAllX509TrustManager warnings point to BouncyCastle dependency classes, not ARQ's model-download TLS configuration. They have not been suppressed or represented as a complete dependency security audit.
- Locale catalog now has 1,702 legacy aliases backed by paired resources. Static direct UI labels and the audited native error/status literals are covered; dynamic templates, accessibility and all-screen visual switching still require final audit.
- Prompt metadata was reduced, planner argument descriptions are loaded progressively, and history budgets now use the selected runtime context size. These are structural fixes; no real-device latency or model-accuracy improvement is claimed yet.

Account compatibility: focused emulator test verifies Bank→E-wallet keeps account ID, opening balance and historical transaction, retries once, and rejects opening-balance overwrite without inserting a commit. Focused runner passed (1 test, 27.705 seconds).

## Current continuation evidence

- 206 JVM tests passed, zero failures/errors. New cases cover typed edit-slot retention, invalid input rejection, unknown changed accounts, zero allocations, hypothetical rate provenance, display-only decimals and dynamic translation slot parity.
- Incremental debug/deviceTest/instrumentation assembly succeeded. lintDebug passed with 495 warnings and one hint, no errors.
- Local emulator native/UI suite: ten tests passed in 50.23 seconds. Includes plan create/revise/correct retry behavior, preserving paid history, stale-delete rejection, cashback retry/deleted-purchase protection, superseded-review rejection, queued-chat deletion, camera routing/safe shutter, bilingual finance copy/background resources, transcript/session lifecycle and decimal switching.
- Separate process prepare passed (0.415 seconds), the host force-stopped only the QA package, and recovery passed in a different PID (0.376 seconds). Encrypted entry/account/commit/session survived; stale pending context resolved to the committed entry; fixture rows were cleaned. This is not a claim that an inference resumes after process death.
- Two modified detailed skill guides passed skill-creator structural validation.
- APK certificate inspection: the old delivered APK's public SHA-256 certificate matches the existing local signing key: fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87. Installed-phone certificate and final release APK are still unverified.

The new budget-allocation move retry test was added after this run; see the final focused validation entry below. The actual-model evaluation harness is compile-checked only. Its seed/group controls change unfamiliar examples and isolate cool batches; they do not constitute model training or exhaustive scenario coverage.

Reproducible local commands: tools/onepatch_qa.ps1 -Phase Build, then -Phase Emulator. The script accepts emulator serials only, logs build/test output under ignored .tools/onepatch-local-qa, checks instrumentation pass output, and never selects a USB device. -Phase Cleanup removes only the two QA packages on that emulator.

### Final focused validation

After the allocation fix, the reproducible Build phase succeeded (206 JVM tests, zero failures/errors; lint still no errors, 495 warnings +1 hint). The focused allocation test passed in 18.617 seconds: two confirmations move funds once, produce one allocation/audit row, and reject reusing the request with a changed amount. Earlier passed suites were not rerun unnecessarily.

Both temporary QA packages were uninstalled from emulator-5580; a package listing returned no matching packages, then the owned emulator was shut down. No USB phone was accessed. Device-stage confirmation is pending.
