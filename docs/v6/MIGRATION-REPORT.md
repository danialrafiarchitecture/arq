> Latest: [v0.3.1.1 report](V0.3.1.1-REPORT.md) and [Settings/motion audit](V0.3.1.1-SETTINGS-AND-MOTION-AUDIT.md). Older candidate results below remain historical.

# v0.3.1 / code22 — latest synthetic upgrade

Actual signed code21→code22 update on the owned emulator passed. Old-release preparation: 3.002s; initial candidate verification: 2.359s. Final rebuilt APK verification passed in2.503s. Entire canonical financial Snapshot, language/decimals, Agent V2, schema10, original signing certificate and external model-directory marker are checked.

The earlier failed test froze demo legacy aliases before the old APK had normalized them. The preparer now invokes that old APK's existing Taxonomy initializer transactionally and proves entries unchanged, budget totals unchanged and all old budget IDs retained or present in taxonomy audit history. Only the settled Snapshot becomes the upgrade baseline. No production migration or normalization logic was changed. No personal ledger or physical phone was used. The directory marker is not a model inference test.

## Historical candidate checks

# V6 compatibility checkpoint

## Signed candidate validation — 15 November 2026

No V6 schema migration was needed: current Room/SQLCipher schema remains10. A fresh **owned emulator** installed the actual old signed 0.3.0.8-rc2/code20, generated a synthetic baseline via its existing VM/Backup APIs, then installed 0.3.0.9-v6-rc1/code21 with `-r`. The entire canonical Snapshot compared equal after upgrade. Language and decimal preferences, Agent V2 default, original certificate and external model-directory marker were checked. Final rebuilt candidate verification passed in2.594s. The marker is not a real model integrity/inference test.

Existing v9→v10 and encrypted v5→v10 migration tests passed in the25-test batch. Reviewed write/restart/idempotency and actual process-death recovery tests also passed. No new destructive fallback, financial-table rebuild or account recreation was added. This is synthetic emulator evidence; the primary phone was never upgraded, cleared, uninstalled or used as a test ledger.

The older paragraphs below record earlier checkpoints, before this upgrade validation. User-specific upgrade/restore remains unverified; no backup of personal ledger data was copied to the PC in this continuation. The APK retains the existing signing certificate and must be installed as an update, without uninstalling the user's app.

Room remains schema **10**. No table is recreated, no migration is added and no destructive fallback is introduced by the visual checkpoint. Signing configuration, encryption, ledger IDs, amounts, existing model files and legacy agent adapters are retained.

Allocation history is backed by the existing `allocations` entity/flow, already present in snapshots. The new page lists actual dated moves. It does not invent allocation creation dates or claim that current monthly budget rows form a complete audit trail.

Financial review still uses native `saveReviewed`, idempotent commit and stale-record validation. Newly composed savings/refund drafts explicitly have no persisted original; edits retain their original record for concurrency checks. Display controls do not change stored hundredths of IDR.

The emulator suite verified unchanged visible records across read/review flows and one explicitly confirmed synthetic write. This is not a new physical upgrade/restore test. The user's prior successful RC2 upgrade is separate evidence and does not certify V6.

15 November continuation: the expanded 22-test UI suite also verified reviewed text/audio/photo proposal fixtures, transfer fee linkage and automatic Savings classification, with original visible ledger equality after synthetic fixture cleanup. Bright-card color changes, private Ask panels and stack motion add no database schema or signing changes. This remains emulator evidence, not a physical V6 upgrade test.
