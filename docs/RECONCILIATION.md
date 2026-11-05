# Reconciliation

Tap an account and enter a statement date plus closing balance. Ledger computes recorded balance through that date and displays statement minus recorded. Negative balances are supported with a leading minus. No adjustment is created automatically. Inspect the ledger to correct missing or erroneous transactions.

Opening balance is assumed to predate recorded transactions; an opening-balance effective date is not yet modeled. Reconciled/cleared flags and automatic matching are not implemented. Import duplicate checks use same date, amount, account, transaction type and normalized merchant name. They are conservative suggestions, not proof of identity.
