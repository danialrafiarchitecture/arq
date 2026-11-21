# Real-model acceptance

The isolated Android 15 x86_64 emulator uses the CPU backend and checksum-verified local LiteRT-LM packs from the project catalog. Instrumentation checks both file size and SHA-256 before any inference. The synthetic fixture supplies four months of income, a dedicated account and a savings rate confirmed through the encrypted store. Each language variant must return a native budget draft, use the approved savings rate and leave the ledger unchanged.

| Model | Catalog SHA-256 |
|---|---|
| Qwen3 0.6B INT4 | `03e7da1eb1108b50dffaa9bb52cc7bcbad2eb0c66ca990267f480c1e545d2856` |
| Qwen3 1.7B INT4 | `2eeffef7b51bc3e1225ea69fe7aa5f417397934b56a5b6c20cc068d6fd2c918b` |
| Gemma 4 E2B IT | `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c` |

## Measured workflows

| Model | Personalized budget in EN, ID and mixed language | Verified account read → draft → revise → explicit review |
|---|---|---|
| Qwen3 0.6B INT4 | 3/3 | Passed |
| Qwen3 1.7B INT4 | 3/3 | Passed |
| Gemma 4 E2B IT | 3/3 | Passed |

The review sequence checks the recorded account name and the native tool selection, preserves an untouched allocation when revising, verifies the ledger has no allocations before review, then confirms the exact amounts after explicit approval. The personalized case verifies that all three drafts incorporate the confirmed savings rate without writing budgets.

Initial model runs missed an indirect spending-plan request and a request that combined account discovery with balance retrieval. The released source supplies targeted Indonesian wording for a bounded budget classifier and asks the account classifier specifically whether the answer needs recorded balances. Native tools supply and validate the financial arguments.

## Reproduction

Install the deviceTest APK and matching instrumentation APK on Ledger_QA, then put the catalog model under the benchmark app's external files `models` directory. Use a clean synthetic profile. Run the personalized case before the native review sequence, which adds synthetic ledger records. The valid `arqModel` values are `light`, `medium` and `quality`.

```powershell
$runner = 'com.ledgerai.personal.benchmark.test/androidx.test.runner.AndroidJUnitRunner'
$test = 'com.ledgerai.personal.Release2RealModelTest'
adb -s emulator-5580 shell am instrument -w -r -e arqModel light -e arqBackend CPU -e class "$test#confirmedPreferencesReachAnActualModelBudgetTurn" $runner
adb -s emulator-5580 shell am instrument -w -r -e arqModel light -e arqBackend CPU -e class "$test#nativeToolChoiceBudgetRevisionAndExplicitReview" $runner
```

## Broader acceptance

The three budget requests measure forecast-based personalization on one fixture. The recall panel separately measures lexical retrieval and abstention. The broader quality gate requires representative held-out requests covering ambiguous wording, adjustments, rejection, incomplete history and competing assumptions. Score at least 90% correct recall and 90% successful supported workflows, zero fabricated verified values and zero unauthorized writes. Human reviewers must rate naturalness 4/5 or more on at least 80% of representative conversations. That human review and physical-device model performance remain open.
