# arq. v0.2.3 — GPT-6 Astra execution plan

Prepared: 21 September 2026  
Target model: `gpt-6-astra`  
Recommended reasoning effort: `high`; raise to `xhigh` for the Room migration, credit schedule engine, and final defect audit.  
Workspace: `F:\Documents\09 AI\Vibe Coding\BUDGETING APP\Codex`

## Objective

Complete arq. v0.2.3 as an offline Android release that preserves the existing visual system while correcting the financial model for credit purchases, installment schedules, bill occurrences, savings interest, budgets, categories, reminders, and account details.

The finished work must include:

- a working upgrade from the current encrypted Room v5 database;
- an installable APK signed with the same application identity/certificate as v0.2.2;
- a desktop Android emulator preview using a 19.5:9 Galaxy S25 Edge representative viewport;
- automated financial-domain and migration tests;
- focused Compose UI tests and a manual screenshot review;
- update notes and a short testing guide for the user.

## Instruction and source priority

When sources disagree, use this order:

1. `docs/design/UPDATE_V023_PRODUCT_RECAP.md`
2. `docs/design/CREDIT_TRACKING_PRODUCT_DECISIONS.md`
3. The user's correction that Home, icons, Quick Actions, Goals, and existing cards must remain visually unchanged unless specifically named.
4. Approved mockups in `docs/design/`.
5. `References/credit tracking.md` as research input.
6. `Ledger_AI_Codex_Master_Prompt.md` as the original broad product brief.
7. Existing v0.2.2 behavior when it does not conflict with the sources above.

The old working name and old visual directions in the master prompt do not override the current `arq.` brand or the approved current UI.

## Non-negotiable boundaries

- Keep financial data and processing offline.
- Do not remove existing Home sections.
- Do not replace existing icons or redesign cards that were not named in the update.
- Do not count credit principal repayment as spending.
- Do not silently rewrite paid installments or historical financial events.
- Do not use floating-point money calculations.
- Do not use destructive Room fallback migrations.
- Do not change the package/application identity or signing identity.
- Do not stop after a partial phase. Continue through APK and emulator verification unless an actual destructive conflict or unavailable required dependency blocks progress.

## Phase 0 — baseline and safety gate

1. Read the two approved product documents, current update notes, current test guide, database schema, and all files under `app/src/main/java/com/ledgerai/personal`.
2. Inventory all existing user-visible flows and capture the current Home, Bills, Loans, Accounts, Account Details, onboarding, and lock screens.
3. Run the current v0.2.2 unit tests, Android tests, lint/build checks, and assemble the baseline APK.
4. Record current test counts, version values, APK hash, signing certificate fingerprint, and emulator dimensions.
5. Confirm the SF Pro files already present in `app/src/main/res/font` and reuse them.
6. Do not initialize Git unless the user separately requests it. Keep generated backup/export artifacts in a clearly named local verification directory.

Gate: no implementation starts until the baseline builds or the exact pre-existing failure is documented.

## Phase 1 — domain model and Room migration

Design the migration before changing screens. Prefer explicit entities and foreign-key-like IDs over encoded strings.

### Required concepts

- Credit purchase: the original economic expense linked to a liability account.
- Credit plan: financing terms for one purchase.
- Schedule item: one dated principal/interest/fee obligation.
- Bill template: recurrence definition.
- Bill occurrence: stable dated obligation with independent status.
- Payment record/allocation: links cash movement to liability principal and finance charges.
- Category identity and aliases: canonical category plus normalized duplicate detection.

### Recommended schema direction

The exact names may change after auditing the code, but the design must represent:

- `CreditPlan`: origin entry, credit account, default payment source, principal, method, monthly rate, term, statement date, first due date, current schedule version, status.
- `InstallmentScheduleItem`: plan, sequence, due date, principal, interest, fee, total, status, manual-adjustment flag, paid entry references.
- `BillTemplate`: recurrence and presentation metadata.
- `BillOccurrence`: template/plan link, due date, amount, status, payment reference, paid timestamp.
- `CategoryDefinition`: stable ID, display label, normalized label, income/expense kind, custom/active flags.
- `CategoryAlias`: normalized alias mapped to a canonical category.

Retain original category text on historical entries while adding a canonical category reference for reporting. Preserve or migrate old IDs used by current bills and installments.

### Migration requirements

1. Increase the Room schema from v5 without destructive migration.
2. Convert current installment plans and installment-linked bills into plan/schedule/occurrence records.
3. Convert recurring active bills into templates plus occurrences without duplicating already paid items.
4. Preserve historical entries, deleted flags, bill links, amounts, and dates.
5. Map category aliases such as `Tax & Fees` to `Fees & Taxes` while retaining historical display text.
6. Preserve old automatic-account postings and prevent them from being generated twice.
7. Export the new Room schema JSON.
8. Add a migration test that starts from the checked-in v5 schema and verifies row counts, totals, links, and representative old data.

Gate: migration tests pass before new data is written by UI flows.

## Phase 2 — deterministic financial engines

Implement pure Kotlin calculators before repositories or Compose UI.

### Statement-cycle calculator

- A purchase belongs to the first statement closing on or after its posting date.
- If only a transaction date exists, treat it as the posting date.
- The due date is the first configured due day after that statement date.
- Clamp days 29–31 to the last valid day of shorter months.
- Subsequent monthly installments retain the configured due day with the same clamping rule.

Required scenario: statement day 15, due day 1, purchase 20 September 2026 → cycle 16 September–15 October, statement 15 October, first due 1 November.

### Installment calculator

Support:

- monthly flat rate on original principal;
- monthly rate on remaining balance using equal principal;
- total-plan percentage;
- fixed total interest amount;
- manual provider schedule.

Store rates as scaled integers or another exact Room-compatible representation. Parse both comma and dot decimal separators with `BigDecimal`. Round money only at defined installment or final-total boundaries.

Required flat-rate scenario for Rp200.000 at 2.5% monthly:

- one payment: Rp205.000 due 1 November;
- three payments: Rp71.667, Rp71.667, Rp71.666; total interest Rp15.000; total Rp215.000;
- six payments: total interest Rp30.000; total Rp230.000; deterministic final rounding.

Required three-payment reducing-balance scenario with equal principal:

- interest approximately Rp5.000, Rp3.333, Rp1.667;
- total interest Rp10.000;
- total repayment Rp210.000.

### Manual schedule reconciliation

- Permit editing unpaid principal, interest, fee, and total components.
- Mark edited rows as manually adjusted.
- Show the remaining reconciliation difference.
- Offer `Apply to final payment` and `Distribute across remaining payments`.
- Block save unless principal equals financed principal and every total equals its components.
- Keep the calculated baseline for `Reset to calculated`.
- Never alter paid rows. Later corrections must be new adjustments or schedule versions.

### Daily savings-interest calculator

Use each day's recorded closing balance:

`daily interest = daily closing balance × annual rate ÷ days in that calendar year`

- Divide by 365 in normal years and 366 in leap years.
- Retain high precision across days and round the posting-period total once using the documented rounding mode.
- Gross interest posts to `Interest & Rewards` income.
- Tax is a percentage of gross interest and posts to `Fees & Taxes`.
- Admin and card fees post separately to `Fees & Taxes`.
- The calculation period must be explicit and idempotent so reopening the app cannot double-post it.

### Budget envelope calculator

- One independent allocation per category and month.
- Preserve allocation history.
- Carry only unused prior envelope balance forward when rollover is enabled.
- Gross expense spending consumes the envelope.
- Refunds remain income unless explicitly linked or reclassified.
- `Slow down!` begins at 75%; `You Have to Stop` begins at 100%.

Gate: exhaustive focused unit tests pass for date boundaries, leap years, rounding, rollover, manual adjustment, and duplicate prevention.

## Phase 3 — transaction and account write flows

1. Update credit purchase entry so the purchase remains one expense and also creates/updates liability state.
2. Generate the statement assignment and selected schedule atomically with the purchase.
3. Support creating or changing a plan from the purchase detail in Loans without duplicating the purchase expense.
4. Record repayment as cash-to-liability movement; create separate interest/fee expense components.
5. Add transfer fee input. Source debit equals transfer plus fee; destination credit equals transfer; fee is a linked Fees & Taxes expense.
6. Replace fixed monthly savings interest input with annual percentage configuration and daily-balance posting.
7. Put credit statement day/due day and automatic account charges under Account `More Details`.
8. Apply interactive Indonesian grouping separators to every monetary input while preserving cursor behavior and exact numeric parsing.
9. Make multi-record writes transactional and idempotent.

Gate: repository/integration tests prove no double counting and no partial linked write.

## Phase 4 — Bills and Loans behavior

### Bills

- Select a month by due date.
- Show grand total, paid, unpaid, and overdue.
- Consolidate credit obligations by credit account and due date.
- Opening a consolidated row shows the purchases and components included.
- Regular services/subscriptions remain available through the existing category carousel.
- Paying early or late changes status but does not move the obligation's assigned month.

### Loans

- Group plans and purchases under the liability/credit account.
- Show original purchase, category, purchase date, statement cycle, statement date, due date, method, rate, total finance charge, schedule, progress, and remaining debt.
- Keep filters for All, Active, and Settled.
- Allow plan selection and manual schedule correction from the purchase detail.
- Show the payment source separately; do not group the debt by the payment-source account.

Gate: the Rp200.000 GoPayLater scenario is correct across Transactions, September spending, Loans, November Bills, repayment, and reports.

## Phase 5 — categories and duplicate detection

1. Seed the approved compact taxonomy.
2. Map old defaults into canonical categories and aliases.
3. Normalize Unicode, case, surrounding/internal spaces, punctuation, and `&`/`and` equivalents.
4. Block exact normalized duplicates.
5. Warn about close matches without automatically merging uncertain custom categories.
6. Let users retain custom categories and manage aliases.
7. Update rules, import, receipt parsing, natural-language categorization, icons, budgets, and reports to use canonical IDs.
8. Do not display transaction types such as transfer, refund, savings contribution, or principal repayment in expense-category selection.

Gate: existing transactions remain reportable and new duplicate categories cannot be created through any entry path.

## Phase 6 — reminders and scheduling

1. Replace broad 15-minute polling where practical with efficient, idempotent scheduling.
2. Schedule bill notifications one day before and on the due date in Asia/Jakarta/local device time.
3. Schedule transaction check-ins at six-hour intervals inside the allowed 06:00–22:00 window; use 06:00, 12:00, and 18:00 unless an existing approved behavior specifies otherwise.
4. Send a check-in only if no new transaction was recorded during the preceding six hours.
5. Reschedule after reboot, date/time changes, and relevant bill edits through WorkManager-compatible flows.
6. Keep lock-screen notification content private.

Gate: worker tests cover duplicate execution, timezone/day rollover, notification permission denial, and bill changes.

## Phase 7 — UI implementation with preservation audit

Use the current app as the component source of truth. The mockup glyphs do not authorize icon replacement.

### Home

Preserve this order:

1. hero carousel;
2. metric pills;
3. Quick Actions;
4. Goals;
5. Monthly Budgets;
6. Upcoming Bills;
7. Transactions.

Keep the current logo, icons, circular Quick Actions, goal cards, budget pie card, yellow gradient, card shapes, and navigation. Adjust only hero internal spacing/readability, add a `Budget` section label around the existing card, and fix S25 Edge proportions.

### Other UI work

- Bills and Loans follow the approved mockups and responsibilities.
- Account Details becomes transaction-first, with `View all` filtered to the account and administrative settings under `More Details`.
- Onboarding becomes progressive and uses existing arq. colors/components.
- Lock becomes calm and minimal with a proportionate biometric action.
- Bottom dock retains the black-to-transparent fade; pressed/ripple states clip to each pill or circle.
- Use the existing SF Pro font files through one shared type scale.
- Use existing Material icons already present in the app unless a genuinely new action requires an icon.

Review at 1440×3120 or another exact 19.5:9 viewport, plus keyboard-open and system-inset states.

Gate: side-by-side screenshot audit shows no unapproved Home component, icon, or card redesign.

## Phase 8 — validation matrix

### Unit tests

- statement/due cycles, including month ends and leap years;
- all interest models and rounding;
- manual schedule redistribution and invalid schedules;
- daily-balance annual interest and tax;
- bill occurrence generation and idempotency;
- budget history and cumulative rollover;
- category normalization, aliases, and duplicate detection;
- monetary text transformation and parsing;
- transfer fee accounting.

### Room/integration tests

- v5 → new schema migration;
- encrypted database close/reopen;
- linked credit purchase creation;
- payment allocation without expense duplication;
- recurring bill template to occurrence generation;
- backup/export/import compatibility or an explicit backup format-version migration.

### Compose/instrumentation tests

- Home retains Quick Actions, Goals, Monthly Budgets, Upcoming Bills, and Transactions;
- credit account More Details contains statement and due settings;
- account transaction filtering;
- plan preview and manual correction;
- Bills paid/unpaid/overdue totals;
- Loans account grouping and purchase details;
- amount separator behavior with cursor edits;
- onboarding, lock, biometric fallback, and notification-permission denial;
- dock fade and clipped pressed states where testable.

### Manual scenarios

1. Fresh install and onboarding.
2. Upgrade from a v0.2.2 database populated with bank, savings, credit, bills, budgets, and an installment plan.
3. The full McDonald's GoPayLater scenario.
4. Manual change from Rp71.667 to Rp72.000 and reconciliation of the final installment.
5. Savings interest across February in a leap year.
6. Early and late bill payments while retaining the due-month totals.
7. Category duplicate attempts such as `Tax & Fees`, `tax and fees`, and spaced/punctuated variants.
8. S25 Edge viewport with keyboard, long merchant names, large rupiah amounts, dark mode, and light mode where supported.

## Phase 9 — release and deliverables

1. Set `versionName = "0.2.3"` and increment `versionCode` once release validation passes.
2. Assemble the release/test APK using the existing signing identity.
3. Verify install/upgrade on the emulator without clearing prior app data.
4. Calculate and record the APK SHA-256 and signing certificate fingerprint.
5. Save the APK as `deliverables/arq-v0.2.3.apk`.
6. Save representative screenshots under `deliverables/verification/arq-v0.2.3/`.
7. Launch the app in the desktop emulator at the S25 Edge representative viewport and leave it ready for user testing.
8. Create:
   - `docs/ARQ_V0.2.3_UPDATE_NOTES.md`;
   - `docs/archive/legacy-guides/TRY ARQ V0.2.3.md`;
   - updated `docs/DATABASE_SCHEMA.md`;
   - a validation report containing test totals, APK hash, signing fingerprint, known limitations, and any assumptions.

## Completion definition

The update is complete only when:

- all 48 approved requirements are implemented or explicitly documented as impossible with a concrete technical blocker;
- the v5 migration preserves existing encrypted user data;
- the McDonald's credit example matches the approved values and dates;
- Home passes the preservation audit;
- the unit, migration, and focused Android tests pass;
- the APK installs as an upgrade;
- the S25 Edge emulator preview is visible and usable;
- the user receives the APK, update notes, test guide, and validation evidence.

## Progress communication for Astra

- Start with a short baseline update.
- Report after each gate with what passed, what changed, and the next risk being resolved.
- Do not narrate routine commands.
- Ask the user only when a destructive choice, missing credential, or genuine requirement conflict prevents safe progress.
- If a late defect is found, fix it and repeat only the affected validation plus the final release smoke test.
