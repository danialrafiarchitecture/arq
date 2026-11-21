# Encrypted persistence and migration

Migration14 creates five tables and indexes in the existing Room SQLCipher database. Both schema exports are checked in. The migration contains no updates, drops or copies of rc2 financial tables. Database initialization serializes first-use access to the existing wrapped key.

| Table | Purpose |
|---|---|
| ai_memory | UUID, typed slot and scope mapping, bounded value, consent, timestamps, verification, revision, confidence and per-record expiry. EPISODE identifies a compact structured note. |
| memory_source | Event identity plus slot prevents replay of the same source. Session and reason provide provenance. A marker can outlive its deleted value. |
| memory_revision | Review timestamps and versions for a current record. Historical sensitive content is not preserved as a second copy. |
| memory_token | Lowercase lexical terms keyed by term and memory ID. Foreign-key deletion removes index entries. |
| memory_observation | Distinct foreground review event, source session, scenario and time. |

Confirmation and index replacement share a Room transaction. Replacement erases the previous active preference and records an increasing revision. Source deletion removes suggestions, episodes and observations. Independently confirmed preferences survive without a link to the deleted chat. Clearing memory also clears all source markers. The event processor never scans old chat transcripts to rebuild memory.

Personal memory is device-only. The financial backup DTO and PDF generator have no memory fields. Restoring a financial backup switches off personalization and keeps the separately managed local memory. Users can clear it before opting back in. New retention choices can shorten expiry. Maintenance prunes small batches on foreground use. Logical deletion makes records unavailable to the app. This release makes no claim of immediate physical erasure of flash blocks.
