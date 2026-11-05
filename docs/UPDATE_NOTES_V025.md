# arq. v0.2.5 — loan deletion and backup update

This is a focused correction to v0.2.4. All other v0.2.4 features and limits remain as described in [the previous update notes](UPDATE_NOTES_V024.md), except for its old “close plan and preserve history” behavior.

## What changed

- **Delete an entire installment plan:** Loans → open the plan → **Delete entire plan**. The confirmation counts the connected bills and transactions. Confirming permanently removes the plan, its paid and unpaid bills, its purchase or original borrowing transaction, recorded installment repayments, interest/fee transactions and schedule history. Account balances and reports then recalculate. This is irreversible, so export a backup before deleting a real plan.
- **Deletion from a connected record:** If you choose Delete on a linked transaction or installment bill, the app explains that deletion belongs to its plan and opens that plan's settings. Deleting an ordinary transaction or bill continues to use its usual flow.
- **Opening credit balances:** A plan made from an account's opening debt may have no purchase transaction to remove. Deleting that plan removes its bills and repayment transactions, but keeps the account's opening balance. Edit the account if that opening amount also needs to change.
- **Your September 23 backup:** `deliverables/arq-2026-09-23-v025.ledger` is an updated, encrypted copy of the file you supplied. It uses the current backup format, including real cents and category metadata. Your original file remains unchanged. Use the same password you supplied when restoring it.

## Install and try

Install `deliverables/arq-v0.2.5.apk` over the existing app. Export a fresh backup of any changes made since September 23 before restoring the supplied backup: **restore replaces all records currently in that app**. On the phone or PC preview, go to Settings → Restore and select `arq-2026-09-23-v025.ledger` with your existing password.

The PC preview starts with `START PC PREVIEW.cmd` in the project folder and installs the same APK. Its records are separate from the phone's until you restore a backup there. The APK remains offline, and the preview uses the S25 Edge screen aspect ratio in stock Android.
