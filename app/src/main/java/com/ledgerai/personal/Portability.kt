package com.ledgerai.personal

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.room.withTransaction
import com.google.gson.Gson
import java.security.SecureRandom
import java.time.LocalDate
import java.time.ZoneId
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

fun java.io.InputStream.readLimited(limit:Int):ByteArray {
    val output=java.io.ByteArrayOutputStream()
    val buffer=ByteArray(8192)
    var total=0
    while(true) {
        val count=read(buffer)
        if(count<0)break
        total+=count
        require(total<=limit) { "File exceeds the supported size limit" }
        output.write(buffer,0,count)
    }
    return output.toByteArray()
}

data class Snapshot(val version:Int=4,val currency:String="IDR",val accounts:List<Account>,val entries:List<Entry>,val budgets:List<Budget>,val goals:List<Goal>,val bills:List<Bill>,val rules:List<Rule>,val categories:List<Category>,val allocations:List<Allocation>,val installments:List<InstallmentPlan> = emptyList(),val templates:List<BillTemplate> = emptyList(),val histories:List<ScheduleHistory> = emptyList(),val rewards:List<PendingReward> = emptyList(),val commits:List<FinancialCommit> = emptyList(),val adjustments:List<BalanceAdjustment> = emptyList(),val merchantAliases:List<MerchantAlias> = emptyList(),val upcomingBudgetPlans:List<StoredBudgetPlan> = emptyList())
object Backup {
    suspend fun snapshot(vm:LedgerViewModel):Snapshot=vm.db.withTransaction {
        val dao=vm.db.ledger()
        Snapshot(accounts=dao.allAccounts(),entries=dao.allEntries(),budgets=dao.allBudgets(),goals=dao.allGoals(),bills=dao.allBills(),rules=dao.allRules(),categories=dao.allCategories(),allocations=dao.allAllocations(),installments=dao.allInstallments(),templates=dao.currentTemplates(),histories=dao.currentHistories(),rewards=dao.currentRewards(),commits=vm.db.agentState().commits(),adjustments=vm.db.agentState().adjustments(),merchantAliases=vm.db.agentState().merchants(),upcomingBudgetPlans=vm.db.budgetPlans().approved())
    }
    fun encrypt(snapshot:Snapshot,password:String):ByteArray {
        require(password.length>=10) {"Use a backup password with at least 10 characters"}
        val salt=ByteArray(16).also {SecureRandom().nextBytes(it)};val nonce=ByteArray(12).also {SecureRandom().nextBytes(it)}
        val key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password.toCharArray(),salt,210_000,256)).encoded
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply {init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,nonce))}
        return "LDGR01".toByteArray()+salt+nonce+cipher.doFinal(Gson().toJson(snapshot).toByteArray(Charsets.UTF_8))
    }
    fun decrypt(bytes:ByteArray,password:String):Snapshot {
        require(bytes.size in 51..20_000_000 && String(bytes.copyOfRange(0,6))=="LDGR01") {"This isn't a supported arq. / Ledger backup"}
        val key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password.toCharArray(),bytes.copyOfRange(6,22),210_000,256)).encoded
        val cipher=Cipher.getInstance("AES/GCM/NoPadding").apply {init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,bytes.copyOfRange(22,34)))}
        val result=try {Gson().fromJson(MoneyMigration.backupJson(String(cipher.doFinal(bytes.copyOfRange(34,bytes.size)),Charsets.UTF_8)),Snapshot::class.java)} catch(e:Exception) {error("Couldn't unlock backup. Check the password and file.")}
        val normalized=result.copy(categories=result.categories.map {it.copy(key=it.key?.takeIf {key->key.isNotBlank()}?:CategoryKey.legacy(it.name),icon=it.icon?:"",replacement=it.replacement?:"",group=it.group?:if(it.name in Taxonomy.income)"Income" else "Expense")},goals=result.goals.map {it.copy(account=it.account?:"")},accounts=result.accounts.map {a->a.copy(icon=a.icon?:"",provider=a.provider?:"",loanKind=a.loanKind?:"Credit card",nextPosting=a.nextPosting?:"",postingDay=a.postingDay.coerceIn(1,31),annualRate=a.annualRate?:"0",interestMode=a.interestMode?:"Legacy fixed",interestStart=a.interestStart?:"")},entries=result.entries.map {it.copy(goalId=it.goalId?:"")},bills=result.bills.map {it.copy(loanAccount=it.loanAccount?:"",plan=it.plan?:"",installmentId=it.installmentId?:"",templateId=it.templateId?:"")},installments=(result.installments?:emptyList()).map {it.copy(interestMethod=it.interestMethod?:"Fixed interest",monthlyRate=it.monthlyRate?:"0",statementDate=it.statementDate?:"",calculatedSchedule=it.calculatedSchedule?:"",scheduleVersion=it.scheduleVersion.coerceAtLeast(1),status=it.status?:"Active")},templates=result.templates?:emptyList(),histories=result.histories?:emptyList(),rewards=result.rewards?:emptyList(),commits=result.commits?:emptyList(),adjustments=result.adjustments?:emptyList(),merchantAliases=result.merchantAliases?:emptyList(),upcomingBudgetPlans=result.upcomingBudgetPlans?:emptyList())
        validate(normalized);return normalized
    }
    fun validate(s:Snapshot) {
        require(s.version in 2..4 && s.currency=="IDR") {"Unsupported backup version or currency"}
        fun unique(ids:List<String>){require(ids.none {it.isBlank()}&&ids.distinct().size==ids.size){"Backup contains duplicate or missing record IDs"}}
        listOf(s.accounts.map {it.id},s.entries.map {it.id},s.bills.map {it.id},s.goals.map {it.id},s.budgets.map {it.id},s.rules.map {it.id},s.allocations.map {it.id},s.templates.map {it.id},s.histories.map {it.id},s.categories.map {it.name}).forEach(::unique)
        unique(s.categories.filterNot {it.archived}.map {it.key})
        unique(s.upcomingBudgetPlans.map {it.id})
        require(s.upcomingBudgetPlans.size <= 500)
        s.upcomingBudgetPlans.forEach { plan ->
            require(plan.state in setOf(BudgetPlanState.APPROVED_UPCOMING.name, BudgetPlanState.CONFLICT.name) && plan.payload.length <= 65536)
            val proposal = plan.proposal()
            require(proposal.month == plan.month && proposal.lines.size in 1..BudgetPlanRules.MAX_LINES)
            java.time.YearMonth.parse(proposal.month)
            require(proposal.lines.map {it.key}.distinct().size == proposal.lines.size && proposal.lines.all {it.key.isNotBlank() && it.name.isNotBlank() && it.amount in 0..Money.MAX})
        }
        require(s.rewards.map {it.id}.distinct().size==s.rewards.size);s.rewards.forEach {r->require(r.amount in 1..Money.MAX && r.status in listOf("Pending","Received"));require(s.entries.any {it.id==r.entryId});if(r.status=="Received")require(s.entries.any {it.id==r.receivedEntry && it.type=="Income"})}
        require(s.merchantAliases.map {it.alias}.distinct().size==s.merchantAliases.size)
        s.merchantAliases.forEach {alias->require(alias.alias.isNotBlank()&&alias.canonicalName.isNotBlank()&&s.categories.any {it.key==alias.categoryKey})}
        require(s.commits.map {it.requestId}.distinct().size==s.commits.size)
        require(s.adjustments.map {it.id}.distinct().size==s.adjustments.size)
        s.adjustments.forEach {a->
            require(s.accounts.any {it.id==a.accountId}&&a.reason.isNotBlank())
            require(a.previousBalance in -Money.MAX..Money.MAX&&a.actualBalance in -Money.MAX..Money.MAX)
            require(Math.subtractExact(a.actualBalance,a.previousBalance)==a.delta&&a.delta!=0L&&a.delta in -Money.MAX..Money.MAX)
            require(s.entries.any {it.id==a.entryId&&it.type=="Balance adjustment"&&it.account==a.accountId&&it.amount==kotlin.math.abs(a.delta)&&!it.deleted&&it.method==if(a.delta>0)"balance_adjustment_in"else"balance_adjustment_out"})
        }
        require(s.adjustments.map {it.entryId}.distinct().size==s.adjustments.size)
        require(s.entries.filter {it.type=="Balance adjustment"}.all {entry->s.adjustments.any {it.entryId==entry.id}})
        require(s.accounts.size<=1000 && s.entries.size<=100_000)
        require(s.accounts.map {it.id}.distinct().size==s.accounts.size && s.entries.map {it.id}.distinct().size==s.entries.size)
        s.accounts.forEach {require(it.name.isNotBlank() && it.opening in -Money.MAX..Money.MAX);require(listOf(it.monthlyInterest,it.adminFee,it.cardFee).all {amount->amount in 0..Money.MAX});require(it.interestTaxBps in 0..10000);if(it.monthlyEnabled){LocalDate.parse(it.nextPosting);require(it.postingDay in 1..31)}}
        require(s.installments.map {it.id}.distinct().size==s.installments.size)
        s.installments.forEach {p->ScheduledFinance.schedule(p.principal,p.interest,p.months,LocalDate.parse(p.firstDue));require(s.accounts.any {it.id==p.sourceAccount && it.type!="Credit"});require(p.loanAccount.isEmpty() || s.accounts.any {it.id==p.loanAccount && it.type=="Credit"})}
        s.bills.filter {it.installmentId.isNotEmpty()}.forEach {b->require(s.installments.any {it.id==b.installmentId});require(b.principalAmount>=0 && b.interestAmount>=0 && b.feeAmount>=0 && b.amount==b.principalAmount+b.interestAmount+b.feeAmount)}
        s.entries.forEach {Finance.validate(it,s.accounts)}
        s.bills.forEach {require(it.amount in 1..Money.MAX && s.accounts.any {a->a.id==it.account});LocalDate.parse(it.due)}
        require(s.budgets.map {it.category to it.month}.distinct().size==s.budgets.size) {"Backup contains duplicate category allocations for the same month"}
        s.budgets.forEach {require(it.amount in 0..Money.MAX && it.adjustment in -Money.MAX..Money.MAX);java.time.YearMonth.parse(it.month)}
        s.goals.forEach {require(it.target in 1..Money.MAX && it.saved in 0..Money.MAX);LocalDate.parse(it.due)}
    }
    suspend fun restore(vm:LedgerViewModel,s:Snapshot) {
        validate(s)
        vm.prefs.edit().putBoolean("autoCapture",false).putBoolean("personalMemory",false).apply()
        vm.aiConversation.discardDialogue()
        vm.db.withTransaction {
            CaptureRepository(vm.db).clear()
            val sql=vm.db.openHelper.writableDatabase
            listOf("budget_plans","balance_adjustments","ai_commit_log","merchant_aliases","entries","accounts","budgets","goals","bills","rules","categories","allocations","installments","bill_templates","schedule_history","pending_rewards").forEach {sql.execSQL("DELETE FROM $it")}
            val dao=vm.db.ledger();s.accounts.forEach {dao.put(it)};s.entries.forEach {dao.put(it)};s.budgets.forEach {dao.put(it)};s.goals.forEach {dao.put(it)};s.bills.forEach {dao.put(it)};s.rules.forEach {dao.put(it)};s.categories.forEach {dao.put(it)};s.allocations.forEach {dao.put(it)};s.installments.forEach {dao.put(it)};s.templates.forEach {dao.put(it)};s.histories.forEach {dao.put(it)};s.rewards.forEach {dao.put(it)};s.commits.forEach {vm.db.agentState().insertCommit(it)};s.adjustments.forEach {vm.db.agentState().insertAdjustment(it)};s.merchantAliases.forEach {vm.db.agentState().putMerchant(it)};Taxonomy.initialize(dao)
            s.upcomingBudgetPlans.forEach { plan ->
                vm.db.budgetPlans().put(plan.copy(state=BudgetPlanState.CONFLICT.name,version=1,conflict="Review this restored plan before funding."))
            }
        }
        val app=vm.getApplication<android.app.Application>()
        app.getSharedPreferences("settings",0).edit().remove("lastMaintenanceDate").apply()
        DailyMaintenance.run(app,vm.db)
    }
}

object Csv {
    fun cell(s:String):String { val safe=if(s.firstOrNull() in listOf('=','+','-','@','\t','\r')) "'"+s else s;return "\""+safe.replace("\"","\"\"")+"\"" }
    fun export(vm:LedgerViewModel):String = "id,date,type,amount,currency,account,destination,merchant,category,note,splits\r\n"+vm.entries.value.joinToString("\r\n") {e->listOf(e.id,e.date,e.type,Money.edit(e.amount),"IDR",vm.accounts.value.find {it.id==e.account}?.name.orEmpty(),vm.accounts.value.find {it.id==e.destination}?.name.orEmpty(),e.merchant,e.category,e.note,e.splits).joinToString(","){cell(it)}}
    fun parse(text:String):List<List<String>> {
        require(text.length<=5_000_000) {"CSV is too large (maximum 5 MB)"}
        val rows=mutableListOf<List<String>>();var row=mutableListOf<String>();val field=StringBuilder();var quoted=false;var i=0
        while(i<text.length) {val c=text[i];when { c=='"' -> if(quoted && i+1<text.length && text[i+1]=='"') {field.append('"');i++} else quoted=!quoted
            c==',' && !quoted->{row.add(field.toString());field.clear()}
            c=='\n' && !quoted->{row.add(field.toString().trimEnd('\r'));field.clear();if(row.any {it.isNotBlank()})rows.add(row);row=mutableListOf()}
            else->field.append(c)
        };i++ }
        require(!quoted) {"Unclosed quoted CSV field"}
        row.add(field.toString().trimEnd('\r'));if(row.any {it.isNotBlank()})rows.add(row)
        return rows
    }
}
object CalendarExport {
    fun insert(context:Context,bill:Bill) {
        val start=LocalDate.parse(bill.due).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent=Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,"Payment reminder").putExtra(CalendarContract.Events.DESCRIPTION,"Review this payment in arq..").putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,start+86_400_000).putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY,true)
        try {context.startActivity(intent)}catch(e:android.content.ActivityNotFoundException) {android.widget.Toast.makeText(context,"No calendar app found. Export an ICS file from Settings.",android.widget.Toast.LENGTH_LONG).show()}
    }
    fun ics(bills:List<Bill>):String {
        val stamp=java.time.Instant.now().toString().replace("-","").replace(":","").substringBefore('.').let {if(it.endsWith('Z'))it else it+"Z"}
        return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//arq.//Private Bills//EN\r\n"+bills.filter {it.status=="Active"}.joinToString("") {b->"BEGIN:VEVENT\r\nUID:${b.id}@ledger.local\r\nDTSTAMP:$stamp\r\nDTSTART;VALUE=DATE:${b.due.replace("-","")}\r\nDTEND;VALUE=DATE:${LocalDate.parse(b.due).plusDays(1).toString().replace("-","")}\r\nSUMMARY:Payment reminder\r\nDESCRIPTION:Review your upcoming payment in arq..\r\nEND:VEVENT\r\n"}+"END:VCALENDAR\r\n"
    }
}
