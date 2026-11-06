package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class NativeInsightTest {
    @Test fun unlinkedLegacyGoalDoesNotInventAnAccountOrPromiseAutomaticProgress() {
        val goal=Goal(id="goal",name="Cadangan",target=50000000,saved=10000000)
        val before=s.copy(goals=listOf(goal))
        assertTrue(NativeInsight.summary(before,"Goals",YearMonth.from(day),"en").contains("Link this goal"))
        val reserve=Account(id="reserve",name="Tabungan Rencana",type="Savings")
        val linked=before.copy(accounts=before.accounts+reserve,goals=listOf(goal.copy(account=reserve.id)))
        assertTrue(NativeInsight.summary(linked,"Goals",YearMonth.from(day),"en").contains("Transfer into Tabungan Rencana"))
        assertEquals("",goal.account)
    }
    private val day=LocalDate.of(2026,11,6)
    private val s=FinancialSnapshot(listOf(Account(id="bank",name="BCA")),listOf(
        Entry(id="salary",type="Income",amount=600000000,account="bank",merchant="Synthetic employer",category="Salary",date=day.toString()),
        Entry(id="lunch",amount=8000000,account="bank",merchant="Kedai Embun",category="Food & Dining",date=day.toString())),
        listOf(Bill(id="health",name="Proteksi Sehat",account="bank",amount=15000000,due=day.plusDays(2).toString())),listOf(Budget(category="Food & Dining",amount=5000000,month="2026-11")),emptyList(),emptyList(),day)
    @Test fun summaryExplainsAConcreteFindingAndRelevantActionInsteadOfCountingRecords() {
        val transaction=NativeInsight.summary(s,"Transactions",YearMonth.from(day),"en")
        val budget=NativeInsight.summary(s,"Monthly Budgets",YearMonth.from(day),"en")
        val bills=NativeInsight.summary(s,"Bills",YearMonth.from(day),"en")
        assertTrue(transaction.contains("Kedai Embun"));assertTrue(transaction.contains("over its allocation"));assertTrue(transaction.contains("Rp.30.000,00"))
        assertTrue(budget.contains("over budget"));assertTrue(budget.contains("Rp.30.000,00"))
        assertTrue(budget.contains("No remaining allocation"))
        val withRoom=s.copy(budgets=s.budgets+Budget(category="Transport",amount=5000000,month="2026-11"))
        assertTrue(NativeInsight.summary(withRoom,"Monthly Budgets",YearMonth.from(day),"en").contains("Rp.50.000,00"))
        assertTrue(bills.contains("Proteksi Sehat"));assertTrue(bills.contains("Reserve"))
        assertEquals(3,setOf(transaction,budget,bills).size)
        assertFalse(transaction.contains("transactions,"))
    }
    @Test fun readinessReenablesAfterCoolingOrModelInstallationAndNeverRunsInBackground() {
        val normal=InsightAvailability("quality",true,true,true,0,1)
        assertTrue(normal.canGenerate);assertTrue(normal.copy(thermal=1).canGenerate)
        assertFalse(normal.copy(thermal=2).canGenerate)
        assertFalse(normal.copy(installed=false).canGenerate);assertFalse(normal.copy(foreground=false).canGenerate)
        assertTrue(normal.copy(thermal=2).copy(thermal=0).canGenerate)
    }
    @Test fun sparseIncomeDoesNotClaimStabilityAndPotentialDuplicatesStayUncertain() {
        val income=NativeInsight.summary(s,"Income",YearMonth.from(day),"en")
        assertTrue(income.contains("only one receipt"));assertTrue(income.contains("cannot be established"))
        val duplicated=s.copy(entries=s.entries+s.entries.last().copy(id="another"))
        val result=NativeInsight.summary(duplicated,"Transactions",YearMonth.from(day),"en")
        assertTrue(result.contains("Check whether"));assertTrue(result.contains("separate payments or duplicate"))
    }
}
