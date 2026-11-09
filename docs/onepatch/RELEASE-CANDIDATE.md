# Candidate acceptance — ARQ-ONEPATCH-AIUX-01

This is a candidate, not a completed production release. RC1 was rejected after targeted model failures and its APK removed. Do not reuse its old identity/hash report.

Verified RC2:0.3.0.8-rc2/code20, source `87204a00fb36dad990275aab3ae4039c0b020269`, SHA256 `0f9005efdac034edaf1212829330b4fc4e0dc5dafc2647858b420287ad0e2b4d`. Package/signature checks and offline release assembly passed. The primary app was not upgraded.

The user chose candidate delivery only and explicitly declined changing the primary app at this stage. The acceptance plan below is deferred; it is not authorization to install.

## Reproduce the updated candidate

Run `tools/build_onepatch_candidate.ps1` from this checkout. It builds0.3.0.8-rc2/code20 offline, enables the V2 default, preserves explicit saved feature-flag choices, and uses the existing signing key. Stable source defaults remain0.3.0.7/code19. Output is ignored `deliverables/ARQ-ONEPATCH-AIUX-01`; the script verifies the package, certificate and SHA256. It never installs, publishes, merges or regenerates a key.

Expected package: `com.ledgerai.personal`. Existing certificate SHA256: `fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87`.

## Primary-data acceptance plan

The authorized device tests used a separate QA application. Replacing the primary app is a separate step; obtain the user's decision against the concrete signed APK first.

1. In the current primary app, open Settings and the Backup/export section. Export a fresh encrypted `.ledger` backup using a password the user retains; copy it to the PC and verify the file/hash. Keep the primary APK/version and an appropriate rollback copy. Do not uninstall the primary app or clear its data/Keystore.
2. Verify backup decryption/restore on an isolated copy before upgrading. Compare all financial record IDs/values/relations and counts; do not print user ledger contents or commit them to Git. The earlier synthetic migration fixture is not a substitute for this current-data check.
3. Install the candidate as a signed in-place update only after the preceding gate/consent. Verify startup, schema9-to10 migration, existing records/balances/links, manual entry, a reviewed AI draft, ID/EN and amount display, and main navigation/motion. Avoid test financial writes in the real ledger; use the isolated copy for mutation tests.
4. If a critical regression occurs, stop acceptance. APK downgrade alone is not safe for a migrated database; restore the verified compatible data copy under the existing signing/Keystore identity. Never allow destructive fallback or a blank replacement database.
5. Only after actual upgrade/restore and final acceptance pass: finalize the stable version, verify its release APK, update reports and move the integration PR out of draft. Do not merge/publish from the candidate checks alone.

S25 isolated QA is already cleaned, including its temporary model. Tablet QA was waived. A later device stage must add/clean its own exact artifacts and does not inherit a claim of cleanup from this finished stage.
