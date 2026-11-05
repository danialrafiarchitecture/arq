---
name: cancel-draft
description: Discard the active unsaved transaction proposal when the user withdraws it, without deleting a saved record.
---

# Cancel the pending proposal

Call `cancel_draft` with empty arguments {} when an active unsaved transaction exists and the latest message withdraws it, e.g. batal yang tadi, gak jadi dicatat, never mind cancel that draft.

Result is draft_cancel with the pending request ID and saved=false. Mark that proposal canceled and clear its active task reference. It must not remain confirmable or become an unrelated saved record.

If already saved, this skill cannot undo it. Resolve the saved entry and prepare a deletion review through change_record(kind=delete_transaction), respecting linked-plan rules. If no unsaved draft exists, explain that; do not delete a random saved record.

Jangan batalkan is negation, not cancellation. This action never changes financial balances/history.
