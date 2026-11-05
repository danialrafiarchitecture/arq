# Deterministic budgeting

Account balance = opening + received income + incoming transfers + borrowed principal + collected receivables − expenses − outgoing transfers − principal repayments − amounts lent. Deleted and future-dated entries are excluded from today's balances. Net worth additionally subtracts outstanding borrowed principal and adds receivables, so receiving a loan does not create wealth.

Income and expense reports include only their explicit transaction types. Transfers, savings transfers and principal movements never become consumption. Expense split totals must exactly match their parent amount; category reports count splits instead of counting the parent category again.

Simple budgets compare an assigned monthly amount with category spending. Rollover envelopes use cumulative assigned funds and cumulative category spending. Increasing their assigned total adds funding; it does not create an account transaction. Non-rollover plans are explicitly renewed by editing for a new month rather than silently applying an old limit.

Envelope mode computes Available to Assign as cleared balances of included non-credit accounts (floored at zero) minus positive available allocations in active envelopes. Future income cannot enter those balances. Negative Available to Assign exposes existing over-allocation. New allocations are constrained to available funds. Allocation transfers reduce one budget, increase another and append a separate audit record in one database transaction.

Available = assigned − spent. Committed = unpaid scheduled bills for that category through month end, including repeated occurrences and overdue commitments. Free after commitments = available − committed. Marking a bill paid creates an actual expense and advances the schedule atomically. Merely scheduling a bill does not reduce cash or increase recorded spending.

Goal progress is a separate manually tracked target, not an additional financial asset or a reservation counted twice. Suggested monthly goal funding uses remaining target divided by whole months remaining, rounded upward to the nearest rupiah. Interest belongs in a separate expense; principal repayments only reduce debt and cash.
