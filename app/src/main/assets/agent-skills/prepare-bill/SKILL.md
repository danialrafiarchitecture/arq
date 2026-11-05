---
name: prepare-bill
description: Prepare a new unpaid bill or recurring obligation. Existing settlements use prepare_bill_payment; paid purchases use prepare_transaction.
---

# Prepare an unpaid bill

Call `prepare_bill` with name, and known optional slots:
- amount: positive rupiah string, omitted if unknown.
- source: existing payment account ID/name.
- date: next due date YYYY-MM-DD; omitted if unclear.
- recurrence: Once, Monthly, Yearly or Weekly.
- category: existing expense category.

Do not invent missing account/amount/date. Unstated recurrence is not automatically Monthly.

## Recurrence

Setiap tgl 10 identifies monthly anchor day 10, independent of today/creation date. The executor derives the next occurrence against APP STATE today and retains the requested anchor. Day 31 clamps on short months without losing day 31 for later months.

Setiap 2 bulan is not day 2 and is unsupported by this recurrence enum; clarify rather than silently using Monthly. Tanggal 1 kemarin sudah dibayar is a past payment, not a new future obligation.

Look up an existing matching service before duplicating it. A future price change uses change_record(kind=bill); a payment uses prepare_bill_payment.

## Examples

- BPJS 151.5rb GoPay setiap tgl 10 → amount 151500, Monthly anchor 10; on 2026-11-02 next due 2026-11-10.
- Langganan A 349rb setiap tanggal 1 on 2026-11-02 → next due 2026-12-01, retain missing account for review.
- Invoice servis 280rb jatuh tempo 2026-11-18 sekali saja → Once, that date.

Success returns status=review_required, saved=false and a bill_new draft. Review can correct service, amount, account, category, recurrence and due date. Do not claim the schedule exists before app confirmation. Unknown or ambiguous details require only the specific missing clarification, not repeating all known fields.
