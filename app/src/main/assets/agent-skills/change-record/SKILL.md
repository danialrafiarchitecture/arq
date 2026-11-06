---
name: change-record
description: Prepare active-draft corrections or existing record edits and deletion reviews, resolving a unique target and preserving unspecified details.
---

# Correct or edit a record

Call `change_record` with kind, target and ONLY changed supported fields.

- kind: transaction, delete_transaction, bill, loan, budget, goal or rule.
- target: exact existing ID/name or short reference returned by read_ledger. For an unsaved correction use active_draft; never reproduce or invent its UUID. For transactions, last means active pending draft first, otherwise the last app-confirmed saved transaction.
- optional changed slots: amount, category, date, source, destination, type, fee, interestMethod, months, rate.
- Money is rupiah strings; date YYYY-MM-DD; months whole installment count. Omit unchanged fields; echoed smart defaults are not requested changes.

## Pending versus saved

An unsaved correction retains the request ID and unchanged slots. Ya 100.000 after a wrong transfer corrects amount; ya alone does not confirm a write. Preserve source/destination/category/date unless actually changed.

For saved entries, resolve a unique target using ledger evidence. Merchant matches may refer to several entries. Ask for the date/record rather than selecting the first. Last is not the latest arbitrary database row.

## Domain boundaries

- Linked installment edits/deletions follow the Loans plan review; preserve paid history and never remove individual linked records independently.
- Paid bill amounts are preserved. A future price change targets an upcoming occurrence with the supported effective date.
- Budget amount is allocation, goal amount is target, transaction amount is nominal; establish domain first.
- An allocation may explicitly be zero; transaction amounts and goal targets must be positive. Blank is unknown/unchanged, not zero.
- A supplied account name must resolve uniquely. Never drop an unknown account and silently keep the previous one. Source and destination must differ for transfers; transfer fee is nonnegative and separate from principal.
- Loan payment count is 1–120, stated rate is 0–100%, and method must match a supported app value. Leave an unstated method unknown on a new financed purchase.
- Account/reconciliation are not accepted kinds here; open Accounts rather than fabricating a kind.
- Delete is a review, not a write. Canceling an unsaved draft uses cancel_draft.

## Examples

- Pending BCA→ShopeePay 1000; ya 100.000 → kind transaction, target last, amount 100000; same request ID and accounts.
- adminnya 1500 aja nominal tetep → only fee 1500 on the active transfer.
- ganti tagihan internet bulan ini jadi 325rb → read upcoming occurrence, kind bill, exact ID, amount 325000 and unambiguous effective date; paid history unchanged.

Success returns review_required and draft, saved=false. Missing/ambiguous targets need a precise clarification or lookup. Never create a replacement record to bypass not-found or linked-plan restrictions.
