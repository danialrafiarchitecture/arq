package com.ledgerai.personal

import com.google.ai.edge.litertlm.ToolCall
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate
import java.time.YearMonth

@RunWith(Parameterized::class)
class HardeningScenarioTest(private val title: String,private val check: () -> Unit) {
    @Test fun scenario() = check()

    companion object {
        private val day=LocalDate.of(2026,3,19)
        private val month=YearMonth.from(day)
        private val future=month.plusMonths(1)
        private val food=Category(name="Groceries",key="groceries")
        private val leisure=Category(name="Leisure",key="leisure")
        private val rent=Category(name="Rent",key="rent")
        private val categories=listOf(food,leisure,rent)
        private val cash=Account(id="cash",name="Fixture Bank",opening=2_400_000)
        private val reserve=Account(id="reserve",name="Fixture Reserve",type="Savings",opening=1_200_000)
        private val credit=Account(id="credit",name="Fixture Credit",type="Credit",provider="GoPay Later")
        private val preferences=ReportPreferences(essential=setOf(food.name,rent.name),discretionary=setOf(leisure.name),reserves=setOf(reserve.id))
        private val rules=listOf(Rule(id="rule",contains="Fixture Market",category=food.name))
        private val goal=Goal(id="goal",name="Fixture reserve goal",target=600_000,due="2026-06-01",account=reserve.id)
        private val loan=InstallmentPlan(id="loan",loanAccount=credit.id,name="Fixture instalments",sourceAccount=cash.id,firstDue="2026-04-03")
        private val rentBill=Bill(id="rentbill",name="Fixture Rent",amount=250_000,account=cash.id,category=rent.name,due="2026-04-04",recurrence="Monthly")
        private val loanBill=Bill(id="loanbill",name="Fixture Instalment",amount=135_000,account=cash.id,loanAccount=credit.id,installmentId=loan.id,due="2026-04-03")
        private val local=AgentSupplement(listOf(PendingReward(id="reward",entryId="example",merchant="Fixture Rewards",amount=5_000)),
            listOf(AgentNoticeFact("notice","AUTO_CAPTURE","NEEDS_REVIEW")),1,1,true)
        private val scenarioFunds=600_000L

        private fun fixture(): FinancialSnapshot {
            val tx=mutableListOf<Entry>()
            (1L..6L).forEach { offset ->
                val d=month.minusMonths(offset).atDay(4).toString()
                tx+=Entry(id="income$offset",account=cash.id,type="Income",amount=400_000,date=d)
                tx+=Entry(id="food$offset",account=cash.id,merchant="Fixture Market",category=food.name,amount=60_000+offset*1_000,date=d)
                tx+=Entry(id="fun$offset",account=cash.id,merchant="Fixture Cinema",category=leisure.name,amount=if(offset==1L)10_000 else 50_000,date=d)
            }
            tx+=Entry(id="actual",account=cash.id,merchant="Fixture Market",category=food.name,amount=40_000,date=day.toString())
            tx+=Entry(id="removed",account=cash.id,category=food.name,amount=999_000,date=day.toString(),deleted=true)
            tx+=Entry(id="forward",account=cash.id,category=food.name,amount=299_000,date=day.plusDays(1).toString())
            return FinancialSnapshot(listOf(cash,reserve,credit),tx,listOf(rentBill,loanBill),listOf(Budget(id="old",category=food.name,
                month=month.toString(),amount=70_000,rollover=true)),listOf(goal),listOf(loan),day,supplement=local)
        }

        private fun plan(f:FinancialSnapshot=fixture(),input:BudgetPlanningRequest=BudgetPlanningRequest(future)) =
            BudgetPlanningEngine.recommend(f,input,categories,preferences)

        private fun fast(text: String,f:FinancialSnapshot=fixture(),mem:AgentConversation=AgentConversation(),active:AiProposal?=null): AiProposal? {
            mem.detectLanguage(text,"en")
            return ContextualFinance.fast(text,f,AgentScreenScope("Insight",month),categories,rules,mem,preferences=preferences,activeBudget=active)
        }

        private fun tools(f:FinancialSnapshot=fixture(),text:String="",active:AiProposal?=null,main:Boolean=true) =
            AgentTools(f,month,categories,rules,request=text,preferences=preferences,mainScope=main,language="en",activeBudget=active)

        @JvmStatic @Parameterized.Parameters(name="{0}")
        fun examples():Collection<Array<Any>> = buildList {
            fun addCase(name:String,run:()->Unit) { add(arrayOf<Any>(name,run)) }

            val revisions=listOf(
                "Set Groceries to Rp80k" to mapOf(food.key to 8_000_000L),
                "Ubah Groceries jadi 55rb" to mapOf(food.key to 5_500_000L),
                "Ganti Leisure jadi Rp20k" to mapOf(leisure.key to 2_000_000L),
                "Set Rent to Rp34k" to mapOf(rent.key to 3_400_000L),
                "Ubah Groceries jadi 40rb dan Leisure ke 15rb" to mapOf(food.key to 4_000_000L,leisure.key to 1_500_000L),
                "Change Rent to Rp28k; Leisure to Rp35k" to mapOf(rent.key to 2_800_000L,leisure.key to 3_500_000L),
                "Set Groceries to Rp25k, Rent to Rp44k and Leisure to Rp40k" to mapOf(food.key to 2_500_000L,rent.key to 4_400_000L,leisure.key to 4_000_000L),
                "Turunin Leisure jadi 20rb" to mapOf(leisure.key to 2_000_000L),
                "Raise Groceries to Rp12k" to mapOf(food.key to 1_200_000L),
                "Sesuaikan? Ubah Rent jadi Rp30k" to mapOf(rent.key to 3_000_000L)
            )
            revisions.forEachIndexed { index,(text,amounts) ->
                addCase("conversation edit ${index+1}") {
                    val initial=requireNotNull(fast("Build a complete budget for next month"))
                    val before=requireNotNull(initial.budgetPlan)
                    val fresh=fixture().copy(accounts=listOf(cash.copy(opening=5_100_000),reserve,credit))
                    val result=requireNotNull(fast(text,fresh,active=initial))
                    val after=requireNotNull(result.budgetPlan)
                    assertEquals(initial.requestId,result.requestId)
                    assertEquals(before.revision+1,after.revision)
                    assertEquals(before.lines.map { it.expected },after.lines.map { it.expected })
                    after.lines.forEach { line -> assertEquals(amounts[line.key] ?: before.lines.first{it.key==line.key}.amount,line.amount) }
                    assertNotEquals(before.evidence?.recordedOperatingCash,after.evidence?.recordedOperatingCash)
                }
            }
            addCase("conversation alias survives period follow-up") {
                val m=AgentConversation()
                assertNotNull(fast("Berapa tagihan GoPayLater bulan ini?",mem=m))
                assertTrue(requireNotNull(fast("Kalau bulan depan?",mem=m)).reply.contains(Money.format(135_000)))
            }
            addCase("conversation latest missing loan does not become verified zero") {
                val m=AgentConversation()
                requireNotNull(fast("How much is my GoPayLater bill this month?",mem=m))
                assertTrue(requireNotNull(fast("What about next month?",fixture().copy(bills=emptyList()),m)).reply.contains("unverified",true))
            }
            addCase("conversation updated balances with remembered price") {
                val m=AgentConversation()
                requireNotNull(fast("Can I afford a watch for Rp5k?",mem=m))
                val later=requireNotNull(fast("What about 6 installments?",fixture().copy(accounts=listOf(cash.copy(opening=9_000_000),reserve,credit)),m))
                assertTrue(later.reply.contains("6-installment"))
                assertEquals(500_000L,m.financialReferent?.price)
            }
            addCase("conversation incomplete income takes explicit amount") {
                val m=AgentConversation()
                assertTrue(requireNotNull(fast("Pemasukan dari Kakak",mem=m)).reply.contains("nominal"))
                val draft=requireNotNull(fast("70rb",mem=m));assertEquals("Income",draft.type)
                assertEquals(7_000_000L,Money.parse(draft.amount));assertEquals("",draft.account)
            }
            addCase("conversation invalid relative edit routes to clarification") {
                val draft=requireNotNull(fast("Make a budget next month"))
                assertNull(BudgetPlanLanguage.revision("Reduce Leisure by Rp20k",categories,requireNotNull(draft.budgetPlan)))
                val executor=tools(text="Reduce Leisure by Rp20k",active=draft)
                executor.execute(ToolCall("revise_budget_plan",mapOf("edits" to "Leisure=20000")))
                assertTrue(executor.lastExecutionFailed);assertNull(executor.proposal)
            }

            addCase("budget six-month coverage") { assertEquals(6,plan(input=BudgetPlanningRequest(future,6)).evidence?.observedMonths) }
            addCase("budget missing history preliminary") { assertEquals(0,plan(fixture().copy(entries=emptyList())).evidence?.observedMonths) }
            addCase("budget no history retains active categories") { assertEquals(categories.map{it.key}.toSet(),plan(fixture().copy(entries=emptyList())).lines.map{it.key}.toSet()) }
            addCase("budget deleted and future spending excluded") { assertEquals(40_000L,plan().evidence?.actualSpending) }
            addCase("budget loan schedule reserved outside category allocations") { assertEquals(135_000L,plan().evidence?.outsideAllocationObligations) }
            addCase("budget non-credit bill used once as known category floor") { assertEquals(250_000L,plan().lines.single{it.key==rent.key}.amount) }
            addCase("budget savings separate from envelope") { assertEquals(200_000L,plan().evidence?.savings) }
            addCase("budget confirmed assumption separate from recorded cash") {
                val a=plan();val b=plan(input=BudgetPlanningRequest(future,expectedIncome=scenarioFunds))
                assertEquals(scenarioFunds,b.evidence?.expectedIncome);assertEquals(a.evidence?.recordedOperatingCash,b.evidence?.recordedOperatingCash)
            }
            addCase("budget cash excludes explicitly protected bank") {
                val a=BudgetPlanningEngine.recommend(fixture(),BudgetPlanningRequest(future),categories,preferences.copy(reserves=setOf(cash.id,reserve.id)))
                assertNull(a.evidence?.recordedOperatingCash)
            }
            addCase("budget shortfall shown with large planned saving") {
                val a=plan(input=BudgetPlanningRequest(future,expectedIncome=20_000,savingsTarget=9_000_000))
                assertTrue(requireNotNull(a.evidence?.incomeShortfall(a.lines))>0)
                assertTrue(requireNotNull(a.evidence?.cashShortfall(a.lines))>0)
            }
            addCase("budget discretionary savings uses observed alternative") {
                val normal=plan().lines.single{it.key==leisure.key}.amount
                val lower=plan(input=BudgetPlanningRequest(future,scenario=BudgetScenario.SAVINGS_FOCUSED)).lines.single{it.key==leisure.key}.amount
                assertTrue(lower<normal);assertEquals(10_000L,lower)
            }
            addCase("budget partial target reserves omitted obligations outside") {
                val a=plan(input=BudgetPlanningRequest(future,categoryKeys=setOf(leisure.key)))
                assertEquals(1,a.lines.size);assertEquals(385_000L,a.evidence?.outsideAllocationObligations)
            }
            addCase("budget rollover is included before fresh assignment") { assertTrue(requireNotNull(plan().lines.single{it.key==food.key}.evidence?.carried)>0) }
            addCase("budget archived category excluded") {
                assertFalse(BudgetPlanningEngine.recommend(fixture(),BudgetPlanningRequest(future),categories+Category(name="Old",archived=true)).lines.any{it.name=="Old"})
            }
            addCase("budget invalid periods rejected") { assertTrue(runCatching { plan(input=BudgetPlanningRequest(future.plusMonths(1))) }.isFailure) }

            addCase("conversation confirmed assumption updates the same editable draft") {
                val original=fast("Buat anggaran lengkap bulan depan")!!
                val followup=fast("Pemasukan pasti bulan depan Rp90rb",active=original)!!
                assertEquals(original.requestId,followup.requestId)
                assertEquals(original.budgetPlan?.lines,followup.budgetPlan?.lines)
                assertEquals(9_000_000L,followup.budgetPlan?.evidence?.expectedIncome)
                assertEquals(1,followup.budgetPlan?.revision)
            }
            addCase("budget uncertain or negated income is not confirmed") {
                assertNull(BudgetPlanLanguage.assumptionChanges("kalau pemasukan pasti Rp90rb"))
                assertNull(BudgetPlanLanguage.request("expected income maybe Rp90rb",month).expectedIncome)
            }

            CapabilityDomain.entries.forEach { domain ->
                addCase("cross-feature read ${domain.name}") {
                    val snapshot=fixture()
                    val t=tools(snapshot)
                    val period=if(domain in setOf(CapabilityDomain.BILLS,CapabilityDomain.CALENDAR,CapabilityDomain.PAYLATER,CapabilityDomain.RECURRING,CapabilityDomain.LOANS))future else month
                    val result=t.execute(ToolCall("read_context",mapOf("domain" to domain.name.lowercase(),"month" to period.toString()))) as Map<*,*>
                    assertFalse(t.lastExecutionFailed);assertNull(t.proposal);assertEquals(domain.route,result["route"])
                    assertEquals(period.toString(),result["period"]);assertEquals(snapshot.revision,result["revision"])
                    assertFalse(result.toString().contains("999.000"))
                    if(domain==CapabilityDomain.PAYLATER) assertTrue(result.toString().contains(Money.format(135_000)))
                    if(domain==CapabilityDomain.AUTO_CAPTURE) assertFalse(result.toString().contains("Fixture Market"))
                }
            }
            addCase("cross-feature safe notice navigation") {
                val main=tools()
                val args=mapOf("page" to "Notifications","target" to AgentReferences.token("n","notice"))
                main.execute(ToolCall("open_page",args));assertEquals("notice",main.navigationTarget?.id)
                val quick=tools(main=false);quick.execute(ToolCall("open_page",args));assertTrue(quick.lastExecutionFailed)
            }
            addCase("cross-feature cashback read then reviewed draft") {
                val t=tools(text="Fixture Rewards cashback sudah masuk")
                t.execute(ToolCall("prepare_cashback",mapOf("target" to "Fixture Rewards")));assertEquals("reward_received",t.proposal?.action)
                assertEquals("reward",t.proposal?.targetId)
            }
            addCase("cross-feature unsafe slot and unknown destination") {
                val t=tools()
                t.execute(ToolCall("read_context",mapOf("domain" to "accounts","sql" to "SELECT")))
                assertTrue(t.lastExecutionFailed)
                t.execute(ToolCall("open_page",mapOf("page" to "Bills","target" to "missing")))
                assertTrue(t.lastExecutionFailed);assertNull(t.navigationTarget)
            }

            listOf(
                "Buatkan anggaran lengkap bulan depan dari enam bulan terakhir.",
                "Susun anggaran bulan depan dari 6 bulan belakangan.",
                "Buat plan budget lengkap untuk next month.",
                "Make a complete budget for next month, using six months.",
                "Build next month budget with a conservative buffer.",
                "Prepare an allocation plan for next month.",
                "Rencanakan anggaran bulan mendatang, fokus nabung.",
                "Buatkan budgeting bulan depan dari lima bulan.",
                "Create a complete budget with essentials first.",
                "Susun anggaran lengkap untuk bulan ini.",
                "Sesuaikan alokasi bulan depan.",
                "Rebalance budget for next month.",
                "Prepare a budget using three months.",
                "Create the anggaran for next month.",
                "Build all categories into a budget, savings-focused."
            ).forEachIndexed { index,text ->
                addCase("paraphrase ${index+1}") {
                    val p=requireNotNull(fast(text));assertEquals("budget_plan",p.action)
                    val expected=if(index==9)month else future
                    assertEquals(expected.toString(),p.budgetPlan?.month)
                    if(index in listOf(0,1,3))assertEquals(6,p.budgetPlan?.evidence?.historyMonths)
                }
            }
        }
    }
}
