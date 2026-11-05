# arq. v0.2.6 — simpler credit installment entry

This update keeps the full-plan deletion behavior introduced in v0.2.5 and fixes the transaction-side installment workflow.

## Credit purchase workflow

1. Tap **+**, choose **Expense**, select a credit or paylater account, then enter the purchase amount, merchant and date.
2. Turn on **Pay in installments** in the same transaction form. Choose the number of months, interest calculation and rate or total interest, first due date, and payment account. The repayment preview shows principal, interest, total and first/last payment amounts before saving.
3. Tap **Save transaction & installments**. The purchase appears once in Transactions. The Loans plan shows its full schedule, and Bills shows each installment in its due month. The purchase is expense spending when made; paying principal later does not count as a second expense.
4. Open an unpaid credit purchase in Transactions to revise its schedule there. An existing automatic one-payment plan can be replaced with your chosen installment plan. Once a payment has been recorded, use Loans to adjust only unpaid installments; paid records stay fixed.
5. To delete a linked purchase, tap **Delete through installment plan** in its transaction details. This opens that plan's settings, where **Delete entire plan** removes the purchase, linked bills and related payment transactions together after confirmation. A linked bill offers the same route.

For a credit account with statement and due days set, the first due date fills from its statement cycle; review or adjust it before saving. An ordinary credit purchase without installments still receives its usual statement bill.

## Files and compatibility

Install `deliverables/arq-v0.2.6.apk` over v0.2.5 without uninstalling. The previously converted encrypted backup `deliverables/arq-2026-09-23-v025.ledger` remains compatible and keeps the same password. Restoring a backup replaces that app's current records, so export a fresh backup first if you have newer data. The PC preview launcher installs this same v0.2.6 APK.
