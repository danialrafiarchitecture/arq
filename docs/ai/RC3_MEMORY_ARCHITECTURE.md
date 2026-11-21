# RC3 local AI memory

Baseline `45c0700` is Release 2 rc2, build 29, on `feature/release2-contextual-finance`. Build 30 adds foreground personalization. The default is off. The existing agent feature switch remains an independent prerequisite.

| Layer | Reused | RC3 change |
|---|---|---|
| Working | AgentConversation, typed FinancialReferent, ActiveTaskContext, SqlChatSessions | Durable per-session budget review ID, route and month. Whole tool turns and recent dialogue fit the estimated context allowance. Older turns can fit around an oversized turn. Restored reviews reload their current state by ID. |
| Episodic | Native budget review, chat message identity | A user can suggest a short historical note. Successful budget review can suggest a dated approval or cancellation. Review is required for cross-chat use. Source chat deletion removes its episodes. |
| Semantic | SQLCipher Room, Local AI settings | Reviewed profile slots, source markers, versions, expiry, edit, confirmation, individual and bulk forgetting. |
| Behavioral | Existing foreground native budget review | With a separate switch enabled, count distinct approved plans. Lower discretionary amounts are evidence for a savings-focused suggestion. Three consistent observations can propose one setting. |

The orchestrator resolves a memory-management request before model startup. For a financial turn it assembles confirmed preferences and reads current snapshot evidence. Both native and model-routed budget preparation use BudgetAgentSkill. Only existing reviewed writes can post allocations. Widget and locked requests have no profile access. Free-form episodes can be quoted to their owner through deterministic recall. Only allowlisted style values and fixed-format historical budget labels are eligible for model routing context.

Auto Capture, Notification Center, the V6 dock, IME layout, widget styling and installed model paths have no new runtime dependency. The system adds no network permission, receiver, scheduled worker, telemetry client or inference service. The existing Local AI menu contains the new controls.
