# ARQ development workflow

The user authorizes keeping this local project and the private GitHub repository https://github.com/danialrafiarchitecture/arq synchronized after completed patches.

- Read the current worktree and remote state before changes. Preserve unrelated edits.
- Complete appropriate checks, update patch notes with actual results and limitations, then commit and push completed work. Verify the remote commit matches. Never force-push or rewrite history without authorization.
- Keep source, tests, build scripts and useful development documentation in Git. Keep personal ledgers, feedback exports, receipt photos, passwords, signing keys, local SDKs, downloaded models and generated build caches out of Git, even though the repository is private.
- Review staged file names and scan for secrets before pushing. Use selective staging; do not bypass ignore rules for private materials.
- APKs remain local deliverables by default. If publishing release assets is requested, use GitHub Releases rather than committing binaries.
- Report push failures honestly; a local commit alone is not a completed GitHub sync.
- Device QA must preserve the primary ledger and remove temporary test apps/files after testing.

## UI requirements retained from the user

- Every app-owned footer must transition with a gradient, including forms with the keyboard open. Never introduce a solid footer band or a hard cut at the scroll viewport boundary. Fade the actual viewport edge and retain enough end padding for the last control to remain fully readable. Preserve the navigation/IME safe area independently of the gradient.

## Auto Capture invariants

- Capture is explicit opt-in; Manual Review is the default. Listener access and outgoing notification permission are separate.
- Never infer financial account identity from the source package. Never merge on amount/time alone or overwrite protected drafts with late evidence.
- Persist encrypted candidates/inbox before outgoing notifications. Use the shared native reviewed-write path with atomic candidate/ledger/notice transitions and idempotent request IDs.
- No background AI, polling loop, permanent foreground service or blanket battery-exemption request for capture. Lifecycle recovery must remain bounded and permission checked.
- Test using synthetic notifications on an owned emulator. Never use a primary phone, personal transactions or live banking credentials as fixtures. Never certify Samsung battery life from emulator results.

## Distribution verification

- APK signatures, unit/native tests and ADB installation are not proof of Play Protect approval. State the actual distribution/assessment status separately.
- Keep notification-listener functionality opt-in and accurately disclosed. A reported direct-download Play Protect block requires a documented review/distribution follow-up; do not claim a version change alone fixes it.
- Preserve package/signing identity and user data. Do not suppress safeguards, camouflage capabilities or fabricate Google approval. Prepare exact-hash evidence and obtain explicit authorization before submitting a support request or making private artifacts publicly downloadable.
