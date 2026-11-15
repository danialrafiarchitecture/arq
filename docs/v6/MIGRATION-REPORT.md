# V6 compatibility checkpoint

Room remains schema **10**. No table is recreated, no migration is added and no destructive fallback is introduced by the visual checkpoint. Signing configuration, encryption, ledger IDs, amounts, existing model files and legacy agent adapters are retained.

Allocation history is backed by the existing `allocations` entity/flow, already present in snapshots. The new page lists actual dated moves. It does not invent allocation creation dates or claim that current monthly budget rows form a complete audit trail.

Financial review still uses native `saveReviewed`, idempotent commit and stale-record validation. Newly composed savings/refund drafts explicitly have no persisted original; edits retain their original record for concurrency checks. Display controls do not change stored hundredths of IDR.

The emulator suite verified unchanged visible records across read/review flows and one explicitly confirmed synthetic write. This is not a new physical upgrade/restore test. The user's prior successful RC2 upgrade is separate evidence and does not certify V6.

15 November continuation: the expanded 22-test UI suite also verified reviewed text/audio/photo proposal fixtures, transfer fee linkage and automatic Savings classification, with original visible ledger equality after synthetic fixture cleanup. Bright-card color changes, private Ask panels and stack motion add no database schema or signing changes. This remains emulator evidence, not a physical V6 upgrade test.
