# Portable data

## CSV

UTF-8, comma-separated, CRLF records, quoted fields with doubled quotes. Headers: `id,date,type,amount,currency,account,destination,merchant,category,note,splits`. Dates use ISO YYYY-MM-DD. Amounts are positive whole IDR integers; direction comes from type. Spreadsheet-formula prefixes in text are escaped with a leading apostrophe. CSV is unencrypted and does not contain the whole application state.

The CSV importer maps one amount column, ISO date, merchant and optional Expense/Income type to a selected account. Without a type column, negative means expense and positive means income. It excludes possible duplicates matching date/type/account/amount/merchant, including duplicates within the file. Every import needs explicit selection and confirmation. Invalid rows stop preview instead of being silently discarded. Transfers require manual review rather than being misclassified as income.

## Encrypted .ledger backup

Byte layout: ASCII `LDGR01` (6 bytes), salt (16), GCM nonce (12), then authenticated ciphertext (includes tag). Plaintext is UTF-8 JSON representing `Snapshot` version 1: currency plus accounts, entries, budgets, goals, bills, rules, categories and allocation history. No proprietary compression or opaque vendor service is required. `Portability.kt` documents the working encryption/decoding implementation. Appearance/lock preferences and deleted records are not included.

Stable UUIDs and ISO dates survive restore. Restore rejects unsupported version/currency, invalid account references, invalid monetary fields and malformed dates before mutation. It replaces all financial tables atomically after user confirmation. Never weaken the active database to make exports easier. Portable SQLite export remains future work.
