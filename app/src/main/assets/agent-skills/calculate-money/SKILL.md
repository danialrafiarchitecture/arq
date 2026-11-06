---
name: calculate-money
description: Evaluate a bounded rupiah arithmetic scenario from explicit assumptions or verified ledger facts, without predicting or saving finances.
---

# Calculate a scenario

Call `calculate_money` with expression, at most 300 characters, using numbers, +, -, *, / and parentheses. No code, variables, shell commands, functions or percent operator.

For a single percentage calculation, prefer percentage_base (rupiah principal) and percentage_rate (literal percentage: 2 means 2%). The native executor divides by 100. Supply both fields together; leave expression empty in that case. Legacy expression remains supported, but multiplying by a percentage without conversion is rejected.

Read relevant balances/obligations first when required. Translate a stated percentage into arithmetic; 5% of 50000 is 50000*5/100. Never invent missing operands.

A definition or hypothetical example is not a request to inspect personal finances. Explain concepts naturally. When a numeric example is requested, calculate the supplied assumptions rather than substituting a monthly ledger summary. `user_supplied_rates` reports percentages literally stated in this request; these are assumptions, not verified loan/provider terms. Do not infer that such a rate exists on the user's accounts.

Examples:
- Hemat 20rb per hari selama 30 hari → 20000*30; describe 600000 as an assumed scenario, not already-saved money.
- Cashback 5% dari 50rb berapa → 50000*5/100; estimate 2500, no income record or purchase discount.
- Bisa belanja berapa setelah tagihan → read balance and unpaid obligations, explain included assumptions, then calculate. Cash-flow surplus alone is not available spending money.

Use returned result rather than replacing it with mental arithmetic. Invalid/division-by-zero/out-of-range expressions require corrected inputs. Calculation does not approve an interest method, create a schedule, or commit a financial record.
