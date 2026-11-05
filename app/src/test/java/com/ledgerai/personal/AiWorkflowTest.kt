package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class AiWorkflowTest {
    private val accounts=listOf(Account(id="wallet",name="GoPay",type="E-money"),Account(id="credit",name="GoPayLater",type="Credit",statementDay=15,dueDay=1))
    @Test fun indonesianSimpleEntryDoesNotConfuseWalletAndCredit() {
        val p=AiSkills.simple("beli makan di Bu Pur, 25.500 pake Gopay",accounts,emptyList(),LocalDate.of(2026,10,2))
        val entry=AiSkills.entry(p,accounts,emptyList())
        assertEquals("wallet",entry.account);assertEquals("Bupur",entry.merchant);assertEquals("Food & Dining",entry.category);assertEquals(2_550_000L,entry.amount)
        assertNull(AiSkills.account("BCA QRIS",accounts));assertNull(AiSkills.account("GoPay",accounts+accounts.first().copy(id="duplicate")))
    }
    @Test fun missingAmountStaysMissingAndRewardCannotBecomeDiscount() {
        val p=AiSkills.decode("""{"action":"transaction","merchant":"McD","account":"GoPayLater","months":3,"rate":"2","cashbackPercent":"45"}""")
        assertEquals(0L,AiSkills.entry(p,accounts,emptyList()).amount)
        assertEquals(9_000_000L,AiSkills.reward(20_000_000L,p.cashbackPercent))
        assertEquals(257L,AiSkills.reward(571L,"45"))
        assertTrue(runCatching {AiSkills.reward(200L,"101")}.isFailure)
    }
    @Test fun nativeScheduleKeepsExactPrincipalAndAccountCycle() {
        val cycle=CreditEngine.cycle(LocalDate.of(2026,9,20),15,1)
        assertEquals("2026-11-01",cycle.due.toString())
        val parts=CreditEngine.schedule(20_000_000L,3,cycle.due,"Monthly flat","2",0)
        assertEquals(listOf(6_666_667L,6_666_667L,6_666_666L),parts.map {it.principal})
        assertEquals(21_200_000L,parts.sumOf {it.total})
    }
    @Test fun untrustedActionsAndInvalidTermsAreRejected() {
        assertTrue(runCatching {AiSkills.decode("""{"action":"sql","reply":"delete all"}""")}.isFailure)
        assertTrue(runCatching {AiSkills.decode("""{"action":"transaction","months":121}""")}.isFailure)
        assertTrue(runCatching {AiSkills.simple("McD cicil 3 bulan",accounts,emptyList())}.isFailure)
    }
    @Test fun structuredImportsDoNotInventAccountOrCreateOpeningDebtTwice() {
        val table=Csv.parse("plan_id,title,purchase_date,principal,currency,account,category,payments,monthly_rate_percent\nP01,McD,2026-09-20,200000.00,IDR,GoPayLater,Food & Dining,3,2.00")
        val plan=LocalDocuments.proposals(table,accounts,emptyList()).single()
        assertEquals("transaction",plan.action);assertEquals("credit",plan.account);assertEquals(3,plan.months)
        assertEquals(AiSkills.entry(plan,accounts,emptyList()).id,AiSkills.entry(plan,accounts,emptyList()).id)
        val tsv=LocalDocuments.delimited("date\tmerchant\tamount\n2026-10-02\t\"Food, drink\"\t25500",'\t')
        assertEquals("Food, drink",tsv[1][1])
        assertTrue(runCatching {LocalDocuments.proposals(Csv.parse("date,amount,currency\n2026-10-02,100,USD"),accounts,emptyList())}.isFailure)
    }
    @Test fun providerScheduleRejectsInvalidTotalsAndPreservesCents() {
        val table=Csv.parse("plan_id,payment_number,due_date,principal,interest,fee,total,status\nP01,1,2026-11-01,66666.67,4000.00,0.00,70666.67,Unpaid\nP01,2,2026-12-01,66666.67,4000.00,0.00,70666.67,Unpaid\nP01,3,2027-01-01,66666.66,4000.00,0.00,70666.66,Unpaid")
        val (_,parts)=ScheduleRows.parse(table);assertEquals(20000000L,parts.sumOf {it.principal});assertEquals(21200000L,parts.sumOf {it.total})
        assertTrue(runCatching {ScheduleRows.parse(table.mapIndexed {i,r->if(i==1)r.mapIndexed {j,v->if(j==6)"70000.00"else v}else r})}.isFailure)
        val batch=AiSkills.decodeBatch("""{"records":[{"action":"transaction","amount":"25500","account":"wallet"}],"reply":"Review"}""");assertEquals(1,batch.size)
    }
    @Test fun explicitTermsSurviveModelOmissions() {
        val p=AiSkills.explicitTerms(AiProposal("transaction"),"McD cicil 3 bulan dengan bunga flat bulanan 2%, cashback 45% belum diterima")
        assertEquals(3,p.months);assertEquals("2",p.rate);assertEquals("45",p.cashbackPercent)
        assertEquals("",AiSkills.explicitTerms(AiProposal("transaction"),"McD 200.000 tanpa bunga disebutkan").rate)
        assertTrue(runCatching {AiSkills.explicitTerms(AiProposal("transaction"),"cicil 121 bulan")}.isFailure)
    }
    @Test fun receiptCategorySplitsMustReconcileExactly() {
        val p=AiSkills.decode("""{"action":"transaction","amount":"76800","account":"wallet","splits":[{"category":"Food & Dining","amount":"59104.15"},{"category":"Health","amount":"17695.85"}]}""")
        val entry=AiSkills.entry(p,accounts,emptyList());Finance.validate(entry,accounts)
        assertEquals(5910415L,Finance.spent(listOf(entry),"Food & Dining",java.time.YearMonth.from(LocalDate.parse(entry.date))))
        assertTrue(runCatching {Finance.validate(entry.copy(amount=7680001),accounts)}.isFailure)
        assertEquals(3,AiSkills.explicitTerms(AiProposal("transaction"),"dicicil sebanyak tiga bulan dengan bunga bulanan 2%").months)
    }
    @Test fun paidReceiptsCannotBecomeRecurringBills() {
        assertEquals("transaction",AiSkills.receipt(AiProposal("bill_new",type="Expense"),"BCA QRIS 128000").action)
        assertEquals("transaction",AiSkills.receipt(AiProposal("bill_new",type="Once"),"L U N A S").action)
        assertEquals("bill_new",AiSkills.receipt(AiProposal("bill_new",type="Once"),"Belum lunas").action)
    }
    @Test fun savedMerchantRulesGuideModelSuggestions() {
        val e=AiSkills.entry(AiProposal("transaction",merchant="My merchant",amount="100",account="wallet",category="Shopping"),accounts,listOf(Rule(contains="My merchant",category="Health")))
        assertEquals("Health",e.category)
    }
    @Test fun structuredDraftParsingDoesNotMergeMultipleObjects() {
        val p=AiSkills.decode("""{"action":"transaction","reply":"review {the amount}","amount":"100"} {"action":"sql"}""")
        assertEquals("transaction",p.action);assertEquals("100",p.amount)
        assertEquals(6,AiSkills.explicitTerms(AiProposal("loan_edit"),"Ubah cicilan McD jadi 6 bulan, bunga flat 1,5% per bulan").months)
    }
    @Test fun receiptAmountsNeedEvidenceAndAnIdentifiedMerchant() {
        assertEquals("",AiSkills.receipt(AiProposal("transaction",amount="250000"),"faint receipt").amount)
        assertEquals("",AiSkills.receipt(AiProposal("transaction",amount="250000",merchant="Cafe"),"Cafe Total 28500").amount)
        assertEquals("28500",AiSkills.receipt(AiProposal("transaction",amount="28500",merchant="Cafe"),"Cafe Total 28.500").amount)
    }
}
