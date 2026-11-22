# ARQ — P0 AI Reliability Recovery Report (`0.4.0-rc5`)

- **Branch**: `feature/release2-contextual-finance`
- **Version**: `0.4.0-rc5` (`versionCode = 32`)
- **Database Schema**: Room v14 preserved (no destructive migration or schema bump; `ActiveTaskContext` `schemaVersion = 3` extended backward-compatibly with nullable/defaulted fields).

## Summary of P0 Failures & Verified Fixes

### Failure 01 — Multi-Turn Context Loss
- **Root cause**: `ContextualFinance.fast` and `ModelFirstTurn` only persisted `lastReadArguments` on narrow fast paths; `ActiveTaskContext` / `AgentConversation` did not track `activeTopic`, `activePeriod`, or `lastDomains` across analytical turns, so follow-up questions like *"Yang paling bikin boros apa sih?"* lost prior period/scope.
- **Fix**:
  - Extended `ActiveTaskContext.kt`, `AgentConversation.kt`, and `LedgerViewModel.kt` with `activeTopic`, `activePeriod`, `lastDomains`, and `sessionEpoch` (preserving `schemaVersion = 3` compatibility in `SqlChatSessions`).
  - Added `ArbitratedIntent.CONTEXTUAL_FOLLOW_UP` in `IntentArbitrator.kt`, pre-hydrating fresh `spending` + top-contributor facts for the preserved `activePeriod` in `AgentOrchestrator.kt` (when local LLM is installed) or rendering a grounded deterministic spending-driver summary in `ContextualFinance.kt` (when LLM is unavailable).

### Failure 02 — Narrow Fast-Path Hijacking on Compound Queries
- **Root cause**: `ContextualFinance.fast` previously intercepted any query matching a single obligation keyword (`tagihan`/`cicilan`) and a question token, returning `"Tidak ada kewajiban belum dibayar yang tercatat untuk YYYY-MM."` for compound multi-domain safe-to-spend questions. Additionally, the Indonesian verb `"buat"` in `"aman buat gw pakai"` initially risked false-positive matching budget creation.
- **Fix**:
  - Created `IntentArbitrator.kt` (`COMPOUND_MULTI_DOMAIN_ANALYSIS`, `CONTEXTUAL_FOLLOW_UP`, `PAYLATER_OBLIGATIONS`, `SINGLE_DOMAIN_*`, `BUDGET_PLANNING`, `BUDGET_EDIT`) using explicit domain detection, complexity gating (`matchedDomains.size >= 2`), and positional verb-to-budget proximity (`"buat gw pakai"` excluded from budget creation).
  - Created `FinancialOverviewProjection.kt` and added `CapabilityDomain.OVERVIEW` (`CapabilityFacts.kt`) + `read("overview")` (`AgentTools.kt`) combining liquid balances, protected reserves, period income/spending, canonically reconciled unpaid/overdue obligations, PayLater totals, committed remaining budgets, and explicit `missingData` disclosures.

### Failure 03 — Budget Planner Rejecting Limited (< 3 Months) History
- **Root cause**: `BudgetPlanningEngine.recommend` threw `require(request.historyMonths in 3..6)`, `BudgetPlanLanguage.months` only parsed `3..6`, and when 0 completed prior months existed, current active-month activity (`actualRows`) was ignored in category baseline estimation and reported as `0` observed months.
- **Fix**:
  - Updated `BudgetPlanningEngine.kt` (`historyMonths in 1..12`), fallback to active-month totals and category spend when `observed.isEmpty() && actualObserved`, added `requestedHistoryMonths`, `observedCompletedMonths`, `missingInformation`, and `confidenceLevel` (`high` / `preliminary` / `baseline_only`) on `BudgetPlanningEvidence`.
  - Updated `BudgetPlanLanguage.kt` (`1..12` months) and `BudgetAgentSkill.kt` to report requested analysis window vs observed completed months + active month clearly.

### Failure 04 — Blocked Relative Percentage & Delta Budget Edits
- **Root cause**: `BudgetPlanLanguage.revision` explicitly returned `null` for relative/delta verbs (`turunin`, `kurangi`, `naikin`, `tambahin`, `cut`, `lower`, `raise`, `by`, `sebesar`) lacking `jadi/ke/to`, and `validateModelEdits` rejected calculated amounts not literally present in user text.
- **Fix**:
  - Updated `BudgetPlanLanguage.kt` to parse clause-separated percentage edits (`±X%` via `BigDecimal` + `RoundingMode.HALF_UP`) and rupiah delta edits while preserving untouched rows, preventing verb bleed across compound clauses, and still rejecting impossible reductions where `delta > currentAmount`. Updated `validateModelEdits` to validate against resolved relative targets.

### Failure 05 — PayLater Totals Double-Counted (2×)
- **Root cause**: `FinancialObligations.read` summed both synthetic residual `credit-<loan.id>` bills and active `InstallmentPlan` bills without reconciling against `-Finance.balance - reservedPrincipal`, failed to exclude `Closed`/`Cancelled`/`Replaced` plans or deduplicate `(installmentId, due)` slots across schedule versions, and missed `Account.loanKind == "PayLater"` accounts whose names lacked the `"paylater"` substring (e.g., Kredivo). Meanwhile `PlanEditing.reviseReviewedPlan` and `correctReviewedUnpaid` did not call `syncCreditBills`.
- **Fix**:
  - Updated `FinancialObligations.kt` with `ObligationContribution` breakdown, canonical `(installmentId, due)` slot deduplication (preserving distinct active plans on the same provider), closed/cancelled plan exclusion, live `credit-<loan.id>` residual reconciliation matching `LedgerViewModel.syncCreditBills`, and `loanKind == "PayLater"` + PayLater alias scoping (excluding unrelated utilities from PayLater totals).
  - Wired `syncCreditBills(setOf(plan.loanAccount))` into `PlanEditing.reviseReviewedPlan` and `PlanEditing.correctReviewedUnpaid`.

## Automated Verification Evidence
- **Unit tests (`:app:testDebugUnitTest --offline '-Pkapt.incremental.apt=false'`)** after final edits: **422 tests, 0 failures, 0 errors, 0 skipped** across 60 test classes, including:
  - `P0AiReliabilityRecoveryTest`: **12/12 passed**
  - `HardeningScenarioTest`: **68/68 passed**
  - `Release2FinanceTest`: **5/5 passed**
  - `Rc3PersonalizationTest`: **11/11 passed**
  - `MyBcaCaptureParserTest`: **10/10 passed**
