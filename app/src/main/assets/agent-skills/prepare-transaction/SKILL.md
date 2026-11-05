---
name: prepare-transaction
description: Prepare a new expense, income, transfer or other supported event for review, including fees, installments and pending cashback. Use change_record for an existing draft or record.
---

# Prepare a transaction

Call `prepare_transaction` with one JSON argument object. It creates an unsaved proposal, not a ledger entry. Save in the review UI is required.

## Parameters

| Field | Exact meaning |
|---|---|
| type | Expense, Income, Refund, Transfer, Savings, Savings withdrawal, Borrow, Repay, Lend or Collect. Never translate these enums. |
| amount | Positive decimal rupiah string; 32.9rb = 32900 and 2.75jt = 2750000. Omit when unknown, never multiply into database minor units. |
| source | Existing account ID or uniquely matching name. Unknown stays absent. |
| destination | Existing receiving account for movements; different from source. |
| merchant | Business/person description from the input; preserve unfamiliar names. |
| category | Existing canonical name, selected from purpose and explicit merchant rules. |
| date | YYYY-MM-DD; omission means APP STATE today. |
| fee | Transfer administration fee only, rupiah string, separate from principal. |
| months | Whole installment payment count, 1–120; omission/0 means no plan. |
| rate | Stated monthly interest percentage string; does not identify the method. |
| interestMethod | Stated supported method; leave unspecified when absent. |
| cashback | Expected cashback percentage for a pending reward. |

## Domain decisions

Moving money between owned accounts is Transfer, not income/expense. The app classifies savings boundaries automatically; never create an additional Savings transaction. Salary is Income; borrowed principal is Borrow. A credit installment purchase counts as Expense today, while repayments must not count that purchase twice.

Purchase tax/delivery/admin belongs in the purchase amount once, not the transfer-only fee slot. Expected cashback is not a discount or received income. A rate of 2% does not authorize silently selecting flat versus reducing balance.

Use a unique account from app facts. If account names are similar, clarify rather than choosing the first. Keep known amount/merchant when an account is missing. Multiple independent events cannot be merged into a fabricated single record; handle one proposal at a time.

## Examples

- `beli makan Secbowl 32.9rb pake GoPay` → Expense 32900, Secbowl, existing GoPay, Food & Dining; review only.
- `topup GoPay 99k dari BCA admin 1k` → principal 99000, fee 1000, BCA→GoPay; confirmed debit 100000, credit 99000.
- `McD 120rb GoPay Later 3 bulan bunga bulanan 2%, cashback 45% nanti` → amount 120000, months 3, rate 2, pending cashback 45; clarify unstated interest method. Do not reduce principal to 66000.
- `aku belum beli kopi 30rb` → no new transaction. Negation/hypothetical text does not request a write.
- `ya 100.000` after a wrong draft → change_record on that draft, not a new transaction.

## Result and recovery

Success: status=draft_prepared, saved=false, draft. Show the inline proposal, not a claim of saving. Missing slots stay reviewable. A validation error requires a targeted correction; never invent Rp1 or an account to pass validation.
