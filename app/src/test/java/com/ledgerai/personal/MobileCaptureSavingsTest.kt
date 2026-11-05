package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MobileCaptureSavingsTest {
    private val accounts=listOf(Account(id="bank",name="BCA"),Account(id="wallet",name="GoPay",type="E-wallet"),Account(id="saving",name="Tabungan",type="Savings"),Account(id="saving2",name="Dana Darurat",type="Savings"))
    private val goal=Goal(id="goal",name="Liburan",account="saving",target=100000000)
    private val day=LocalDate.of(2026,10,7)
    private val snapshot=FinancialSnapshot(accounts,emptyList(),emptyList(),emptyList(),listOf(goal),emptyList(),day)
    private val categories=Taxonomy.defaults.map {Category(it,if(it in Taxonomy.income)"Income"else"Expense")}
    private fun fast(text:String)=FastCapture.prepare(text,snapshot,categories,emptyList())?.first
    @Test fun unseenFoodMerchantAndDecimalShorthandCreateExactDraft() {
        val p=requireNotNull(fast("beli makan secbowl 32.9rb pake gopay"))
        assertEquals("Expense",p.type);assertEquals("secbowl",p.merchant);assertEquals(3290000L,Money.parse(p.amount));assertEquals("wallet",p.account);assertEquals("Food & Dining",p.category)
        assertEquals("2026-10-07",p.date)
    }
    @Test fun clearInputsVaryNamesAmountsAndDirectionsWithoutModel() {
        repeat(100){i->val amount=10000+i*337;val p=requireNotNull(fast("beli makan Warung${('A'.code+i%26).toChar()} $amount pakai GoPay"));assertEquals(amount*100L,Money.parse(p.amount))}
        val p=requireNotNull(fast("tf GoPay ke BCA 73rb admin 2500"));assertEquals("wallet",p.account);assertEquals("bank",p.destination);assertEquals(250000L,Money.parse(p.fee))
    }
    @Test fun riskyInputsRemainInConversationalModel() {
        listOf("jangan catat beli makan 32rb GoPay","beli makan 32rb atau 40rb GoPay","beli makan 32rb GoPay dan kopi 10rb","beli makan 32rb GoPay cicilan 3 bulan bunga 2%","beli makan 32rb pakai GoPay cashback 10%","yang tadi ubah jadi 32rb","berapa total beli makan 32rb GoPay?","beli makan 32rb pake BNI","cek tf GoPay ke BCA 73rb","lihat gaji 6jt di BCA").forEach {assertNull(it,fast(it))}
    }
    @Test fun installmentAbbreviationsStaySeparateFromPrincipalAndReward() {
        for(count in listOf(2,3,6,12,24)) {
            val draft=AiSkills.explicitTerms(AiProposal(action="transaction",amount="90000"),"beli barang 90rb cicil ${count}bln bunga bulanan 1,5% cashback 12% blm masuk")
            assertEquals(count,draft.months);assertEquals("90000",draft.amount);assertEquals("1.5",draft.rate);assertEquals("12",draft.cashbackPercent)
        }
    }
    @Test fun transfersAutomaticallyClassifyAndLinkUniqueGoalWithFeesPreserved() {
        val e=Entry(type="Transfer",account="bank",destination="saving",amount=5000000,transferFee=250000,date=day.toString())
        val saved=SavingsTransfers.normalize(e,accounts,listOf(goal));assertEquals("Savings",saved.type);assertEquals("goal",saved.goalId);assertEquals(e.transferFee,saved.transferFee)
        Finance.validate(saved,accounts)
        val out=SavingsTransfers.normalize(e.copy(account="saving",destination="bank"),accounts,listOf(goal));assertEquals("Savings withdrawal",out.type);assertEquals("goal",out.goalId)
    }
    @Test fun historicalTransfersUpdateGoalExactlyOnceAndIgnoreDeletedAndFuture() {
        val incoming=Entry(type="Transfer",account="bank",destination="saving",amount=5000000,date=day.toString())
        val outgoing=incoming.copy(id="out",account="saving",destination="bank",amount=1000000)
        assertEquals(4000000L,Finance.goalSaved(goal,listOf(incoming,outgoing),listOf(goal),day))
        assertEquals(4000000L,Finance.goalSaved(goal,listOf(SavingsTransfers.normalize(incoming,accounts,listOf(goal)),outgoing),listOf(goal),day))
        assertEquals(0L,Finance.goalSaved(goal,listOf(incoming.copy(deleted=true),incoming.copy(date=day.plusDays(1).toString())),listOf(goal),day))
    }
    @Test fun internalSavingsTransferDoesNotInflateOverallSavedAndSharedGoalIsNotGuessed() {
        val e=Entry(type="Transfer",account="saving",destination="saving2",amount=5000000,date=day.toString())
        assertEquals("Transfer",SavingsTransfers.normalize(e,accounts,listOf(goal)).type)
        val g2=goal.copy(id="goal2",account="saving2")
        assertEquals(0L,Finance.goalSaved(goal.copy(saved=5000000),listOf(e),listOf(goal,g2),day)+Finance.goalSaved(g2,listOf(e),listOf(goal,g2),day)-5000000)
        val shared=listOf(goal,goal.copy(id="shared"))
        assertEquals(0L,Finance.goalSaved(goal,listOf(e.copy(account="bank",destination="saving")),shared,day))
        assertTrue(SavingsTransfers.normalize(e.copy(account="bank",destination="saving"),accounts,shared).goalId.isBlank())
    }
    @Test fun goalHistoryPreservesExplicitAllocationsWhenAccountChanges() {
        val changed=goal.copy(account="saving2")
        val e=Entry(type="Savings",account="bank",destination="saving",amount=3000000,goalId=goal.id,date=day.toString())
        val row=SavingsTransfers.normalize(e,accounts,listOf(changed))
        assertEquals(goal.id,row.goalId);assertEquals(3000000L,Finance.goalSaved(changed,listOf(row),listOf(changed),day))
    }
    @Test fun editAndDeletionRecomputeSavingsWithoutWritingExtraMovement() {
        val row=Entry(id="deposit",type="Transfer",account="bank",destination="saving",amount=3000000,date=day.toString())
        assertEquals(3000000L,Finance.goalSaved(goal,listOf(row),listOf(goal),day))
        assertEquals(5000000L,Finance.goalSaved(goal,listOf(row.copy(amount=5000000)),listOf(goal),day))
        assertEquals(0L,Finance.goalSaved(goal,listOf(row.copy(deleted=true)),listOf(goal),day))
        val out=row.copy(account="saving",destination="bank",amount=2000000)
        assertEquals(0L,Finance.goalSaved(goal,listOf(out),listOf(goal),day))
    }

}
