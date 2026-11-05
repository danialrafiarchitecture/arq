# Migration and compatibility report

Status: integration candidate only, not approved for production installation.

- Actual stable schema is 9; explicit Migration10 performs 9→10. Existing 1→9 migrations remain registered.
- Add account icon and category key columns. Populate category identity from the exact legacy UTF-8 name; preserve name-based relationships and existing IDs/amounts.
- Add eight agent/audit tables. Chat children cascade only with chat session deletion. Financial commit history is not a child of chat. Account adjustments restrict deletion of their linked account.
- No old financial table is recreated, cleared or reset by migration. No destructive fallback is configured.
- Portable encrypted backup v4 adds commit/adjustment/merchant metadata. v2/v3 remain accepted; absent added metadata normalizes to empty. Balance adjustments require consistent direction, amount and audit records. Restore remains atomic.
- Existing model verification constants/files and existing signing credentials remain unchanged.

## Verified local evidence

On isolated API35 emulator emulator-5580: encrypted legacy v5 fixture upgrades through 10; automation remains idempotent. MigrationTestHelper validates v9→10 structure and compares every pre-existing column/row in accounts, entries, budgets, goals, bills, rules, categories, allocations, installments, bill_templates, schedule_history and pending_rewards. A pre-migration database copy remains readable at version 9 with the expected balance, demonstrating fixture rollback-copy preservation.

The expanded fixture initially failed due to an unquoted SQL group column in test insertion; quoted identifiers fixed it and the expanded migration then passed. No production migration was changed to hide that fixture error.

## Required before release

No actual user database, USB phone or tablet has been accessed for this patch. Real upgrade/backup/restore verification on an anonymized copy and signed installed-version compatibility remain pending. Do not describe synthetic migration evidence as verification of the user's real ledger or safe database downgrade. Feature flags are not a rollback strategy.
