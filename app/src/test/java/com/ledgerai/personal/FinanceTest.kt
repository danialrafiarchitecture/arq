package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinanceTest {
    private val account=Account(id="bank",name="BCA",opening=1_000_000)
    @Test fun parsesIndonesianAmountsAndArithmetic() {
        listOf("Rp 15.000" to 15_000L,"Rp15,000" to 15_000L,"8.5 million" to 8_500_000L,"42 thousand" to 42_000L,"125000 + 45000" to 170_000L,"500000 / 4" to 125_000L,"(100+50)*2" to 300L).forEach {(s,n)->assertEquals(s,n*100,Money.parse(s))}
    }
    @Test fun rejectsFractionalAndInvalidAmounts() {listOf("1/3","-50","oops","500+","1/0","9000000000001").forEach {assertTrue(it,runCatching {Money.parse(it)}.isFailure)}}
    @Test fun transfersConserveTotalAndDoNotCreateSpending() {
        val wallet=Account(id="wallet",name="GoPay",opening=0);val entries=listOf(Entry(type="Transfer",amount=500_000,account=account.id,destination=wallet.id))
        assertEquals(500_000,Finance.balance(account,entries));assertEquals(500_000,Finance.balance(wallet,entries));assertEquals(0,Finance.total(entries,"Expense"));assertEquals(0,Finance.total(entries,"Income"))
    }
    @Test fun principalIsNotIncomeOrExpense() {val tx=listOf(Entry(type="Borrow",amount=300_000,account="bank"),Entry(type="Repay",amount=100_000,account="bank"));assertEquals(1_200_000,Finance.balance(account,tx));assertEquals(0,Finance.total(tx,"Income"));assertEquals(0,Finance.total(tx,"Expense"))}
    @Test fun borrowingAndLendingDoNotInventNetWorth() {val tx=listOf(Entry(type="Borrow",amount=300_000,account="bank"),Entry(type="Lend",amount=100_000,account="bank"));assertEquals(1_200_000,Finance.balance(account,tx));assertEquals(1_000_000,Finance.netWorth(listOf(account),tx))}
    @Test fun expenseIncomeAndDeletedRecords() {val tx=listOf(Entry(type="Income",amount=1_000_000,account="bank"),Entry(amount=100_000,account="bank"),Entry(amount=800_000,account="bank",deleted=true));assertEquals(1_900_000,Finance.balance(account,tx));assertEquals(100_000,Finance.total(tx,"Expense"))}
    @Test fun futureIncomeCannotFundToday() {val tx=listOf(Entry(type="Income",amount=8_000_000,account="bank",date=LocalDate.now().plusDays(1).toString()));assertEquals(1_000_000,Finance.balance(account,tx));assertEquals(0,Finance.total(tx,"Income"))}
    @Test fun splitsMustExactlyMatchTotal() {val good=Entry(amount=10_000_000,account="bank",splits="Groceries|75000;Shopping|25000");Finance.validate(good,listOf(account));assertEquals(7_500_000,Finance.spent(listOf(good),"Groceries"));assertEquals(2_500_000,Finance.spent(listOf(good),"Shopping"));assertTrue(runCatching {Finance.validate(good.copy(amount=90_000),listOf(account))}.isFailure)}
    @Test fun budgetPeriodAndRolloverAreDistinct() {val tx=listOf(Entry(amount=100,category="Other",date=YearMonth.now().minusMonths(1).atDay(1).toString()),Entry(amount=200,category="Other"));assertEquals(200,Finance.spent(tx,"Other"));assertEquals(300,Finance.spent(tx,"Other",rollover=true))}
    @Test fun duplicateIncludesTypeAndAccount() {val a=Entry(amount=100,merchant="Coffee",account="bank");assertTrue(Finance.duplicate(a,a.copy(id="new",merchant=" coffee ")));assertFalse(Finance.duplicate(a,a.copy(id="new",type="Income")));assertFalse(Finance.duplicate(a,a.copy(id="new",account="cash")))}
    @Test fun recurrencePreservesMonthEndAnchor() {val feb=Finance.nextDate(LocalDate.of(2026,1,31),"Monthly",31);assertEquals(LocalDate.of(2026,2,28),feb);assertEquals(LocalDate.of(2026,3,31),Finance.nextDate(feb,"Monthly",31))}
    @Test fun commitmentsIncludeRepeatOccurrencesNotJustFirst() {val b=Bill(amount=100,due="2026-01-01",recurrence="Weekly",anchor=1);assertEquals(5,Finance.occurrences(b,LocalDate.of(2026,1,30)).size);assertEquals(0,Finance.occurrences(b.copy(status="Paused"),LocalDate.of(2026,1,30)).size)}
    @Test fun userRulesOverrideBuiltInCategories() {assertEquals("Work & Business",Finance.category("Coffee at Starbucks",listOf(Rule(contains="starbucks",category="Work & Business"))))}
    @Test fun parsesNaturalTransfersWithAccountDirection() {val wallet=Account(id="wallet",name="GoPay");val e=Finance.natural("Moved 500k from BCA to GoPay",listOf(account,wallet),emptyList());assertEquals("Transfer",e.type);assertEquals(50_000_000,e.amount);assertEquals("bank",e.account);assertEquals("wallet",e.destination)}
    @Test fun csvHandlesQuotedCommaNewlineAndEscapedQuotes() {val rows=Csv.parse("date,merchant,amount\n2026-01-01,\"Cafe, \"\"One\"\"\nShop\",100\n");assertEquals(2,rows.size);assertEquals("Cafe, \"One\"\nShop",rows[1][1])}
    @Test fun backupEncryptionRoundTripAndWrongPassword() {val snapshot=Snapshot(accounts=listOf(account),entries=listOf(Entry(amount=100,account="bank")),budgets=emptyList(),goals=emptyList(),bills=emptyList(),rules=emptyList(),categories=emptyList(),allocations=emptyList());val bytes=Backup.encrypt(snapshot,"a-long-test-password");assertEquals(snapshot,Backup.decrypt(bytes,"a-long-test-password"));assertTrue(runCatching {Backup.decrypt(bytes,"incorrect-password")}.isFailure);bytes[bytes.lastIndex]=(bytes.last().toInt() xor 1).toByte();assertTrue(runCatching {Backup.decrypt(bytes,"a-long-test-password")}.isFailure)}
}
