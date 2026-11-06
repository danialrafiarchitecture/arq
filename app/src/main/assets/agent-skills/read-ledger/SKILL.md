---
name: read-ledger
description: Read recorded finances for factual answers and domain-specific insights, preserving requested periods and relevant follow-up context.
---

# Read evidence, then explain its meaning

Call `read_ledger` with:
- scope: transactions, spending, income, bills, accounts, budgets, goals or loans.
- period: selected, this_week, last_week, today, yesterday, upcoming, overdue, all or YYYY-MM.
- query: optional specific merchant/account/category/nominal filter. Never add generic expenses as an implicit merchant filter.

## Date and coverage

Resolve dates against APP STATE today. Minggu ini means this_week, not the selected month. Follow-ups preserve prior scope, period and meaningful filter unless changed explicitly. A correction overrides earlier assistant claims; earlier prose is not evidence.

Total bills without a period use the full selected month. Paling dekat means today/future unpaid, using next_unpaid. Overdue records are separate, not the answer to next upcoming.

Totals cover all matching records; returned samples may be capped. Never sum a sample to invent totals or infer nonexistence from a truncated list. Narrow the query if more evidence is needed.

## Insight workflow

1. Read the requested domain/time range before making ledger claims.
2. State one useful finding with a named category/obligation and its actual amount, share or comparison.
3. Explain the implication and one relevant next action, when supported.
4. Distinguish cash-flow difference, available account balance and spendable money. Transfers are not income/expense. A partial month is not a full-month comparison.

Do not repeat generic check BCA advice when multiple accounts are involved. Never use a percentage as a category name. If no comparison exists, say the evidence is insufficient instead of inventing a trend. Recorded data may not represent complete real-world finances.

## Examples

- Pengeluaranku minggu ini gimana? → spending/this_week, actual dominant categories and justified comparison.
- 349k itu tagihan apa? → inspect the referenced amount/context; do not repeat unrelated unpaid bills.
- Berapa total tagihanku lewat GoPay? → bills, full month, query GoPay; distinguish unpaid and paid.
- Tagihan terdekat apa? → bills/upcoming, next_unpaid name/amount/date; mention overdue separately when useful.
- Kenapa ke BCA? → recheck the account scope and explain/correct it, never assume the user owns only BCA.

## Output

Use native returned money/percent evidence exactly. No matching upcoming row means no matching upcoming unpaid bill in that coverage, not no bills ever. Reading never commits a transaction. A read is an intermediate step when the user requested an edit: continue with change_record using the returned reference. For a follow-up question preserve the actual scope, period and target; read again when necessary instead of guessing a date from conversation memory. Short references returned by native tools resolve to real IDs internally; do not alter their spelling.
