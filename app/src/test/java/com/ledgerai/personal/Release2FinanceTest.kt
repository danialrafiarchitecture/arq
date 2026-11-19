package com.ledgerai.personal

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class Release2FinanceTest {
    private val today = LocalDate.of(2026,11,19)
    private val month = YearMonth.from(today)
    private val cash = Account(id="cash",name="Fixture cash",opening=1_000_000)
    private val saver = Account(id="save",name="Fixture reserve",opening=600_000,type="Savings")
    private val credit = Account(id="credit",name="Fixture credit",provider="Go Pay Later",type="Credit")
    private fun entry(id:String,type:String,amount:Long,account:String=cash.id,destination:String="",date:String="2026-11-10", category:String="Groceries",billId:String="") =
        Entry(id=id,type=type,amount=amount,account=account,destination=destination,date=date,category=category,billId=billId)
    private fun snapshot(entries:List<Entry> = emptyList(),bills:List<Bill> = emptyList(),plans:List<InstallmentPlan> = emptyList(),
                         accounts:List<Account> = listOf(cash,saver,credit),budgets:List<Budget> = emptyList()) =
        FinancialSnapshot(accounts,entries,bills,budgets,emptyList(),plans,today)

    @Test fun reportMatchesChartAndAgentWithFixedPeriodAndSeparateCashBasis() {
        val bill=Bill(id="b",amount=41_000,account=cash.id,loanAccount=credit.id,installmentId="loan",status="Paid",due="2026-11-12")
        val events=listOf(
            entry("income","Income",500_000),
            entry("finance","Expense",80_000,credit.id),
            entry("food","Expense",20_000),
            entry("refund","Refund",5_000),
            entry("transfer","Transfer",49_000,destination=saver.id),
            entry("fee","Expense",1_000),
            entry("principal","Loan payment",40_000,destination=credit.id,billId=bill.id),
            entry("interest","Expense",1_000,billId=bill.id),
            entry("planned","Income",999_000,date="2026-11-20"),
            entry("deleted","Expense",100_000).copy(deleted=true)
        )
        val input=snapshot(events,listOf(bill))
        val report=FinancialReport.create(input,month)
        assertEquals(97_000L,report.activity.spending)
        assertEquals(403_000L,report.chart.chart.current[report.chart.chart.cutoff-1])
        assertEquals(Money.format(report.activity.spending),AgentTools(input,month,emptyList(),emptyList()).read("spending")["spending"])
        assertEquals(443_000L,report.position!!.cash.surplus)
        assertEquals(0L,report.position.unreconciled)
        assertEquals(49_000L,report.verifiedSavingsMovement)
        assertEquals("8.2",report.ratioDebtService!!.toPlainString())
        assertTrue(report.period.provisional)
        assertNotEquals(input.revision,input.copy(entries=events.drop(1)).revision)
    }

    @Test fun payLaterAliasJoinsPlanAndBillWithoutSecondPayment() {
        val plan = InstallmentPlan(id="plan",name="Fixture installments",loanAccount=credit.id,sourceAccount=cash.id,firstDue="2026-12-01")
        val bill = Bill(id="due",name="First installment",account=cash.id,loanAccount=credit.id,installmentId=plan.id,amount=61000000,due="2026-12-01")
        val input = snapshot(bills=listOf(bill),plans=listOf(plan))
        val result = FinancialObligations.read(input,LocalDate.of(2026,12,1),LocalDate.of(2027,1,1),"GoPayLater")
        assertEquals(FinancialCoverage.SUCCESS,result.coverage)
        assertEquals(listOf(bill),result.rows)
        assertEquals(bill.amount,result.unpaid)
        val missing = input.copy(bills=emptyList())
        assertEquals(FinancialCoverage.INCOMPLETE,FinancialObligations.read(missing,LocalDate.of(2026,12,1),LocalDate.of(2027,1,1),"GoPayLater").coverage)
        assertFalse(AgentTools(missing,month,emptyList(),emptyList()).read("bills","2026-12","GoPayLater").containsKey("unpaid"))
    }

    @Test fun approvedReportingBasisAndRedactionAreIndependentOfHiddenScreen() {
        val rows = listOf(entry("in","Income",1_000_000),entry("out","Expense",200_000,date="2026-10-10",category="Private fixture name"))
        val prefs = ReportPreferences(essential=setOf("Private fixture name"),reserves=setOf(saver.id),emergencyTarget=6)
        val report = FinancialReport.create(snapshot(rows),month,preferences=prefs)
        assertEquals("3.0",report.health.emergencyMonths!!.toPlainString())
        assertEquals(200_000L,report.health.emergencyCostBasis)
        val full=ReportDocument.sections(report,ReportPrivacy.FULL,"en")
        val redacted=ReportDocument.sections(report,ReportPrivacy.REDACTED,"en")
        assertEquals(6,full.size)
        assertEquals(full.map {it.title},redacted.map {it.title})
        assertTrue(full.toString().contains("IDR 10,000"))
        assertFalse(redacted.toString().contains("10,000"))
        assertFalse(redacted.toString().contains("Private fixture"))
        assertFalse(redacted.toString().contains("3.0"))
        assertTrue(redacted.all { it.lines.isNotEmpty() })
    }

    @Test fun annualTaxAndPurchaseFollowupUseNativeValues() {
        val memory=AgentConversation()
        val scope=AgentScreenScope("Insight",month)
        memory.detectLanguage("Please help me","en")
        val annual=ContextualFinance.fast("Create bill Fixture Premium Rp29k plus 11% yearly on 2026-12-08",snapshot(),scope,emptyList(),emptyList(),memory)!!
        assertEquals("Yearly",annual.type)
        assertEquals(3_219_000L,Money.parse(annual.amount))
        assertEquals("2026-12-08",annual.date)
        val first=ContextualFinance.fast("Can I afford a watch for Rp5k?",snapshot(),scope,emptyList(),emptyList(),memory)!!
        val updated=snapshot(listOf(entry("new","Income",200_000)))
        val later=ContextualFinance.fast("What about 6 installments?",updated,scope,emptyList(),emptyList(),memory)!!
        assertTrue(first.reply.contains(Money.format(1_000_000)))
        assertTrue(later.reply.contains(Money.format(1_200_000)))
        assertTrue(later.reply.contains("6-installment"))
        assertEquals(500_000L,memory.financialReferent?.price)
    }

    @Test fun nativePlanContainsMatchingCategoriesAndExistingRevision() {
        val target = month.plusMonths(1)
        val existing=Budget(id="keep",category="Groceries",month=target.toString(),amount=10_000)
        val category=Category(name="Groceries",key="fixture-groceries")
        val other=Category(name="Transport",key="fixture-transport")
        val data=snapshot(listOf(entry("groceries","Expense",15_000),entry("other","Expense",25_000,category="Transport")),budgets=listOf(existing))
        val plan=BudgetPlanRules.recommend(data,target,listOf(category,other))
        assertEquals(2,plan.lines.size)
        assertEquals(existing,plan.lines.single { it.key==category.key }.expected)
        assertEquals("keep",BudgetPlanRules.resolve(plan,listOf(category,other),listOf(existing),"request").single {it.category=="Groceries"}.id)
    }
}
