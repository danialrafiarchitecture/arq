# Migration and compatibility report

## 9 November review-binding compatibility

Signed0.3.0.8-rc2/code20 candidate verification passed using the existing certificate. User chose APK delivery only and prohibited replacing the primary app for now. Primary remains0.3.0.7/code19, with its model hash verified; both QA packages/roots were removed. Actual user-ledger upgrade/restore remains unperformed and must not be inferred from candidate signing or synthetic fixtures.

Schema10 and the existing additive migration are unchanged. No database/model/signing asset is replaced. New optional proposal metadata preserves decoding of stored V1 JSON. Price-only bill and unchanged-source loan retry payloads preserve their legacy layout. Review bindings modify supported fields through the existing financial/recurrence engine; paid history and original financed principal remain fixed. New local review tests pass; real primary-app upgrade and actual-current-ledger restore remain unverified until the explicit final device stage.

## 7 November compatibility/cleanup verification

This checkpoint adds no schema migration, signing credential or model replacement. A real S25 Edge QA prepare/force-stop/recover sequence preserved encrypted financial/chat/commit/task fixtures across process IDs and cleaned its rows. The V2-disabled legacy navigation test preserved its financial snapshot. These are isolated-app tests, not a primary-app upgrade or a user-ledger restore.

All owned phone QA packages/external roots/staging APKs were removed and verified. The primary application remains v0.3.0.7/code19 with its model intact. Actual network-off testing restored the original radio states and connectivity. No user financial table was read for mutation/reset or migrated during this device stage. A verified pre-upgrade primary backup/restore and signed upgrade are still required before release.

## Device continuation compatibility — 6 November 2026

S25 Edge QA uses a separate benchmark package and synthetic records. No primary user database was opened, migrated, reset or overwritten. The primary model was read only to create the isolated QA copy. The installed primary APK certificate was inspected read-only and matches the existing key/previous deliverable: SHA-256 fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87. No signing credentials were generated.

This continuation adds no schema change: schema10 and the explicit 9→10 migration remain unchanged. Previous synthetic encrypted migration/copy/recovery evidence remains valid within its stated scope. Actual primary APK upgrade and anonymized real-ledger restore are still unverified; certificate compatibility alone is not upgrade/data-preservation evidence. Tablet QA was waived by the user.

Historical checkpoint evidence follows; earlier pre-device statements describe those earlier stages.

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

## Additional compatibility evidence

No schema change was needed for this continuation; schema remains 10. Existing public plan/edit APIs are retained as adapters. The old delivered v0.3.0.7 APK and existing signing key have matching public SHA-256 certificate fingerprints (fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87); no credential was regenerated. This is not yet verification against the phone-installed app or the final new release.

The isolated emulator process-recovery pair confirms SQLCipher records, a committed reviewed transaction and chat context can be reopened in a different process. All process-test fixture rows were removed afterward. No user backup/phone/model was read or changed.
