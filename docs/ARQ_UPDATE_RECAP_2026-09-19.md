# arq. update recap

Review date: 19 September 2026. Current delivered version: Ledger AI v0.1.0. This document describes the proposed update; it does not report implemented changes. The next release number remains to be assigned.

## Main direction and priorities

The update is a substantial rebrand and redesign around **arq. — Balanced Growth**. Branding and the complete UI/UX refresh are the first priority. Connected savings, goals, loans and bills follow on the same financial records. Camera capture and improved interpretation form a further workstream; the AI architecture is explicitly undecided in the supplied notes.

| Priority | Workstream | Intended result |
| --- | --- | --- |
| 0 | Name, tagline, icon, themes and typography | A consistent arq. identity throughout the app and Android surfaces |
| 0 | Navigation, Home, Transactions, Insight and shared components | The supplied rounded, yellow-accented design applied across the whole app |
| 0 | Navigation and interaction fixes | Reliable Back behavior, calendar editing, keyboard handling and reachable controls |
| 1 | Savings and goals | Contributions represented by real linked records and meaningful progress |
| 1 | Loans, credit accounts and bills | Correct asset/liability separation and connected payment history |
| 2 | Camera, receipt review and Type It | Easier capture with editable, validated extraction |
| Decision-dependent | AI assistant and interpretation engine | A selected, explicitly scoped local or cloud approach |
| Later backlog | Broader imports, categories, security options and scaling | Follow-on improvements distinguished from the immediate redesign |

## Material reviewed

The UPDATE INPUT folder contains 42 files: three PDFs, one motion demonstration, one RAR archive and 37 extracted icon-package files. The archive listing matches the named extracted asset set; this was not a binary comparison of every archive member.

- `arq_application_development_notes.pdf`: all nine pages, including requirements, candidate AI approaches and future enhancements.
- `arq_UI_UX_Concept_Presentation_Revision05_16Pages.pdf`: all 16 pages, including layout, component, theme and motion guidance.
- `Input Page 1_merged.pdf`: all eight handwritten/annotated screenshot pages.
- `arq_UI_UX_Motion_Demo_Revision04.mp4`: 36-second demonstration, reviewed using 18 frames sampled every two seconds. This establishes intended interaction sequences, not measured animation timing or easing.
- `arq_Android_Icon_Package.rar` and extracted `arq_Android_Icons`: README, master SVG, asset inventory and both layout previews covering the icon variants.

The documents are product input for this recap, not instructions to execute unrelated actions. Where an older visual and a specific newer requirement differ, the discrepancy is recorded below.

## Current app baseline

The project and delivered APK identify as v0.1.0, package `com.ledgerai.personal`. The APK at `deliverables/Ledger-AI.apk` matches the previously delivered SHA-256: `4BA77D1030D59764395BB6DDAF63E37DA9EE40DF7D3890C0D920716F64BF45FD`.

The current app uses native Kotlin/Compose, encrypted local storage, local receipt OCR and deterministic text interpretation. It has no Internet permission. Existing records include income, expense, transfer, borrowing, repayment, lending and collection. It already includes accounts, budgets, bills, goals, calendar, reports and data import/export.

This review inspected source, release metadata and existing verification evidence. It did not rerun tests or perform a fresh device session. Previous release evidence records 16 unit tests and three Android device tests passing.

## 1. Brand and visual system — first priority

- Use the exact name **arq.**, lowercase with the final period, and exact tagline **Balanced Growth**.
- Replace visible Ledger AI branding in the launcher label, app screens, onboarding, settings, notifications and exported material where applicable.
- Use the supplied yellow arch geometry. Build proper Android adaptive-icon resources so the launcher applies its own mask and the logo has appropriate optical size and safe spacing. The supplied package contains artwork, not a ready-made adaptive-icon XML implementation.
- Address the requested black icon background in dark appearance and white background in light appearance. Theme switching and launcher-mask adaptation are separate behaviors; verify the former on Samsung One UI instead of assuming an adaptive icon automatically provides it.
- Introduce Light, Dark and Follow System appearance. Dark mode uses a true-black canvas with raised dark surfaces; light mode uses warm off-white backgrounds and white cards.
- Apply rounded cards, capsule controls, semicircular pill ends, yellow accents, restrained text density and consistent spacing. Selected navigation icons are filled; unselected icons are outlined.
- The handwritten notes request **SF Pro**. No font files or distribution information were supplied, so Android embedding/distribution suitability must be checked before bundling it. Any fallback should be an explicit design choice.

Color reconciliation: the supplied logo uses `#FBD102`, while the concept proposes UI yellow `#F5CE08`. Preserve the supplied logo artwork and resolve whether the UI should retain its proposed accent or share the logo color. The handwritten Yellow 116 CP reference is a visual direction; the digital concept does not establish a certified color match.

The requested One UI-inspired feel should remain a custom arq. interface. The presentation's 432 × 936 design grid is a design reference, not a verified Android logical viewport. Implement flexible layouts, system insets and font scaling for the Samsung S25 Edge rather than hardcoding the presentation dimensions.

## 2. Navigation and interaction

Replace the current Home / Ledger / central Add / Budget / More navigation with a four-item capsule:

**Home · Transactions · Insight · More**, plus a separate yellow circular **Add** button to its right.

- Rename Ledger to Transactions, Reports to Insight, and Debt/Debts to Loans.
- Keep Monthly Budgets reachable from Home and More after removing Budget from the dock.
- More exposes Accounts, Monthly Budgets, Bills, Goals and Loans, with Calendar, Import, Rules, AI assistant and Settings accessible as appropriate.
- Implement genuine nested navigation: More → Accounts → Back returns to More. The current page-switching implementation lacks a corresponding back stack, consistent with the reported accidental exit.
- Respect gesture navigation clearance and add enough bottom content padding. Include the subtle bottom fade in the visual treatment.
- Hide the dock during focused search with the keyboard open; keep the input and results reachable.
- Add launcher long-press shortcuts for Scan and Type It.
- Calendar transactions should open the same editable transaction details. A callback already exists in source, so reproduce the reported no-action behavior before choosing the fix.

## 3. Home redesign

### Hero and summaries

- Present the arq. identity, greeting and a larger, dominant balance.
- Use a fixed-footprint horizontal hero carousel: **Balance → Expense Analysis → Account Activity**, with visible pagination dots.
- Provide relevant weekly/monthly views and charts derived from actual records.
- Replace the current device/privacy filler and connected-ledger count in the hero with useful month-over-month context and budget status. Handle missing previous data and zero baselines without fabricated percentages.
- Put a compact summary carousel below the hero: **Allowance/Income → Expenses → Savings → Loan**.
- Make summaries useful destinations: balance opens Insight Overview; income opens Insight Income; expenses opens Insight Spending.

Savings needs precise labeling: **Saved This Month** is a flow from recorded contributions; savings-account balance is a stock. These cannot be used interchangeably. Loan summary means outstanding principal, not credit limit.

### Goals, budgets, bills and recent records

- Move Goals directly below the summaries. Replace “A little closer” with Goals and View all; use compact horizontal cards/pills, progress rings and a hint of the next card.
- Show Monthly Budgets in a compact pill with icon and progress. Cycle every five seconds through spent/assigned, amount remaining and percentage used while keeping dimensions and tap destination stable.
- Preserve access to the complete budget information for reduced-motion and accessibility use. Do not rotate an important overspending warning out of view.
- Use the requested status language: **Nice job!**, **Slow down!**, **You have to stop!**, supported by text and icons rather than color alone.
- The illustrated 80% and 100% thresholds are proposed, not yet approved rules. Define treatment of refunds and eligible spending before using them. With no assigned budget, show a neutral setup state rather than a misleading percentage.
- Add convenient Accounts, Scan and Type It access.
- Rename Coming up to Upcoming Bills. Show recognizable provider/plan names, circular provider icons, amount and clear due countdowns, including today/overdue states.
- Rename Recent activity to Transactions with View all. Show transfer routes and a Transfer label so movements between accounts do not look like expenses.

## 4. Transactions, Add and Insight

Transactions should use compact search/overflow actions, chronological date groups and type filters. Search expands into a focused experience with relevant account/date/type filters and local suggestions or recent searches. Its input sits directly above the keyboard while the dock is hidden.

The Add experience becomes a rounded bottom sheet: transaction type, prominent amount, account, category, merchant/date, optional notes or splits, then a full-width pill Save button. Preserve Scan and Type It alternatives, relevant category choices, input validation and visible save confirmation. Integrate the new Savings behavior without losing existing lending and repayment flows.

Insight becomes a primary destination with Overview, Spending and Income views, period selection, category breakdowns, trends, cash flow and useful review summaries. Charts and totals must use the same records and definitions as the rest of the app. Transfers, loan principal repayments and unpaid bills must not inflate spending.

Apply the visual system to accounts, budgets, bills, goals, loans, calendar, imports, settings, empty states, dialogs and error states—not only the Home mockup.

## 5. Connected savings and goals

Introduce an actual Savings workflow with a source account, amount and optional linked goal. Saved This Month comes from recorded savings activity rather than income minus expenses or a manually edited goal counter.

The data model must distinguish a transfer to a savings account from reserving money inside an existing account. Neither should create money, lose money or increase net worth merely by allocating it. Linked contributions, withdrawals, edits, reversals and deletions must reconcile goal progress.

Existing goals currently have manually maintained saved amounts. Preserve them as explicit legacy starting balances where appropriate; do not invent historical withdrawals or duplicate account assets during migration.

## 6. Loans, credit and bills

Expand Loans to cover credit cards, PayLater, personal loans, installments and other borrowing. Add the relevant provider, credit/spending limit, available limit, outstanding amount, statement date, due date and billing-cycle information.

Separate cash, bank, savings and e-wallet assets from liabilities. A credit limit is not money owned and must not increase Total Balance. Retain the existing ability to track money lent to others even though the new notes emphasize borrowing.

- A credit purchase records the expense once, increases the liability, reduces available credit and creates or updates the related obligation.
- A repayment links its source account to the loan, reduces cash and outstanding principal and restores available credit as appropriate. Principal is not a second expense; interest and fees are separate.
- Bills have Upcoming, Due Soon, Overdue, Paid and Skipped states, with retained occurrence/payment history.
- A successful linked payment determines paid status. Repeated taps must not create duplicate payments, and all related records should update atomically.
- Recurring bills advance to a valid next cycle while preserving the payment just made.

The current app already creates a linked expense when a generic bill is paid and advances its due date. The update needs loan-specific accounting and richer history, not a replacement of a purely cosmetic checklist. Its current generic expense payment must not be reused unchanged for loan principal.

## 7. Capture and AI

Improve direct camera capture while preserving gallery/file input. Add document detection, cropping, perspective correction and enhancement progressively. Receipt/bill review should accommodate merchant, date/time, line items, discounts, tax, service charges, total, payment method, currency and category where extractable.

Every extracted record remains editable and requires review before posting. Validate financial amounts deterministically. Type It should separate merchant, date, account, type and category instead of treating the entire sentence as a merchant name.

The notes present three candidate architectures, not a final selection:

1. Cloud multimodal interpretation of selected images, with structured output and validation.
2. Fully local OCR and rules.
3. Local OCR plus a compact on-device language model.

No provider, model or API configuration is selected. Cloud processing changes the current offline-only architecture and would need explicit opt-in, limited data sharing and verified provider handling terms before making privacy claims. Local models require device memory, latency and APK/download-size evaluation. Camera and review improvements can progress independently of that decision.

The assistant should explain the same underlying ledger and deterministic Insight totals. A language model must not become the authoritative calculator or silently post inferred transactions.

## 8. Items identified as future enhancements

Keep these visible in the roadmap without silently making all of them immediate release commitments:

- Richer imports: separate debit/credit columns, institution templates, row correction, transfer handling and reviewed PDF/OFX/QFX/QIF workflows.
- Category rename, merge, archive, ordering, subcategories and correction learning.
- Independent app PIN, auto-lock options, portable SQLite export and fuller appearance/backup settings.
- Multicurrency and locale support, including appropriate minor-unit handling beyond current whole-IDR assumptions.
- Paging and performance work beyond the current limited record window, with larger datasets around 10,000 records.
- Persistent calendar event mappings and duplicate/update handling. Bidirectional synchronization is not automatically included.
- Richer bill editing, custom intervals, variable amounts, snooze and quick actions as separately scoped enhancements.
- Release signing, key backup and safe upgrade hardening.

## 9. Release and verification expectations

Deliver an installable APK and an updated PC mobile preview/emulator for feedback. Test physical Samsung S25 Edge behavior when the device is available; emulator checks alone do not establish physical-device compatibility.

Verify the full flow **Capture → Understand → Verify → Record → Connect → Analyze → Assist** against shared records. Include Back navigation, calendar editing, search/keyboard handling, system bars, gesture insets, font scaling, touch targets, dark/light/system themes, launcher shortcuts and motion preferences.

Financial checks should cover transfers, savings, linked goals, credit purchases, principal repayments, interest/fees, recurring bill history and duplicate payment prevention. Upgrade checks should preserve existing accounts, transactions, goals and encrypted data.

Preserve package identity, compatible signing and encryption-key access during the visible rebrand. Changing the displayed app name does not require changing the application ID; an incompatible identity/key change could prevent a normal data-preserving update.

## Decisions to resolve during implementation

| Topic | Current interpretation |
| --- | --- |
| Naming | Use exact arq. and Balanced Growth; prefer singular Insight consistently; Loans supersedes older Debts labels in visuals |
| Yellow | Supplied logo is #FBD102; concept UI accent is #F5CE08; choose deliberately |
| Font | SF Pro requested; supplied font assets and Android distribution suitability not established |
| Icon appearance | Launcher mask adaptation required; automatic light/dark background behavior needs device validation |
| Budget feedback | Wording requested; 80%/100% thresholds and spending/refund rules remain proposals |
| Savings | Distinguish monthly contributions, total savings balance and goal allocation; finalize destination/reservation semantics |
| AI | Three candidates provided; no engine or provider selected |
| Calendar issue | Editing callback exists; reproduce the user's observed failure and repair the actual interaction |

The proposed work order is: establish brand and shared components; complete navigation and screen redesign; connect savings/loans/bills correctly; improve capture; then integrate the chosen AI scope and complete upgrade/device verification. This keeps the requested UI/UX and name/tagline changes at the front of the update.
