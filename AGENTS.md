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
