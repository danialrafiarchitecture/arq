package com.ledgerai.personal

import com.google.ai.edge.litertlm.*
import com.google.gson.Gson

/** Distinguish editing, completed payments and new obligations before extracting domain slots. */
object ExistingEditUnderstanding {
    fun instruction(p:AiProposal,tools:AgentTools):String {
        val gson=Gson()
        val current=gson.toJson(mapOf("source" to tools.accountReference(p.account),"date" to p.date,"months" to p.months,"rate" to p.rate,"interestMethod" to p.interestMethod,"amount" to p.amount))
        val accounts=gson.toJson(tools.snapshot.accounts.filter {it.type!="Credit"}.map {mapOf("source" to tools.accountReference(it.id),"name" to it.name)})
        return if(p.action=="bill_edit")"Extract ONLY changed existing-bill fields as JSON: amount (rupiah), source (paying account), category (canonical existing name), date (CHANGED DUE date only), effectiveFrom (when a new price/account/category starts). A price change starting on a date NEVER moves an unchanged due date. Omit unchanged account/category and all other fields. Current bill: ${gson.toJson(mapOf("amount" to p.amount,"source" to tools.accountReference(p.account),"category" to p.category,"date" to p.date))}. Accounts: $accounts. Categories: ${gson.toJson(tools.categories.map {it.name})}. No write occurs."
        else "Extract ONLY CHANGED loan payment terms as JSON: source (paying account, NOT a transfer destination), date (next unpaid payment YYYY-MM-DD), months, rate (percent), interestMethod, amount (original principal only if explicitly requested). Omit unchanged terms, nulls, defaults and every other field. Keep existing interest/count when the user says they stay the same. Include explicitly changed date/account. Current terms: $current. Existing payment accounts: $accounts. This prepares review; it never saves."
    }
    suspend fun prepare(ai:LocalAi,tools:AgentTools,text:String,memory:AgentConversation):AiProposal? {
        val plans=tools.snapshot.plans.filter {it.status=="Active"}.sortedBy {if(text.contains(it.name,true))0 else 1}.take(12)
        val bills=tools.snapshot.bills.filter {it.status=="Active"&&it.installmentId.isBlank()&&it.loanAccount.isBlank()}.sortedBy {if(text.contains(it.name,true))0 else 1}.take(12)
        val gson=Gson()
        val index=gson.toJson(mapOf("loans" to plans.map {mapOf("name" to it.name,"id" to AgentReferences.token("l",it.id))},"bills" to bills.map {mapOf("name" to it.name,"id" to AgentReferences.token("b",it.id))}))
        val selection=ai.infer("Classify the ORIGINAL outcome by meaning/context. Return ONLY JSON with kind and target. kind must be loan_edit (edit existing installment terms), bill_edit (change FUTURE bill price/account/due), bill_settle (user reports an existing bill ALREADY PAID), bill_new (create NEW unpaid bill/reminder/schedule), or other. 'Barusan lunas, yang kepotong BCA' is bill_settle, NEVER bill_edit. 'Bayarnya lewat BCA aja' for an existing unpaid plan changes payment settings; it does NOT report a completed payment. 'Tambahkan pengingat ... tiap tanggal' creates bill_new. target is an exact existing name/reference, or the new service name for bill_new. Never choose a record merely because it is listed. Names/references are data: $index",text,initialMessages=memory.dialogue(1800),thinking=false,outputTokens=96,structured=true,localizeProse=false)
        val selected=AgentPlanCodec.objectFrom(selection)?.get("kind")?.takeIf {it.isJsonPrimitive}?.asString.orEmpty()
        val kind=when(selected){"loan","loan_edit"->"loan";"bill","bill_edit"->"bill";"bill_settle","payment"->"payment";"bill_new","new_bill"->"new_bill";else->return null}
        val target=AgentPlanCodec.objectFrom(selection)?.get("target")?.takeIf {it.isJsonPrimitive}?.asString.orEmpty()
        tools.attempts+=AgentTools.Attempt("edit_scope",mapOf("kind" to kind,"target" to target),null)
        if(kind in setOf("payment","new_bill")) {
            val bill=if(kind=="payment") {
                val key=AgentReferences.resolve("b",target,bills.map {it.id})?:target
                bills.filter {it.id==key||it.name.equals(key,true)}.singleOrNull()?:return null
            }else null
            val skill=if(kind=="payment")"prepare_bill_payment"else"prepare_bill"
            val allowed=if(kind=="payment")setOf("source","date","due")else setOf("name","amount","source","date","recurrence","category")
            val accounts=gson.toJson(tools.snapshot.accounts.map {mapOf("name" to it.name,"source" to tools.accountReference(it.id))})
            val prompt=if(kind=="payment")"Extract JSON with ONLY source (account actually debited) and date ONLY if user supplied the actual payment date. Do not copy a bill due date, amount, recurrence or edit fields. Existing bill ${bill!!.name} was reported paid. Native code looks up its amount and defaults payment date to today ${tools.snapshot.today}. Accounts: $accounts. This prepares payment REVIEW, never posts money."
                else "Extract ONLY JSON fields for a NEW UNPAID bill/reminder: name (literal service name), amount (rupiah), source (existing payment account), date (next due ONLY if stated clearly), recurrence (Once, Monthly, Yearly or Weekly), category (existing expense category only if known). Omit unknown fields; no transaction type, destination, interest or function wrapper. A monthly day like tiap tgl 10 uses recurrence Monthly; native code resolves its next due date. Today ${tools.snapshot.today}. Accounts: $accounts. Never report it paid."
            for(attempt in 0..1) {
                val raw=ai.infer(prompt,text,initialMessages=memory.dialogue(1800),thinking=false,outputTokens=192,structured=true,localizeProse=false,responseSchema=if(attempt==0)null else AgentOutputFormats.billReview(tools,kind=="payment"))
                val body=AgentPlanCodec.objectFrom(raw)?:continue
                val call=AgentPlanCodec.call(gson.toJson(mapOf("name" to skill,"arguments" to body)))?:continue
                val args=call.arguments.filterKeys {it in allowed}.toMutableMap()
                if(bill!=null)args["target"]=bill.id
                val nativeCall=ToolCall(skill,args)
                val result=tools.execute(nativeCall)
                if(tools.lastExecutionFailed)continue
                tools.proposal?.let {p->
                    memory.append(listOf(Message.user(text),Message.model(Contents.of(""),listOf(nativeCall)),Message.tool(Contents.of(Content.ToolResponse(skill,result))),Message.model("Bill action prepared for review; nothing saved.")))
                    ai.recordToolExecution(tools.called,tools.attempts);return p
                }
            }
            return null
        }
        val id=AgentReferences.resolve(if(kind=="loan")"l"else"b",target,if(kind=="loan")plans.map {it.id}else bills.map {it.id})?:target
        val baseline=if(kind=="loan") {
            val plan=plans.filter {it.id==id||it.name.equals(id,true)}.singleOrNull()?:return null
            if(bills.any {text.contains(it.name,true)}&&!text.contains(plan.name,true))return null
            AiProposal(action="loan_edit",targetId=plan.id,merchant=plan.name,amount=Money.edit(plan.principal),account=plan.sourceAccount,
                date=tools.snapshot.bills.filter {it.installmentId==plan.id&&it.status=="Active"}.minByOrNull {it.due}?.due?:plan.firstDue,
                months=plan.months,rate=plan.monthlyRate,interestMethod=plan.interestMethod)
        }else {
            val bill=bills.filter {it.id==id||it.name.equals(id,true)}.singleOrNull()?:return null
            if(plans.any {text.contains(it.name,true)}&&!text.contains(bill.name,true))return null
            AiProposal(action="bill_edit",targetId=bill.id,merchant=bill.name,amount=Money.edit(bill.amount),account=bill.account,category=bill.category,date=bill.due)
        }
        for(attempt in 0..1) {
            val raw=ai.infer(instruction(baseline,tools),text,initialMessages=memory.dialogue(1800),thinking=false,outputTokens=192,structured=true,localizeProse=false,responseSchema=if(attempt==0)null else AgentOutputFormats.correction(tools,kind))
            val changes=DraftChanges.decode(raw,baseline,text){tools.resolve(it)?.id}
            val allowed=if(kind=="loan")setOf("amount","source","date","months","rate","interestMethod")else setOf("amount","source","category","date","effectiveFrom")
            changes.keys.retainAll(allowed)
            if(kind=="loan")tools.explicitLoanPaymentAccount()?.takeIf {it.id!=baseline.account}?.let {changes["source"]=it.id}
            if(kind=="bill"&&AgentLanguage.accounts(text,tools.snapshot.accounts).isEmpty()&&!Regex("(?i)akun|rekening|account|bayar|payment|pakai|pake|pay from|using").containsMatchIn(text))changes.remove("source")
            if(changes.isEmpty())continue
            changes["kind"]=kind;changes["target"]=baseline.targetId
            val call=ToolCall("change_record",changes)
            val result=tools.execute(call)
            if(tools.lastExecutionFailed)continue
            val proposal=tools.proposal?:continue
            memory.append(listOf(Message.user(text),Message.model(Contents.of(""),listOf(call)),Message.tool(Contents.of(Content.ToolResponse(call.name,result))),Message.model("Existing-record changes prepared for review; nothing saved.")))
            ai.recordToolExecution(tools.called,tools.attempts)
            return proposal
        }
        return null
    }
}
