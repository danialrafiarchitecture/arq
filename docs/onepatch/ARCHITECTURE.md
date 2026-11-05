# ARQ-ONEPATCH-AIUX-01 — audited architecture

Audit: 5 November 2026. Baseline commit 0ee3dbc. Integration branch integration/ARQ-ONEPATCH-AIUX-01.

Current application: Kotlin/Compose modular monolith; MainActivity routes string page IDs, LedgerViewModel owns application state. Financial storage is Room schema 9 encrypted with SQLCipher; migrations 1→9 are explicit. No destructive fallback is configured. LedgerViewModel and domain services perform financial writes; AgentTools reads snapshots and prepares AiProposal adapters. Reviewed transaction writes include linked fees and installments inside Room transactions, but durable versioned proposal confirmation and global idempotency are not yet established.

Runtime: LiteRT-LM Android 0.16.0; existing Gemma/Qwen assets and verification hashes remain unchanged. Voice has Android on-device SpeechRecognizer (API 31+) and Gemma audio transcription fallback. OCR uses bundled ML Kit; receipt imagery is temporary. Current UI still invokes some orchestration/database operations directly; separating these is part of the integration, not an achieved property.

Existing chat: encrypted AtomicFile journal, 24 messages, no session history. Transcription and receipt instructions currently enter displayed chat. Localization is an exact-copy dictionary with dynamic templates; deep screens and generated prose need further audit.

Target checkpoints:
1. Reproducible baseline and anonymized feedback regression manifest.
2. Five-session encrypted retention adapter, explicit open/close/resume lifecycle, visible/editable transcription and normalized modality boundaries.
3. Typed skill contracts, pending-task slots, entity resolution and financial invariant regressions; reviewed/idempotent execution coordinator.
4. Account reconciliation, compact manual input, locale keys and all-surface localization checks.
5. Unit/integration/migration/UI tests; only then request USB QA authorization. One verified signed release candidate after all gates pass.

The blueprint's module layout is logical; existing entry points must remain compatible. Any unfinished replacement stays behind a feature flag. Native financial arithmetic remains authoritative. Preserve current minor-unit money semantics; do not reinterpret existing Long values as whole rupiah.
