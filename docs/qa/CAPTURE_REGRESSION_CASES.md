# v0.3.3 Auto Capture regression cases

A failing baseline instrumentation test on v0.3.2 ingested two successful payments from the same package under the same notification key without a reference. The second had a different amount and one second newer post time. Both returned the same candidate ID, proving an identity collision in persistence independently of the phone.

| Event | Expected result |
| --- | --- |
| Same source and Android key, distinct trusted reference, or changed successful amount/merchant with no reference | Distinct durable evidence/candidate unless strong cross-source identity reconciles it |
| Same amount under the reused key with independently identifiable merchant/reference | Separate review; equality of amount and time is insufficient |
| Matching amount/currency/type/merchant and pending → success | Update existing evidence. Preserve user edits and committed rows |
| Exact retry, logically identical ref-less repeat or older callback | Return existing candidate when identifiable, avoid alert restart and no extra ledger write |
| GoPay, Gojek and Jago with verified common reference and mapped account | One canonical candidate and inbox item; preserve three source evidence rows |
| Redacted, OTP or password message | No transaction candidate from protected content |
| Reconnect | Replay only Android's still-active notifications. Same ID/evidence must remain idempotent |
| Process interruption | Already-committed encrypted evidence/outbox and drafts survive. Uncommitted events removed from the shade cannot be recovered |
| Create review, open details, save/reject/link/merge | Pending stays Unread and completes atomically with eligible action. Saved entry is idempotent |
| 23h59 and at/after 24h since completion | Recently Read then hidden. Retain targets, financial rows and minimal evidence |

A reusable Android notification key has its own indexed hash. Evidence rows for identified transactions and original reviewed-write IDs remain stable. If two payments have identical visible fields, no reference and no independent distinguishing material, the app cannot reliably tell them apart in a reused slot. Diagnostics record last eligible callback and generic parse/mapping/dedup/processing result without persisting source text. The process queue is bounded and rejects overflow visibly in settings. OS redaction, source app notification settings and OEM restrictions are independent delivery limits.

On the Android 15 emulator the final listener test posted two synthetic payments under the same package and notification ID, received both callbacks and verified two unresolved review candidates with the expected distinct amounts. A prior attempt returned a redacted callback and showed the informational blocked-content row. These runs exercise Android callback behavior using a synthetic source. The repository suite independently verifies key reuse and three-source reconciliation using controlled input.
