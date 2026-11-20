# Release 2 capability runtime coverage

The scope is Ask arq. on the rc1 lineage. The Kotlin registry accepts a closed skill name and a bounded set of scalar slots. The local-model planner exposes those names, accepts a structured call, and invokes the same native validators as the deterministic paths. Read results carry a snapshot revision, period, coverage and bounded records. Model selection is implemented. Real-model acceptance remains open.

| Domain | Read and analyze | Prepare and review | Navigation | Runtime coverage |
|---|---|---|---|---|
| Accounts | Tracked account balances through the cutoff | Existing transaction forms use validated account IDs | Accounts or an existing account | Implemented. Account creation, deletion and live bank balances are unsupported in Ask. |
| Transactions | Active ledger records, income and net spending | Existing transaction, edit and deletion drafts and native review | Transactions, existing record or chosen new form | Implemented. Deleted rows cannot be selected. |
| Categories | Active taxonomy and recorded usage | Existing transaction drafts can reference active categories | Rules list | Partial. Category management stays in native settings. |
| Rules | Merchant matching conditions and categories | Existing reviewed change workflow | Rules list | Implemented at list level. Individual rules have no registered deep link. |
| Flow | Recorded inflows, spending and cash-flow comparison | None | Flow | Implemented. The comparison is between calendar months. |
| Budgets | Assigned, carried, available, used and remaining | prepare_budget_plan, revise_budget_plan, V6 bulk review | Monthly Budgets | Implemented for the current and following month. |
| Bills | Dated occurrences and unpaid totals with coverage | Existing new bill and bill payment reviews | Bills or a persisted bill | Implemented. Projected occurrences have no record deep link. |
| Recurring obligations | Recorded and projected recurring bill occurrences | Existing bill draft supports recurrence | Bills | Partial. A recurring transaction not configured as a bill is not an authoritative billing schedule. |
| Loans | Matching local loan records and scheduled repayment amounts | Existing reviewed loan-plan edits and repayment drafts | Loans, existing loan or persisted bill | Implemented for recorded terms. No lender lookup. |
| PayLater | Linked credit and installment obligations | Existing installment-related actions and recorded repayment review | Loans or a persisted bill | Partial. Missing provider schedules stay incomplete. No provider sync or inferred contract terms. |
| Savings | Tracked savings account balances and planning evidence | Existing reviewed savings contribution and withdrawal forms | Accounts or existing savings account | Implemented within local ledger scope. |
| Goals | Remaining target after tracked progress | Existing goal edit workflow and budget savings estimate | Goals or existing goal | Implemented. Goal estimates move no funds. |
| Cashback | Pending cashbacks by merchant and amount | prepare_cashback resolves one pending reward; existing native receive review | Cashback list | Partial. Ambiguous names require a single record. Received amounts come from ledger events. |
| Calendar | Dated obligations and scheduled installments | Opens the underlying bill for supported reviews | Calendar or persisted bill | Partial. Android calendar app is outside the assistant's scope. |
| Notifications | Counts and status for unresolved items | Existing inbox actions | Notification Center or a resolved notice | Implemented in the main app. A read does not mark items as read. |
| Auto Capture | Capture state and unresolved review counts | Existing native capture review via the notice | Notification Center and pending notice | Implemented with existing permissions. Background AI, capture approval from chat and raw notification text are unsupported. |
| Financial Insights | Deterministic in-app opportunity and due-date findings | No direct mutation through insight cards | Flow | Partial. Estimates depend on recorded inputs. |

The financial write boundary remains native review and the existing Room reviewed-mutation path. Budget drafts may be staged for editing. Ledger allocations require a separate approval. Notification and capture records are compact metadata in a main-app snapshot. The quick scope excludes them.

`HardeningScenarioTest` calls the typed dispatcher across all domains and checks route, period, snapshot identity, rejected slots, notice scope, cashback draft and deleted record exclusion. A dispatcher pass measures the native contract. The separate model test requires the model to select actual tools.
