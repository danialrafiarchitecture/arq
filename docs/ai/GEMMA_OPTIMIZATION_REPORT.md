# ARQ — Gemma 4 E2B Orchestration Optimization & Critique (`0.4.0-rc5`)

- **Primary Model Pack**: `AiModels.quality` (`gemma-4-E2B-it.litertlm`, `2,588,147,712` bytes, context `16384`, `multimodal = true`)
- **Telemetry**: `AiDiagnostics.kt` (`AiTurnDiagnostics` in-memory ring buffer, max 50 entries; records route, arbitrated intent, model ID, backend, install state, token budgets, init/gen timings, tool names, and fallback reason with zero raw prompts, account names, or financial amounts).

## Orchestration Improvements for Gemma 4 E2B
1. **Deterministic Pre-Routing Before LLM Token Burn (`IntentArbitrator.kt`)**:
   - Skips the redundant `ScopedFinancialTurn` YES/NO LiteRT-LM vote on `COMPOUND_MULTI_DOMAIN_ANALYSIS`, `CONTEXTUAL_FOLLOW_UP`, and `PAYLATER_OBLIGATIONS` turns (`AgentOrchestrator.kt`).
   - Prevents single-keyword fast-path hijacking (`ContextualFinance.fast`) while allowing fast-path to yield cleanly (`modelAvailable = vm.ai.installed()`) to Gemma 4 E2B when the model is installed, or fall back to labeled deterministic multi-domain projection when uninstalled.
2. **Pre-Hydrated Multi-Domain & Follow-Up Evidence (`AgentOrchestrator.kt`, `CapabilityFacts.kt`, `AgentTools.kt`)**:
   - Pre-executes verified `read_context(domain="overview")` on compound queries and `read_ledger(scope="spending", period=activePeriod)` on follow-up turns, seeding `observations` before `ModelFirstTurn.respond` so Gemma grounds on deterministic balances, reconciled obligations, budgets, and spending contributors in one pass without needing fragile multi-step tool chains.
3. **Lifted Narration Bottleneck (`ModelFirstTurn.kt`)**:
   - Passed multi-turn `observations` alongside `tools.lastRead` when `observations.size > 1` or `compoundAnalysis == true`, avoiding single-tool amnesia.
   - Raised narration `outputTokens` budget from the `224`-token / 3-sentence lock to `640` (`compoundAnalysis`) / `512` (`narrating`) / `768` (`deep`), allowing complete structured Indonesian/English financial synthesis grounded strictly in verified ledger facts.

## Critical Evaluation of ChatGPT's Proposed Recovery Prompt
While ChatGPT's analysis correctly pinpointed the 5 functional bugs and pushed for deterministic reconciliation + pre-routing instead of raw prompt hacking, three parts of its proposal were suboptimal for ARQ's codebase:
1. **Premature LoRA / Fine-Tuning Hint**: ChatGPT implied fine-tuning might be needed later for Indonesian/financial reasoning. Wrong priority: all 5 failures were deterministic bugs in fast-path regex precedence, un-reconciled `credit-*` synthetic bills, hardcoded `3..6` month assertions, blocked delta parsing, and missing session topic fields — none require weights tuning.
2. **Excessive Boilerplate Documentation Overhead**: ChatGPT asked to author 7 separate planning/contract documents before fixing code. Consolidated into concise, verified reports (`P0_AI_RECOVERY_REPORT.md`, `GEMMA_OPTIMIZATION_REPORT.md`, `V0.4.0-RC5-REPORT.md`).
3. **Over-Strict Fast-Path Removal**: Completely deleting `ContextualFinance.fast` would degrade UX when the 2.59 GB model is absent (`modelAvailable == false`). Gating fast-path by `modelAvailable` + `IntentArbitrator` keeps deterministic responses accurate offline while delegating nuanced narrative synthesis to Gemma 4 E2B when present.

## Real Gemma 4 E2B On-Emulator Verification Status (`BLOCKED` by AVD RAM Ceiling)
- Local verified model file `v0.3.0-update/Model Resources/gemma-4-E2B-it.litertlm` (`2,588,147,712` bytes, exact match for `LocalAi.SIZE`) was pushed to `emulator-5554` (`Medium_Phone_API_37.0`) at `/sdcard/Android/data/com.ledgerai.personal.benchmark/files/models/gemma-4-E2B-it.litertlm` and executed via `P0GemmaRealModelTest` (`-e arqModel quality -e arqBackend CPU`).
- **Observed Outcome (`BLOCKED` on 4 GB AVD)**: `emulator-5554` reports `MemTotal: 4005304 kB` (~4.0 GB total RAM, `2,503,300 kB` available). Loading the 2.59 GB model pushed `com.ledgerai.personal.benchmark` RSS to `2,419,440 kB` anon + `969,948 kB` swap, triggering Android kernel `lowmemorykiller: Kill 'com.ledgerai.personal.benchmark' ... reason: min watermark is breached even after kill` (`Process crashed.`). The pushed model was removed cleanly afterward.
- **Implication**: Real `gemma-4-E2B-it.litertlm` on-device inference latency/output verification remains **open (`BLOCKED` on 4 GB emulator)** and requires a physical high-RAM device (e.g., Samsung Galaxy S25 Edge) or a >= 8 GB RAM emulator profile. Deterministic P0 orchestration, privacy telemetry (`AiDiagnostics`), and `P0AiReliabilityRecoveryTest` (12/12) are verified.
