# Try arq. v0.2.0

**arq. — Balanced Growth**

## Samsung S25 Edge

1. Copy `deliverables/arq-v0.2.0.apk` to your phone and open it.
2. Install it as an update to Ledger AI. Keep the existing app installed: this build uses the same package and original signing key.
3. Open arq. Your existing local records should remain available. Exporting an encrypted backup from Settings before an update is a useful recovery option.

This is a signed development APK for personal testing, not a Play Store release.

## PC phone preview

Double-click **START PC PREVIEW.cmd** in this folder. It opens the Android emulator, installs the latest arq. APK and starts the app. Its 1440 × 3120 display profile follows the S25 Edge's tall screen format; it runs standard Android, not Samsung One UI. Preview records stay on the PC.

The first start may take a few minutes. If this is an empty preview, choose **Explore with sample data**, or create your first account.

## Suggested feedback tour

- Swipe the Home hero cards and financial summaries. Check the Goals row and Monthly Budgets pill.
- Open More → Accounts, then use Back. Open Calendar and tap a transaction.
- Try the separate yellow + button and search in Transactions.
- Compare Light, Dark and System under Settings → Appearance.
- Create a Savings account. Add a Savings transaction from your bank account to that account, optionally choosing a goal. Check both balances and goal progress. Use Savings withdrawal to reverse a contribution.
- Create a Credit account with provider, limit and due day. Record a purchase against it, then use Loans → Record repayment or its linked bill. Principal repayments should not add to spending.
- Try Scan → Take a photo, or choose a receipt image. Review the suggested total and all other fields before saving.
- Try Type it with “Spent 65k at Coffee Shop using BCA yesterday”.

Budget feedback uses your selected boundaries: below 75% **Nice job!**, from 75% **Slow down!**, and from 100% **You Have to Stop**. Unassigned budgets show a neutral setup prompt.

## Current limits

- Capture and Type It stay offline. They use OCR and rules, not a generative language model. OCR review is required; automatic document cropping/perspective correction and structured receipt line-item extraction are not included yet.
- Credit bills reflect recorded outstanding principal. They are not imported bank statements or a full installment/amortization engine. Interest and fees are recorded separately as expenses.
- Existing goal amounts remain starting balances; new linked savings transactions build on them.
- The adaptive launcher icon uses Android's mask and system light/dark resources. Samsung launcher caching and theme behavior still need checking on the physical phone.
- SF Pro Regular, Medium and Bold come from the supplied font pack. Physical S25 Edge testing is still needed for its camera, launcher, font scaling and One UI behavior.
- Broader bank imports, multicurrency, advanced category management and the other explicitly deferred roadmap items remain future work.

Please focus initial feedback on the new visual direction, navigation, readability and the savings/loan flows.
