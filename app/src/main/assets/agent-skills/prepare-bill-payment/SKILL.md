---
name: prepare-bill-payment
description: Prepare payment review for a uniquely identified existing bill occurrence using its native amount and paid state, never a fabricated replacement expense.
---

# Settle an existing occurrence

Call `prepare_bill_payment` with:
| Field | Contract |
|---|---|
| target | Existing occurrence ID or a unique exact service name; required. |
| due | Optional occurrence due date YYYY-MM-DD to distinguish repeats. |
| source | Optional existing payment account; omission retains the stored bill account. |
| date | Actual payment date YYYY-MM-DD; omission means today; cannot be future. |

The due date and payment date are different. Do not overwrite one with the other. The amount comes from the resolved bill; this tool does not accept guessed amounts.

For bayar yang tadi, resolve the bill referenced by the preceding read. When several occurrences match, inspect IDs/due dates and choose only an unambiguous intended one. Otherwise ask which month/due date, not which amount to fabricate.

Already-paid returns already_paid=true and needs no second transaction. A request to fix saved payment details does not authorize a second expense.

## Example

Lunasi tagihan ChatGPT Plus kemarin tanggal 1 pake Jago Visa, with today 2026-11-02 → existing occurrence, actual date 2026-11-01, existing Jago Visa, native amount. If no bill matches, clarify; never create an expense of Rp1.

## Result and review

Success returns status=review_required, saved=false, already_paid and bill_settle draft. Display the inline card with service, amount, due date, editable payment account and actual paid date. Only Confirm payment commits.

The native executor handles linked installment principal/interest/fees atomically and prevents repeated payment. Do not create these component transactions yourself. If the bill changed after review, refresh and review the new details rather than silently applying a different amount.
