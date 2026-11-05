# arq. v0.2.1 — feedback update

Based on all ten pages of `Notes v0.2.0.pdf`. The earlier choices remain: fully offline operation, savings transferred into a savings account, budget warnings at 75% and 100%.

## What changed

### Home and visual details

- Added the supplied arch logo beside arq. and Balanced Growth, a menu-style settings icon, an editable profile name, and the day/date. The initial profile name is Dani, following the supplied reference; change it under Settings → Your profile.
- Replaced the flat-yellow balance card with a yellow-to-black gradient and removed the extra IDR/filler labels.
- Added percentage change against the comparable date in the previous month. A dash is shown when there is no reliable positive baseline; no percentage is invented.
- Added summary icons and moved the circular Accounts / Scan / Type it controls into a titled Quick Actions section above Goals.
- Enlarged goal rings, moved their percentages inside, and separated the saved amount from the goal name.
- Reworked the Home budget pill with a pie indicator, percentage and rotating remaining/status/used information.
- Added a line trend to the existing expense analysis card. Its title, amount and chart open Insight → Spending.
- Changed the dock icons to home, currency exchange, bars and three dots, with a bottom-to-transparent fade behind the dock.
- Bills now show the service and subscription/plan on the left, with amount and due countdown together on the right.

### Transactions and entry

- Added the reference-style header, search control, rounded filter pills and a transaction-month dropdown.
- Search now opens as a full-screen page with suggested searches, account/date filters, recent searches, live results and a search field immediately above the keyboard. Recent searches stay on the device and can be cleared there.
- Add Transaction now starts with horizontally selectable type pills, followed by a prominent amount, compact selection rows, merchant, date, optional notes/splits and Save. Scan receipt and Type it are available from the entry sheet.
- Date fields open an actual calendar picker, including transaction dates, bill due dates, goal targets and account statement dates.

### Insight, budgets and More

- Overview now combines income, spending and net cash flow, with income/spending comparison and previous-month differences.
- Spending shows expense-only category proportions and a daily expense trend.
- Income shows earnings-only category proportions and a daily income trend.
- Monthly Budgets now has a gradient overview, remaining/used totals, percentage, compact category rows and allocation controls.
- More uses rounded tool rows, View all tools and direct Light / Dark / System controls.

### Functional fixes

- Goals now have a savings-account setting. Selecting the goal in a new Savings transaction selects its destination automatically.
- Existing goals and contributions are preserved. Old goals without an assigned account need a one-time account choice. Changing a goal's account does not relocate its historical transactions.
- Tapping a bill opens its edit sheet from Bills, Home or Calendar. Service, plan, amount, account, due date, recurrence and category are editable. Payment and optional schedule/calendar actions are inside the sheet instead of cluttering the list.
- Type It's draft clears after a successful confirmation/save. Cancelling the review keeps the draft.
- Scan opens an in-app camera sheet with Gallery access. Capture remains offline; the image passes into the editable OCR review.
- Rules now explain matching, priority, a concrete example and what rules do not change.
- Balances start hidden on launch and return to hidden when the activity re-enters the foreground. Reveal them with the eye shortcut or Settings for the current session. This also covers returning from another app, not only a full restart.

## Rules: how to set them up

1. Open More → View all tools → Rules.
2. Enter a distinctive merchant keyword, for example `spotify`.
3. Choose its category, for example Subscriptions, and add the rule.
4. Try a new Type It description or receipt containing that keyword. Review the suggested category before saving.

Matching ignores letter case and looks for the keyword anywhere in the description. Rules are tried in their displayed order; the first match wins. A specific keyword is safer than a broad word such as `shop`. User rules are checked before the built-in keyword suggestions. Manual category choices still win. Rules do not rewrite old transactions or create payments automatically.

## Current app limits

| Area | Current limit |
| --- | --- |
| AI / OCR | Offline OCR and deterministic rules, not a generative assistant. Totals, dates and categories need review. Automatic document-edge detection, perspective correction and structured receipt line-item extraction remain unavailable. |
| Camera | Platform camera preview and gallery input. No dedicated flash, zoom, lens-switching or crop controls yet. Camera behavior and image orientation need physical S25 Edge confirmation. One temporary capture is retained in private cache and replaced by the next capture. |
| Balance comparison | Uses recorded balances through the comparable prior-month date. With no earlier history or a nonpositive baseline it displays a dash. It cannot reconstruct historical bank balances that were never entered. |
| Goals | New linked savings require a Savings account. Existing manual goal amounts remain starting amounts; selecting an account does not move those funds. Historical contributions retain their original account. |
| Bills / loans | Recorded obligations and principal payments, not imported bank statements or an amortization/installment engine. Interest and fees remain separate expense entries. A recorded payment's original financial fields are protected from casual editing. |
| Budgeting | Current category limits and cumulative rollover envelopes. The existing model still allows one budget per category, rather than a full history of independent allocations for every month. Refunds remain Income unless manually handled otherwise; budget spending is gross expense spending. |
| Imports / currency | IDR, whole-rupiah amounts and the existing reviewed CSV workflow. Broader bank/PDF/OFX/QFX/QIF imports and multicurrency remain future work. |
| Calendar | In-app records and manual calendar export. No automatic two-way calendar synchronization. |
| Device support | PC preview uses a real Android emulator with a tall S25 Edge-style display, but is not Samsung One UI or Samsung hardware. Physical-device camera, launcher and accessibility checks remain necessary. |
| Distribution | A signed personal development APK. Keep the existing installation and install this as an update to retain its local data. |

## Verification and deliverables

The release keeps the original package/signing identity and adds a non-destructive database migration for goal accounts and bill plans. Verification completed on 20 September 2026: **23 unit tests and 4 Android instrumentation tests passed**. The Android checks cover entry/search/date flows, bill editing from Calendar, Type It draft clearing, privacy reset, goal destination routing, camera capture, encrypted storage and bundled offline OCR. Screenshots were reviewed on the S25 Edge-style Android emulator; this does not replace physical Samsung testing. Logs and screenshots are in `deliverables/verification/arq-v0.2.1`.

APK SHA-256: `75AB6E1320FAA956E3E277EA3BA9191F516C004544B40B1D7EB04CC5961E0F3C`.

- APK: `deliverables/arq-v0.2.1.apk`
- PC preview: `START PC PREVIEW.cmd`
- Feedback focus: reference accuracy, full-screen search, goal routing, bill editing from Calendar, Type It clearing, camera/gallery behavior and privacy reset.
