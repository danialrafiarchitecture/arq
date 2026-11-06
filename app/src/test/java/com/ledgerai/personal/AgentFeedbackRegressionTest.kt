package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AgentFeedbackRegressionTest {
    @Test fun echoedDefaultsAreNotInstallmentEdits() {
        val p=AiProposal(action="transaction",amount="100000,00",months=0,fee="0",account="bca")
        val changed=DraftChanges.onlyChanged(mapOf("amount" to "125000","months" to 0.0,"fee" to "0.00","source" to "bca","date" to null),p)
        assertEquals(setOf("amount"),changed.keys)
        assertEquals("125000",changed["amount"])
    }
    private val accounts=listOf(Account(id="bca",name="BCA"),Account(id="wallet",name="ShopeePay",type="E-wallet"))
    private val cats=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
    private val day=LocalDate.of(2026,10,7)
    private fun snapshot(entries:List<Entry> = emptyList())=FinancialSnapshot(accounts,entries,emptyList(),emptyList(),emptyList(),emptyList(),day)

    @Test fun sentencePunctuationDoesNotAlterGroupedAmounts() {
        listOf("Transfer BCA ke ShopeePay 100.000.","transfer 100,000.","transfer 100k.").forEach {
            assertEquals(it,10_000_000L,FinancialAgent.amount(it))
        }
    }
    @Test fun merchantSurvivesInformalAndSpeechLikeInput() {
        listOf("minum Esteh Indonesia 15rb BCA" to "Esteh Indonesia",
            "Bli Marta B Holland 280.000 ya pakai BCA" to "Marta B Holland",
            "beli martabak holland 210k pake BCA" to "martabak holland").forEach {(text,name)->
            val p=AgentLanguage.ground(AiProposal(action="transaction",category="Other Expense"),text,snapshot(),emptyList())
            assertEquals(name,p.merchant);assertEquals(if(name=="Marta B Holland")"Other Expense"else"Food & Dining",p.category)
        }
    }
    @Test fun normalizedCashbackCannotDisappearAndRulesWin() {
        val p=AiSkills.explicitTerms(AiProposal(action="transaction"),"beli KFC 50RB pake ShopeePay dapet casback 5%")
        assertEquals("5",p.cashbackPercent)
        assertEquals("Health",CaptureFields.category("minum Esteh Indonesia 15rb","Esteh Indonesia","Shopping",listOf(Rule(contains="Esteh",category="Health"))))
    }
    @Test fun modelScopeWordMustNotBecomeAnImplicitMerchantFilter() {
        val entries=listOf(Entry(type="Expense",amount=2000000,account="bca",merchant="Lunch",category="Food & Dining",date=day.toString()))
        val tools=AgentTools(snapshot(entries),YearMonth.from(day),cats,emptyList(),request="Pengeluaranku minggu ini gimana?")
        val r=tools.read("spending","this_week","expenses")
        assertEquals(1,r["transaction_count"]);assertEquals("",r["filter"])
        assertEquals(0,tools.read("spending","this_week","unseen merchant")["transaction_count"])
    }
    @Test fun meaningfulMerchantFilterAndExplicitGenericWordArePreserved() {
        val tools=AgentTools(snapshot(),YearMonth.from(day),cats,emptyList(),request="cari expenses")
        assertEquals("expenses",tools.read("transactions","all","expenses")["filter"])
    }
    @Test fun correctedPendingDraftKeepsIdentityAndUnchangedFields() {
        val p=AiProposal(action="transaction",requestId="pending",type="Transfer",account="bca",destination="wallet",amount="1000")
        val tools=AgentTools(snapshot(),YearMonth.from(day),cats,emptyList(),pending=p)
        tools.change(mapOf("kind" to "transaction","target" to "last","amount" to "100000"))
        assertEquals("pending",tools.proposal!!.requestId);assertEquals("wallet",tools.proposal!!.destination)
    }
    @Test fun overviewActivityAndSpendingDoNotShareTheSameFallback() {
        val entries=listOf(Entry(type="Expense",amount=100000,account="bca",merchant="Lunch",category="Food & Dining",date=day.toString()))
        val s=snapshot(entries)
        val texts=listOf("Overview","Transactions","Spending","Income","Monthly Budgets","Loans","Goals","Accounts","Bills").map {OverviewNarrative.fallback(s,it,YearMonth.from(day))}
        assertEquals(texts.size,texts.distinct().size)
        assertTrue(texts[0].contains("Arus kas"));assertTrue(texts[1].contains("Lunch"));assertFalse(texts[1].startsWith("Aktivitas periode"))
    }
}

