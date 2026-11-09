---
name: change-record
description: Prepare active-draft corrections or existing record edits and deletion reviews, resolving a unique target and preserving unspecified details.
---

# Correct or edit a record

Call `change_record` with kind, target and ONLY changed supported fields.

- kind: transaction, delete_transaction, bill, loan, budget, goal or rule.
- target: exact existing ID/name or short reference returned by read_ledger. For an unsaved correction use active_draft; never reproduce or invent its UUID. For transactions, last means active pending draft first, otherwise the last app-confirmed saved transaction.
- optional changed slots: amount, merchant, category, date, effectiveFrom, source, destination, type, fee, interestMethod, months, rate.
- Money is rupiah strings; dates YYYY-MM-DD; months whole installment count. Omit unchanged fields; echoed smart defaults are not requested changes.
- `merchant` changes a transaction merchant only. Use the literal corrected name supplied by the user. It does not rename a bill, loan or goal, and it never selects the target.
- `date` changes a transaction date, a bill due date, or the first unpaid loan payment date. `effectiveFrom` applies a bill price/account/category change from an upcoming occurrence. A future price change does not move the bill due date. Supply both only when the user actually changes both; an unchanged due date stays omitted.
- The app records which edit slots were supplied. Do not generate a changedFields list, a new request UUID, original record replacement, or copied defaults.

## Pending versus saved

An unsaved correction retains unchanged slots. A new-transaction draft keeps its request ID; a correction to an existing-record edit replaces its review with a fresh native request ID so an old review cannot save outdated changes. Never generate either ID yourself. Ya 100.000 after a wrong transfer corrects amount; ya alone does not confirm a write. Preserve source/destination/category/date unless actually changed. A follow-up to a pending bill/loan edit uses its same domain and target, not a new transaction.

For saved entries, resolve a unique target using ledger evidence. Merchant matches may refer to several entries. Ask for the date/record rather than selecting the first. Last is not the latest arbitrary database row.

## Domain boundaries

- Linked installment edits/deletions follow the Loans plan review; preserve paid history and never remove individual linked records independently.
- Paid bill amounts are preserved. A future price change targets an upcoming occurrence with the supported effective date.
- Budget amount is allocation, goal amount is target, transaction amount is nominal; establish domain first.
- An allocation may explicitly be zero; transaction amounts and goal targets must be positive. Blank is unknown/unchanged, not zero.
- A supplied account name must resolve uniquely. Never drop an unknown account and silently keep the previous one. Source and destination must differ for transfers; transfer fee is nonnegative and separate from principal.
- Loan payment count is 1–120, rate is 0–100%, and method must match a supported app value. A method-only change supplies interestMethod; omit rate to retain its current value.
- Loan `source` is the account used to make payments, not the lender/credit account or original purchase account. Payment accounts must be non-credit. A changed due date moves the first unpaid payment; paid due dates and payment records stay fixed.
- Original loan principal, original purchase, lender/credit relation and paid history are immutable in this tool. Do not present a different principal as if it can be saved. A plan with paid history also retains its payment count: explain the supported remaining-payment adjustment or clarify the request.
- For an existing bill, amount, source, category and due date are independent optional edits. A bank-only edit does not need an amount and must keep the actual occurrence price. Bill fee/installment terms require the appropriate Loans workflow, not ignored parameters.
- A new financed purchase still leaves an unstated interest method unknown; this edit tool never creates a new purchase to bypass a missing existing plan.
- Account/reconciliation are not accepted kinds here; open Accounts rather than fabricating a kind.
- Delete is a review, not a write. Canceling an unsaved draft uses cancel_draft.

## Examples

- Pending BCA→ShopeePay 1000; ya 100.000 → kind transaction, target last, amount 100000; same request ID and accounts.
- adminnya 1500 aja nominal tetep → only fee 1500 on the active transfer.
- ganti tagihan internet bulan ini jadi 325rb → kind bill, unique occurrence ID, amount 325000; paid history unchanged.
- Mulai 2026-12-01 harga langganannya 42.500 → amount 42500, effectiveFrom 2026-12-01; omit date so the original due day stays fixed.
- Jatuh tempo tagihan itu pindah ke 2026-12-08 → date 2026-12-08; omit amount and effectiveFrom unless also requested.
- Nama tempatnya Kedai Vantara, bukan Kedai Lama → merchant Kedai Vantara on the existing draft/unique transaction; amount, fee and accounts unchanged.
- Cicilan laptop yang belum lunas dibayar lewat GoPay; berikutnya tanggal 15 → source is the existing GoPay account, date is the resolved complete next-unpaid due date. Do not change paid records or the financed principal.

Success returns review_required and draft, saved=false. Missing/ambiguous targets need a precise clarification or lookup. Never create a replacement record to bypass not-found or linked-plan restrictions.
