# GPT-6 Astra handoff prompt — execute arq. v0.2.3

Work in:

`F:\Documents\09 AI\Vibe Coding\BUDGETING APP\Codex`

Use GPT-6 Astra with high reasoning effort. Increase effort for the Room migration, credit calculation engine, and final defect audit if needed.

Implement and finish arq. v0.2.3. Do not stop after analysis, scaffolding, or a partial feature. Continue through database migration, implementation, tests, APK packaging, documentation, and a working 19.5:9 desktop emulator preview.

Read these first, in order:

1. `docs/GPT6_ASTRA_V023_EXECUTION_PLAN.md`
2. `docs/design/UPDATE_V023_PRODUCT_RECAP.md`
3. `docs/design/CREDIT_TRACKING_PRODUCT_DECISIONS.md`
4. `docs/ARQ_V0.2.2_UPDATE_NOTES.md`
5. `docs/archive/legacy-guides/TRY ARQ V0.2.2.md`
6. `docs/DATABASE_SCHEMA.md`
7. `References/credit tracking.md`
8. `..\Ledger_AI_Codex_Master_Prompt.md`

Treat the first three documents and the user's latest corrections as authoritative. The research and master prompt are supporting context. Preserve the current `arq.` brand and current UI when older documents conflict.

Critical UI constraint: the Home screen must retain the hero carousel, metric pills, Quick Actions, Goals, the existing Monthly Budgets pie card, Upcoming Bills, Transactions, current Material icons, logo, yellow gradient, shapes, and component styling. Correct only the named spacing, readability, section-label, S25 Edge, fade, and pressed-state issues. Mockup glyphs are layout representations and are not replacement icons.

Critical accounting constraint: a credit purchase is one expense plus a liability. Principal repayment reduces the liability and moves cash; it is not another expense. Interest and fees are separate expenses. Bills aggregates dated obligations by due month and credit account. Loans explains the purchase-level plans behind them.

Required acceptance scenario:

- GoPayLater statement day 15 and due day 1.
- McDonald's purchase Rp200.000 on 20 September 2026.
- It belongs to the cycle ending 15 October and is first due 1 November.
- At 2.5% monthly flat interest, one payment is Rp205.000.
- Three payments total Rp215.000 and schedule as Rp71.667, Rp71.667, Rp71.666 on 1 November, 1 December, and 1 January.
- The percentage and unpaid payment components are editable.
- A manual Rp72.000 second payment can be reconciled through the remaining unpaid amount.
- September spending remains Rp200.000; repayments do not duplicate that spending.

Savings interest uses daily recorded closing balances and Actual/Actual calendar-year denominators: divide by 365 in normal years and 366 in leap years, retain precision through the period, and round the total once. Tax is a percentage of gross interest.

Maintain offline operation, integer rupiah accounting, SQLCipher, Android Keystore, Room migrations, backup compatibility, and the existing application/signing identity. Do not use destructive database migration or initialize Git without an explicit user request.

Follow the gates in the execution plan. Use pure Kotlin unit tests for financial calculations, Room migration/integration tests for persistence, focused Compose tests for critical flows, and an emulator screenshot audit for visual preservation. Avoid tests that merely mirror trivial implementation.

Deliver:

- `deliverables/arq-v0.2.3.apk`;
- `deliverables/verification/arq-v0.2.3/` screenshots and validation evidence;
- `docs/ARQ_V0.2.3_UPDATE_NOTES.md`;
- `docs/archive/legacy-guides/TRY ARQ V0.2.3.md`;
- updated database documentation and Room schema;
- APK SHA-256, signing fingerprint, test totals, and material limitations;
- the app running in a desktop emulator at a Galaxy S25 Edge representative 19.5:9 viewport.

Communicate briefly at meaningful gates. Infer routine implementation details and continue autonomously. Ask only if a destructive action, missing credential, or genuine unresolved product conflict blocks safe progress.
