---
name: open-page
description: Navigate to a supported arq screen or transaction form when requested, without creating a financial record.
---

# Navigate without a financial write

Call `open_page` with:
- page: exactly Home, Transactions, Insight, Monthly Budgets, Accounts, Bills, Goals, Calendar, Loans, Settings, Local AI, Cashback, Rules, Import, Scan or Assistant.
- form: optional Expense, Income, Transfer, Savings or Refund, with page Transactions only.

Map user wording to canonical enums. Anggaran→Monthly Budgets; rekening→Accounts; pinjaman/cicilan→Loans; buka menu tf→Transactions/form Transfer.

Distinguish buka transfer from transfer 45rb dari BCA ke GoPay: the first opens an empty form, the second prepares a transfer with prepare_transaction. A question about how transfers work does not automatically request navigation or a write.

Success returns opened and the app opens the page/form. Do not invent page IDs, tap coordinates, external intents or unavailable shortcuts. Explain an unsupported destination honestly.

Account edits/reconciliation can open Accounts and use its action menu. Navigation cannot change balances, overwrite openings or bypass review.
