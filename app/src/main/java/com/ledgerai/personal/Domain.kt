package com.ledgerai.personal

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** Persisted money uses integer hundredths of rupiah. */
object Money {
    const val MAX = 900_000_000_000_000L
    fun format(value:Long):String="Rp."+NumberFormat.getNumberInstance(Locale("id","ID")).apply {minimumFractionDigits=2;maximumFractionDigits=2}.format(BigDecimal.valueOf(value,2))
    fun edit(value:Long):String=if(value%100L==0L)(value/100L).toString()else BigDecimal.valueOf(value,2).toPlainString().replace('.',',')
    fun parse(input: String): Long = evaluate(input,false,false)
    fun parseRoundedRupiah(input: String): Long = evaluate(input,false,true)
    fun calculate(input:String):Long = evaluate(input,true,false)
    private fun evaluate(input:String,allowNegative:Boolean,roundToWholeRupiah:Boolean):Long {
        val clean = input.lowercase().replace(Regex("rp\\.?"), "").replace(" ", "").replace("×", "*").replace("÷", "/")
        val tokens = Regex("(?:\\d[\\d.,]*)(?:million|thousand|juta|ribu|jt|rb|k|m)?|[+*/()-]").findAll(clean).map { it.value }.toList()
        require(tokens.joinToString("") == clean && tokens.isNotEmpty()) { "Enter an amount, e.g. 150.000 or 125000 + 45000" }
        var index = 0
        fun number(token: String): BigDecimal {
            val suffix = Regex("[a-z]+$").find(token)?.value.orEmpty()
            var n = token.removeSuffix(suffix)
            n = when {
                n.contains('.') && n.contains(',') -> n.replace(".", "").replace(',', '.')
                suffix.isNotEmpty() -> n.replace(',', '.')
                Regex("\\d{1,3}([.,]\\d{3})+").matches(n) -> n.replace(".", "").replace(",", "")
                else -> n.replace(',', '.')
            }
            val factor = when(suffix) { "m", "million", "juta", "jt" -> 1_000_000; "k", "thousand", "ribu", "rb" -> 1000; else -> 1 }
            return n.toBigDecimal().multiply(factor.toBigDecimal())
        }
        lateinit var expression: () -> BigDecimal
        fun factor(): BigDecimal {
            require(index < tokens.size) { "Incomplete calculation" }
            if(tokens[index] == "(") { index++; val n=expression(); require(index < tokens.size && tokens[index++] == ")"); return n }
            if(tokens[index] == "-") { index++; return factor().negate() }
            return number(tokens[index++])
        }
        fun term(): BigDecimal {
            var n=factor()
            while(index < tokens.size && tokens[index] in listOf("*", "/")) { val op=tokens[index++]; val b=factor(); n=if(op=="*") n*b else n.divide(b, 12, RoundingMode.HALF_UP) }
            return n
        }
        expression = { var n=term(); while(index < tokens.size && tokens[index] in listOf("+", "-")) { val op=tokens[index++]; val b=term(); n=if(op=="+") n+b else n-b }; n }
        val scaled=expression()
        val result=if(roundToWholeRupiah) scaled.setScale(0, RoundingMode.HALF_UP).multiply(BigDecimal(100)).longValueExact()
        else scaled.multiply(BigDecimal(100)).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
        require(index == tokens.size && result in (if(allowNegative)-MAX else 0L)..MAX) { "Use an amount with at most two decimal places" }
        return result
    }
}

object Finance {
    fun balanceChangePercent(current:Long,previous:Long,hasHistory:Boolean):Double? =
        if(!hasHistory || previous<=0) null else (current-previous).toDouble()/previous*100
    fun budgetStatus(spent:Long,assigned:Long,hasBudget:Boolean=false):String = when {
        assigned<=0 && !hasBudget -> "Set your first budget"
        spent>=assigned -> "You Have to Stop"
        spent.toDouble()/assigned>=0.75 -> "Slow down!"
        else -> "Nice job!"
    }
    fun goalSaved(goal:Goal,entries:List<Entry>,goals:List<Goal> = listOf(goal),today:LocalDate=LocalDate.now()):Long = SavingsTransfers.goalSaved(goal,entries,goals,today).coerceAtLeast(0)
    fun netWorth(accounts:List<Account>,tx:List<Entry>):Long {
        val included=accounts.filter {it.included}.map {it.id}.toSet()
        val principal=tx.filter {!it.deleted && it.account in included && it.date<=LocalDate.now().toString()}.sumOf {
            when(it.type) {"Borrow","Collect" -> -it.amount; "Repay","Lend" -> it.amount;else->0L}
        }
        return accounts.filter {it.included}.sumOf {balance(it,tx)}+principal
    }
    fun balance(account: Account, tx: List<Entry>, through: LocalDate = LocalDate.now()): Long {
        val end=through.toString();var balance=account.opening
        for(t in tx) {
            if(t.deleted || t.date>end)continue
            val delta = when {
                (t.type=="Transfer" || t.type=="Savings" || t.type=="Savings withdrawal" || t.type=="Loan payment") && t.destination == account.id -> t.amount
                t.account != account.id -> 0L
                t.type=="Balance adjustment" -> if(t.method=="balance_adjustment_in")t.amount else -t.amount
                t.type=="Income" || t.type=="Refund" || t.type=="Borrow" || t.type=="Collect" -> t.amount
                else -> -t.amount
            }
            balance=Math.addExact(balance,delta)
        }
        return balance
    }
    /** Balances for a screen in one transaction pass instead of one pass per account. */
    fun balances(accounts:List<Account>,tx:List<Entry>,through:LocalDate=LocalDate.now()):Map<String,Long> {
        val result=accounts.associate {it.id to it.opening}.toMutableMap()
        val end=through.toString()
        for(t in tx) {
            if(t.deleted || t.date>end)continue
            val destinationCredit=(t.type=="Transfer" || t.type=="Savings" || t.type=="Savings withdrawal" || t.type=="Loan payment") && t.destination in result
            if(destinationCredit)result[t.destination]=Math.addExact(result.getValue(t.destination),t.amount)
            if(t.account in result && !(destinationCredit && t.account==t.destination)) {
                val delta=if(t.type=="Balance adjustment") {if(t.method=="balance_adjustment_in")t.amount else -t.amount} else if(t.type=="Income" || t.type=="Refund" || t.type=="Borrow" || t.type=="Collect")t.amount else -t.amount
                result[t.account]=Math.addExact(result.getValue(t.account),delta)
            }
        }
        return result
    }
    fun total(tx: List<Entry>, type: String, month: YearMonth = YearMonth.now(), today: LocalDate = LocalDate.now()):Long {
        val rows = FinancialActivity.rows(tx, FinancePeriod.month(month, today))
        return rows.map { if(type=="Expense") FinancialActivity.spending(it) else if(it.type==type) it.amount else 0L }.sumMoney()
    }
    /** One pass for all category totals, preserving explicit Refund netting in reports. */
    fun categoryTotals(entries:List<Entry>,month:YearMonth,income:Boolean,includeRefund:Boolean=true,today:LocalDate=LocalDate.now()):Map<String,Long> {
        val result=mutableMapOf<String,Long>();val period=month.toString();val cutoff=today.toString()
        for(t in entries) {
            if(t.deleted || !t.date.startsWith(period) || t.date>cutoff)continue
            if(income) {
                if(t.type=="Income") {val key=Taxonomy.canonical(t.category);result[key]=(result[key]?:0L)+t.amount}
            } else if(t.type=="Expense" || (includeRefund && t.type=="Refund")) {
                val sign=if(t.type=="Refund")-1L else 1L
                if(t.splits.isNotBlank())for(part in t.splits.split(';')) {
                    val pair=part.split('|');val key=Taxonomy.canonical(pair[0]);result[key]=(result[key]?:0L)+sign*Money.parse(pair[1])
                } else {val key=Taxonomy.canonical(t.category);result[key]=(result[key]?:0L)+sign*t.amount}
            }
        }
        return result
    }
    fun spent(tx: List<Entry>, category: String, month: YearMonth = YearMonth.now(), rollover: Boolean=false): Long = tx.filter { !it.deleted && it.type in listOf("Expense","Refund") && it.date <= LocalDate.now().toString() && (if(rollover) it.date.take(7)<=month.toString() else it.date.startsWith(month.toString())) }.sumOf { t ->
        (if(t.type=="Refund") -1L else 1L) * (if(t.splits.isNotBlank()) t.splits.split(";").sumOf { val p=it.split("|"); if(Taxonomy.canonical(p[0])==Taxonomy.canonical(category)) Money.parse(p[1]) else 0L } else if(Taxonomy.canonical(t.category)==Taxonomy.canonical(category)) t.amount else 0L)
    }
    data class BudgetMonth(val category:String,val month:YearMonth,val allocation:Budget?,val assigned:Long,val carried:Long,val spent:Long,val rollover:Boolean) {
        val available:Long get()=assigned+carried
        val remaining:Long get()=available-spent
    }
    /** Each month owns its allocation. Only its closing balance can pass to the next month. */
    fun budgetMonths(budgets:List<Budget>,entries:List<Entry>,month:YearMonth,asOf:LocalDate=LocalDate.now()):List<BudgetMonth> {
        val relevant=budgets.filter {it.month<=month.toString()}
        if(relevant.isEmpty())return emptyList()
        val categories=relevant.map {Taxonomy.canonical(it.category)}.toSet()
        val spending=mutableMapOf<Pair<String,String>,Long>()
        val today=asOf.toString()
        for(t in entries) {
            if(t.deleted || t.type!="Expense" || t.date>today || t.date.take(7)>month.toString())continue
            val period=t.date.take(7)
            if(t.splits.isNotBlank())for(part in t.splits.split(';')) {
                val pair=part.split('|');val category=Taxonomy.canonical(pair[0]);if(category !in categories)continue
                val key=category to period;spending[key]=(spending[key]?:0L)+Money.parse(pair[1])
            } else {val category=Taxonomy.canonical(t.category);if(category in categories){val key=category to period;spending[key]=(spending[key]?:0L)+t.amount}}
        }
        return relevant.groupBy {Taxonomy.canonical(it.category)}.mapNotNull {(category,history)->
            val byMonth=history.groupBy {YearMonth.parse(it.month)}.mapValues {(_,rows)->rows.first().copy(category=category,amount=rows.sumOf {it.amount},adjustment=rows.sumOf {it.adjustment},rollover=rows.any {it.rollover})}
            var cursor=byMonth.keys.minOrNull()!!;var carry=0L;var rolling=false;var result:BudgetMonth?=null
            while(cursor<=month) {
                val allocation=byMonth[cursor]
                if(allocation!=null || rolling) {
                    val used=spending[category to cursor.toString()]?:0L
                    val state=BudgetMonth(category,cursor,allocation,(allocation?.amount?:0)+(allocation?.adjustment?:0),carry,used,allocation?.rollover?:rolling)
                    if(cursor==month)result=state
                    rolling=state.rollover;carry=if(rolling)state.remaining else 0L
                } else {carry=0;rolling=false}
                cursor=cursor.plusMonths(1)
            }
            result
        }.sortedBy {it.category}
    }
    fun availableToAssign(accounts:List<Account>,entries:List<Entry>,budgets:List<Budget>,today:LocalDate=LocalDate.now()):Long {
        val cash = balances(accounts.filter { it.included && it.type !in listOf("Credit","Savings","Investment") }, entries, today).values.sumMoney()
        val reserved = budgetMonths(budgets,entries,YearMonth.from(today),today).map { it.remaining.coerceAtLeast(0) }.sumMoney()
        return Math.subtractExact(cash, reserved)
    }
    fun duplicate(a: Entry, b: Entry) = !b.deleted && a.id != b.id && a.account==b.account && a.date==b.date && a.type==b.type && a.amount==b.amount && a.merchant.trim().equals(b.merchant.trim(),true)
    fun nextDate(date: LocalDate, recurrence: String, anchor: Int = date.dayOfMonth): LocalDate = when(recurrence) {
        "Weekly" -> date.plusWeeks(1)
        "Monthly" -> date.plusMonths(1).withDayOfMonth(minOf(anchor,date.plusMonths(1).lengthOfMonth()))
        "Yearly" -> date.plusYears(1).withDayOfMonth(minOf(anchor,date.plusYears(1).lengthOfMonth()))
        else -> date
    }
    fun occurrences(bill: Bill, through: LocalDate): List<LocalDate> {
        if(bill.status!="Active") return emptyList()
        val dates= mutableListOf<LocalDate>(); var d=LocalDate.parse(bill.due)
        while(!d.isAfter(through) && dates.size<500) { dates.add(d); if(bill.recurrence=="Once") break; d=nextDate(d,bill.recurrence,bill.anchor) }
        return dates
    }
    fun category(text: String, rules: List<Rule>): String {
        val s=text.lowercase()
        rules.firstOrNull { s.contains(it.contains.lowercase()) }?.let { return it.category }
        return when {
            listOf("lunch","dinner","coffee","cafe","restaurant","makan","kopi").any(s::contains) -> "Food & Dining"
            listOf("grab","gojek","fuel","shell","parking","bensin").any(s::contains) -> "Transportation"
            listOf("grocery","supermarket","superindo","indomaret").any(s::contains) -> "Groceries"
            listOf("netflix","spotify","subscription").any(s::contains) -> "Subscriptions"
            listOf("electricity","internet","listrik","water").any(s::contains) -> "Utilities & Bills"
            else -> "Other"
        }
    }
    fun natural(text: String, accounts: List<Account>, rules: List<Rule>): Entry {
        val lower=text.lowercase()
        val amountToken=Regex("\\d[\\d.,]*\\s*(?:million|thousand|juta|ribu|jt|rb|k|m)?",RegexOption.IGNORE_CASE).find(text)?.value ?: error("Include an amount, such as 65k")
        val type=when { Regex("\\b(moved|transfer|pindah)\\b").containsMatchIn(lower)->"Transfer"; Regex("\\b(loaned|lent)\\b").containsMatchIn(lower)->"Lend"; Regex("\\b(borrowed|loan received)\\b").containsMatchIn(lower)->"Borrow"; Regex("\\b(salary|got|received|gaji)\\b").containsMatchIn(lower)->"Income"; else->"Expense" }
        val named=accounts.filter { lower.contains(it.name.lowercase()) }.sortedBy { lower.indexOf(it.name.lowercase()) }
        var description=text.replace(amountToken,"")
        named.forEach {description=description.replace(it.name,"",ignoreCase=true)}
        description=description.replace(Regex("(?i)\\b(spent|paid|received|got|moved|transfer|from|using|with|via|yesterday|today|on|at|to|rp)\\b")," ").replace(Regex("\\s+")," ").trim()
        return Entry(type=type,amount=Money.parse(amountToken),account=(named.firstOrNull()?:accounts.firstOrNull())?.id ?: error("Create an account first"),destination=if(type=="Transfer") named.getOrNull(1)?.id.orEmpty() else "",merchant=description.ifBlank {if(type=="Transfer")"Account transfer" else "Transaction"},category=if(type=="Income") "Salary" else category(text,rules),date=LocalDate.now().minusDays(if(lower.contains("yesterday")) 1 else 0).toString(),method="natural_language",note="Original: $text")
    }
    fun validate(entry: Entry, accounts: List<Account>) {
        require(entry.type in listOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Loan payment","Borrow","Repay","Lend","Collect","Balance adjustment")) { "Unsupported transaction type" }
        if(entry.type=="Balance adjustment")require(entry.method in listOf("balance_adjustment_in","balance_adjustment_out")&&entry.destination.isBlank()) {"Invalid balance adjustment"}
        require(entry.transferFee in 0..Money.MAX && (entry.type in SavingsTransfers.movementTypes || entry.transferFee==0L)) {"Fees can only be attached to transfers"}
        require(entry.amount<=Money.MAX-entry.transferFee)
        require(entry.amount in 1..Money.MAX) { "Amount must be greater than zero" }
        require(accounts.any { it.id==entry.account }) { "Choose an account" }
        require(!LocalDate.parse(entry.date).isAfter(LocalDate.now())) { "Use Bills for future payments" }
        if(entry.type in listOf("Transfer","Savings","Savings withdrawal","Loan payment")) require(entry.destination!=entry.account && accounts.any { it.id==entry.destination }) { "Choose a different destination account" }
        if(entry.type=="Savings") require(accounts.any {it.id==entry.destination && it.type=="Savings"} && accounts.first {it.id==entry.account}.type!="Credit") { "Choose a savings destination and a non-credit source" }
        if(entry.type=="Savings withdrawal") require(accounts.any {it.id==entry.account && it.type=="Savings"}) { "Withdraw from a savings account" }
        if(entry.type=="Loan payment") require(accounts.any {it.id==entry.destination && it.type=="Credit"} && accounts.first {it.id==entry.account}.type!="Credit") { "Choose a loan destination and a non-credit source" }
        if(entry.splits.isNotBlank()) {
            require(entry.type=="Expense") { "Only expenses support category splits" }
            val values=entry.splits.split(";").map { val p=it.split("|"); require(p.size==2 && p[0].isNotBlank()); Money.parse(p[1]).also { require(it>0) } }
            require(values.sum()==entry.amount) { "Splits must equal the transaction total" }
        }
    }
}
