# arq. v0.2.0 release notes

## Included

- Rebrand to arq. — Balanced Growth, supplied arch adaptive icon and supplied SF Pro Regular/Medium/Bold fonts.
- AMOLED black, light and system-following appearance; yellow accents, rounded surfaces, capsule controls and four-tab dock with separate Add button.
- Home balance/analysis/account carousel, monthly/weekly expense view, financial summary pills, linked goal rings, rotating budget summary and upcoming bills.
- Transactions naming and filtered search, Insight tabs and six-month trend, Loans naming, Monthly Budgets reachable through Home and More.
- Bottom-sheet forms, nested Back behavior, launcher shortcuts, transfer route labels and notification dismissal when navigating to prevent covered transaction rows.
- Savings and withdrawals transfer between accounts, optionally link to a goal, and reconcile goal progress from records. Legacy manual saved amounts remain explicit starting amounts.
- Credit-account provider, type, limit, statement/due-day metadata; outstanding/available credit; linked current obligations; principal repayment flow that avoids counting spending twice.
- Bill payment history, skipped recurring occurrence retention, source-account selection for loan bills, duplicate-payment checks and atomic related-record updates.
- Full-resolution camera capture through the installed camera app, gallery OCR, conservative total/date suggestions with raw-text review, and cleaner offline natural-language descriptions.
- Additive Room schema migration from 1 to 2, preserving encrypted storage, package identity, keystore alias and original signing identity.

## User decisions implemented

- Remain fully offline; Internet permission stays absent.
- Savings moves money into a separate savings account.
- Budget warning starts at 75%; stop message starts at 100%, inclusive.

## Validation

Final result: **22 unit tests and 3 Android tests passed**. The Android flow explicitly checked both Dark and Light appearance. APK SHA-256: `8947C62171FF52E9E19FBD174B89CE5B7856060C80F11AEFCC075534AAC72FCB`.

- Unit coverage includes money parsing, existing accounting, budgets, recurrence, CSV/backup behavior, new savings/goal reconciliation, credit principal conservation, selected budget boundaries, ambiguous receipt totals and merchant extraction.
- Android coverage exercises adding/searching a transaction, calendar detail editing, nested Back navigation, budgets, Insight, bill payment and appearance, plus encrypted persistence and bundled OCR without Internet permission.
- A real in-place upgrade was performed on the isolated emulator from the delivered v0.1.0 installation. Before/after visible balances matched: total Rp16.310.000, income Rp8.500.000 and expenses Rp1.440.000. Existing goals remained present. Later test transactions change those balances normally.
- Signing certificate SHA-256 remains `fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87`, matching the delivered v0.1.0 APK.
- Final machine-readable results and screenshots are copied to `deliverables/verification/arq-v0.2.0` after verification.

## Scope boundaries

This is the first testable implementation of the approved priority sequence, not a claim that every future enhancement in the source notes is complete. See `docs/archive/legacy-guides/TRY ARQ V0.2.0.md` for the test tour and practical limits. Automatic cropping/perspective correction, receipt line-item parsing, a generative assistant, complete statement/installment scheduling and the extended backlog remain open. Samsung-specific launcher behavior and physical-device testing remain unverified.

The UI uses the supplied logo yellow `#FBD102` and concept accent `#F5CE08`. Light-theme text uses a darker related color for readability. The original application ID and internal Ledger-prefixed storage identifiers intentionally remain compatible with installed copies.
