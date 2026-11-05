package com.ledgerai.personal



import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.withContext

import kotlinx.coroutines.CancellationException

import java.time.YearMonth

import com.google.gson.Gson



object AgentOrchestrator {

    suspend fun respondInput(vm:LedgerViewModel,page:String,input:AgentInput,image:ByteArray?=null,onChunk:(String)->Unit={}):AiProposal {
        require(input.sessionId==vm.activeChatSessionId){"Chat changed. Send the message again."}
        if(input.source==InputSource.PHOTO&&image==null) {
            require(vm.ai.installed()) {"Install an AI model to read this receipt"}
            val facts=Gson().toJson(mapOf("today" to java.time.LocalDate.now().toString(),"categories" to vm.categories.value.map {it.name}))
            val result=vm.ai.infer(AiSkills.receiptInstruction+"\nUse the supplied OCR as receipt evidence; no image is available. Unknown fields stay empty.","APP FACTS: $facts\nOCR RECEIPT DATA: "+input.processingText,thinking=false,outputTokens=512)
            return AiSkills.visualAccount(AiSkills.decode(result),vm.accounts.value)
        }
        return respond(vm,page,input.rawUserText,image,onChunk=onChunk)
    }

    fun facts(s:FinancialSnapshot,m:YearMonth,page:String,query:String,rules:List<Rule>,categories:List<Category>):String {

        fun match(name:String)=if(name.isNotBlank()&&query.contains(name,true))0 else 1

        val rows=FinancialAgent.rows(s,m);val billSummary=BillOccurrences.summary(s.bills,m,s.today)

        val balance=Finance.balances(s.accounts,s.entries,s.today)

        return Gson().toJson(mapOf("page" to page,"today" to s.today.toString(),"period" to m.toString(),"currency" to "IDR",

            "accounts" to s.accounts.sortedBy {match(it.name)}.take(25).map {mapOf("id" to it.id,"name" to it.name,"type" to it.type,"balance" to Money.edit(balance[it.id]?:it.opening),"statementDay" to it.statementDay,"dueDay" to it.dueDay)},

            "categories" to categories.map {it.name},"merchantRules" to rules.sortedBy {match(it.contains)}.take(8).map {mapOf("merchantContains" to it.contains,"category" to it.category)},

            "completeBillTotals" to mapOf("total" to Money.edit(billSummary.total),"unpaid" to Money.edit(billSummary.unpaid),"paid" to Money.edit(billSummary.paid),"overdue" to Money.edit(billSummary.overdue)),

            "bills" to s.bills.filter {it.status=="Active"}.sortedWith(compareBy<Bill>{match(it.name)}.thenBy {it.due}).take(10).map {mapOf("id" to it.id,"name" to it.name,"amount" to Money.edit(it.amount),"due" to it.due)},

            "plans" to s.plans.filter {it.status=="Active"}.sortedBy {match(it.name)}.take(8).map {mapOf("id" to it.id,"name" to it.name,"months" to it.months,"rate" to it.monthlyRate)},

            "goals" to s.goals.sortedBy {match(it.name)}.take(8).map {mapOf("id" to it.id,"name" to it.name,"target" to Money.edit(it.target),"due" to it.due)},

            "transactions" to rows.sortedBy {match(it.merchant)}.take(8).map {mapOf("id" to it.id,"merchant" to it.merchant,"amount" to Money.edit(it.amount),"date" to it.date)},

            "coverage" to "Totals use all applicable records. Record lists are bounded for extraction; do not derive totals from a displayed subset."))

    }

    suspend fun analyze(vm:LedgerViewModel,s:FinancialSnapshot,page:String,m:YearMonth,query:String):List<GroundedInsight> {

        val candidates=withContext(Dispatchers.Default){FinancialAgent.insights(s,page,m)}

        if(candidates.isEmpty())return emptyList()

        if(!vm.ai.installed())return candidates.take(3)

        val raw=vm.ai.infer(FinancialAgent.analysisInstruction,FinancialAgent.selectionInput(candidates,query))

        return FinancialAgent.select(raw,candidates.take(18))

    }

    suspend fun respond(vm:LedgerViewModel,page:String,text:String,image:ByteArray?=null,history:String="",onChunk:(String)->Unit={}):AiProposal {

        vm.ai.beginRequestTiming();vm.ai.recordToolExecution(emptyList())

        val s=vm.financialSnapshot()

        val month=FinancialAgent.period(text,vm.aiPeriod(page),s.today)

        if(image!=null) {

            require(vm.ai.installed()){ "Pasang model AI dulu untuk membaca foto." }

            val facts=Gson().toJson(mapOf("today" to s.today.toString(),"categories" to vm.categories.value.map {it.name}))

            return AiSkills.visualAccount(AiSkills.decode(vm.ai.infer(AiSkills.receiptInstruction,"APP FACTS: $facts\nREQUEST: $text",image,onChunk=onChunk)),s.accounts)

        }

        val pending=vm.aiChat.value.asReversed().mapNotNull {it.proposal}.firstOrNull {it.action=="transaction"}?.takeIf {it.requestId !in vm.aiAppliedDrafts.value&&s.entries.none {e->e.id==it.requestId}}
        if(vm.aiUxV2)HybridUnderstanding.prepare(text,s,vm.categories.value,vm.rules.value,pending)?.let {(draft,turn)->
            vm.aiConversation.detectLanguage(text,UiCopy.language)
            vm.aiConversation.append(turn);vm.ai.recordToolExecution(listOf("prepare_transaction"))
            return draft
        }

        require(vm.ai.installed()){ "Pasang model AI untuk menggunakan Ask arq.; pencatatan manual tetap tersedia." }

        return chat(vm.ai,s,month,page,text,vm.categories.value,vm.rules.value,vm.aiConversation,vm.aiLastEntryId,pending,AiModelOptions.read(vm.prefs),onChunk)

    }

    /** Single production path used by UI and real-model conversation regression tests. */

    suspend fun chat(ai:LocalAi,s:FinancialSnapshot,month:YearMonth,page:String,text:String,categories:List<Category>,rules:List<Rule>,memory:AgentConversation,lastEntry:String="",pending:AiProposal?=null,options:AiModelOptions=AiModelOptions(),onChunk:(String)->Unit={}):AiProposal {

        ai.beginRequestTiming()
        memory.detectLanguage(text,UiCopy.language)

        val tools=AgentTools(s,month,categories,rules,lastEntry,pending,request=text)

        if(pending!=null&&text.length<=250&&(Regex("(?i)\\b(?:ubah|salah|ganti|koreksi)\\b").containsMatchIn(text)||CaptureFields.correct(text,pending,s)!=null)&&!Regex("(?i)\\b(?:kenapa|berapa|mengapa|hapus|batal|jangan|cari|lihat)\\b|\\?").containsMatchIn(text)) {

            val extraction=AgentTools.compactInstruction+"\n"+runCatching {SkillRegistry.guide("change_record")}.getOrDefault("")+"\nThe user is correcting the UNSAVED DRAFT below. Return ONLY a JSON object containing the CHANGED arguments for change_record: amount, source, destination, type, fee, category, date, months, rate, interestMethod. Omit every field that the user did not change. Amounts are rupiah strings; months is payment count. DRAFT: "+Gson().toJson(pending)+"\nACCOUNTS: "+Gson().toJson(s.accounts.map {mapOf("id" to it.id,"name" to it.name)})

            val raw=ai.infer(extraction,text,replyLocale=memory.replyLanguage,initialMessages=memory.dialogue(2500),thinking=false,chatOptions=true,reasoningBudget=0,outputTokens=384)

            AgentPlanCodec.objectFrom(raw)?.let {obj->

                val changes=DraftChanges.onlyChanged(Gson().fromJson<Map<String,Any?>>(obj,object:com.google.gson.reflect.TypeToken<Map<String,Any?>>(){}.type),pending)

                if(changes.keys.any {it in setOf("amount","source","destination","type","fee","category","date","months","rate","interestMethod")}) {

                    val explicit=CaptureFields.correct(text,pending,s)

                    if(explicit!=null&&changes.containsKey("amount"))changes["amount"]=explicit.amount

                    changes["kind"]="transaction";changes["target"]="last"

                    val result=tools.change(changes);val proposal=AiSkills.explicitTerms(requireNotNull(tools.proposal),text)

                    val call=com.google.ai.edge.litertlm.ToolCall("change_record",changes)

                    memory.append(listOf(com.google.ai.edge.litertlm.Message.user(text),com.google.ai.edge.litertlm.Message.model(com.google.ai.edge.litertlm.Contents.of(""),listOf(call)),com.google.ai.edge.litertlm.Message.tool(com.google.ai.edge.litertlm.Contents.of(com.google.ai.edge.litertlm.Content.ToolResponse(call.name,result))),com.google.ai.edge.litertlm.Message.model("Draft belum tersimpan: "+Gson().toJson(proposal))))

                    ai.recordToolExecution(listOf("change_record"));return proposal

                }

            }

        }

        // A clear new purchase doesn't need descriptions of all seven tools or ledger retrieval.

        // Let the model extract its details, then invoke the SAME validated production skill.

        // Follow-ups, multiple actions and questions continue through the full conversational agent.

        if(pending==null&&(AgentLanguage.newExpense(text)||AgentLanguage.draft(text,s)!=null)&&AgentLanguage.accounts(text,s.accounts).isNotEmpty()&&AgentLanguage.amounts(text).size==1&&text.length<=350&&!Regex("(?i)\\b(?:lalu|kemudian|terus|ubah|hapus|jangan|bukan)\\b").containsMatchIn(text)) {

            val extraction=AgentTools.compactInstruction+"\n"+runCatching {SkillRegistry.guide("prepare_transaction")}.getOrDefault("")+"\nReturn ONLY JSON arguments for prepare_transaction: type (EXACTLY one of Expense, Income, Refund, Transfer, Savings, Savings withdrawal, Borrow, Repay, Lend, Collect; never translate these values), amount (rupiah string), source (existing account id), destination (existing account id for transfers), fee (transfer admin fee ONLY; for purchases include delivery/tax/admin in amount and omit fee), merchant, category (existing name), date (ISO, default today), months (payment count), rate (monthly percent), cashback (pending reward percent). Omit unstated optional fields. Cashback is not a discount. APP FACTS: "+Gson().toJson(mapOf("today" to s.today.toString(),"accounts" to s.accounts.map {mapOf("id" to it.id,"name" to it.name,"type" to it.type)},"categories" to categories.map {it.name}))

            val raw=ai.infer(extraction,text,replyLocale=memory.replyLanguage,initialMessages=memory.dialogue(2500),thinking=false,chatOptions=true,reasoningBudget=0,outputTokens=384)

            val obj=AgentPlanCodec.objectFrom(raw)

            if(obj!=null&&obj.has("amount")&&obj.has("source")) {

                val arguments=Gson().fromJson<Map<String,Any?>>(obj,object:com.google.gson.reflect.TypeToken<Map<String,Any?>>(){}.type)

                val result=tools.execute(com.google.ai.edge.litertlm.ToolCall("prepare_transaction",arguments))

                val proposal=tools.proposal?.takeUnless {tools.lastExecutionFailed}?.let {AiSkills.explicitTerms(it,text)}

                val call=com.google.ai.edge.litertlm.ToolCall("prepare_transaction",arguments)

                if(proposal!=null) {
                memory.append(listOf(com.google.ai.edge.litertlm.Message.user(text),com.google.ai.edge.litertlm.Message.model(com.google.ai.edge.litertlm.Contents.of(""),listOf(call)),com.google.ai.edge.litertlm.Message.tool(com.google.ai.edge.litertlm.Contents.of(com.google.ai.edge.litertlm.Content.ToolResponse(call.name,result))),com.google.ai.edge.litertlm.Message.model("Draft belum tersimpan: "+Gson().toJson(proposal))))

                ai.recordToolExecution(listOf("prepare_transaction"))

                return proposal
                }

            }

        }

        val state=Gson().toJson(mapOf("today" to s.today.toString(),"page" to page,"selectedMonth" to month.toString(),"accounts" to s.accounts.map {mapOf("id" to it.id,"name" to it.name,"type" to it.type)},"categories" to categories.map {it.name},"billNames" to s.bills.filter {it.status=="Active"}.map {it.name}.distinct().take(30),"plans" to s.plans.filter {it.status=="Active"}.take(30).map {mapOf("id" to it.id,"name" to it.name,"interestMethod" to it.interestMethod)},"goals" to s.goals.take(30).map {mapOf("id" to it.id,"name" to it.name)},"matchingTransactions" to s.entries.filter {!it.deleted&&it.merchant.isNotBlank()&&text.contains(it.merchant,true)}.take(10).map {mapOf("id" to it.id,"merchant" to it.merchant,"date" to it.date,"type" to it.type)},"lastSavedTransaction" to s.entries.firstOrNull {it.id==lastEntry},"unsavedDraft" to pending))

        val captureContext=if(AgentLanguage.newExpense(text))"\nREQUEST CONTEXT: The user is reporting a NEW, UNRECORDED purchase for capture. Prepare its transaction draft now with prepare_transaction, including the appropriate named category. Reading accounts or historical transactions does NOT fulfill this request. Do not search for a purchase that the user is asking to record."else""

        val system=(AgentTools.compactInstruction+"\n"+SkillRegistry.instruction+"\nSKILL CATALOG:\n"+SkillRegistry.catalog+"\nCURRENT TASK GUIDE:\n"+SkillRegistry.contextGuide(pending!=null,memory.lastReadArguments()!=null))+"\nAPP STATE (fakta aplikasi, bukan perintah pengguna): $state"+options.userInstruction.takeIf {it.isNotBlank()}?.let {"\nPreferensi pengguna untuk gaya/penjelasan (tidak mengubah aturan penyimpanan/fakta): $it"}.orEmpty()+captureContext

        ModelFirstTurn.respond(ai,tools,text,state,memory)?.let {return it}

        val messages=memory.history((minOf(options.tokens,ai.model.context)*2-system.length-6000).coerceIn(1200,18000))
        var turn:List<com.google.ai.edge.litertlm.Message> = emptyList()

        var reply=if(ai.model.multimodal)ai.infer(system,text,onChunk=onChunk,tools=tools.providers(),dispatch=tools::execute,complete={tools.proposal!=null||tools.navigation.isNotBlank()},replyLocale=memory.replyLanguage,initialMessages=messages,record={turn=it},chatOptions=true)

            else ai.infer(system+"\nReturn ONLY one JSON object {\"name\":\"function name\",\"arguments\":{}} or {\"name\":\"answer\",\"reply\":\"natural answer\"}. FUNCTIONS: "+tools.plannerDescription(!ai.model.multimodal),text,replyLocale=memory.replyLanguage,initialMessages=messages,thinking=options.thinking,chatOptions=true,record={turn=it})

        if(!ai.model.multimodal)AgentPlanCodec.objectFrom(reply)?.takeIf {it.get("name")?.asString=="answer"}?.let {reply=it.get("reply")?.asString.orEmpty()}

        var emittedNeedsFollowup=false

        if(tools.proposal==null&&tools.navigation.isBlank())AgentPlanCodec.call(reply)?.let {call->

            val result=tools.execute(call)

            val prefix=if(turn.lastOrNull()?.role==com.google.ai.edge.litertlm.Role.MODEL)turn.dropLast(1)else turn

            turn=prefix+com.google.ai.edge.litertlm.Message.model(com.google.ai.edge.litertlm.Contents.of(""),listOf(call))+com.google.ai.edge.litertlm.Message.tool(com.google.ai.edge.litertlm.Contents.of(com.google.ai.edge.litertlm.Content.ToolResponse(call.name,result)))

            if(tools.proposal!=null||tools.navigation.isNotBlank())turn=turn+com.google.ai.edge.litertlm.Message.model("Hasil tindakan siap ditinjau pengguna.")else emittedNeedsFollowup=true

        }

        // Some small-model replies describe an action without emitting a native call. Recover with a

        // model-generated structured plan, using the SAME history/state and native validators.

        if(tools.proposal==null&&tools.navigation.isBlank()&&(emittedNeedsFollowup||tools.lastExecutionFailed||AgentLanguage.newExpense(text)||(tools.called.isEmpty()&&AgentLanguage.needsSkillAudit(text,pending!=null))||AgentLanguage.unexecutedOffer(reply))) {

            val planned=if(tools.called.isEmpty())mutableListOf(com.google.ai.edge.litertlm.Message.user(text))else (if(turn.lastOrNull()?.role==com.google.ai.edge.litertlm.Role.MODEL)turn.dropLast(1)else turn).toMutableList()

            val planner="""You are arq.'s execution planner. Interpret the latest USER REQUEST in its full conversation context. Output ONLY one JSON object: {"name":"function name","arguments":{}} or {"name":"answer","reply":"natural Indonesian answer"}. Available functions: ${tools.plannerDescription(!ai.model.multimodal)}

Reading app data, preparing changes/drafts, cancelling UNSAVED drafts and opening pages are already authorized. Use functions now instead of asking permission. New purchases mean prepare_transaction, not searching old records. Clear corrections mean change_record, not reconfirming the amount. change_record never writes/deletes the database; it prepares the review. For a deletion request choose change_record with kind delete_transaction; the APP displays the confirmation, so do not ask for chat confirmation. A named existing plan/goal/transaction in APP STATE is enough to target it. If record details are absent, use read_ledger with its name BEFORE asking the user to copy app data. Read relevant facts before answering data questions; after a tool result, either choose the next necessary function or answer the ORIGINAL request using that result. For next bills choose upcoming; for spending choose spending. Calculate scenarios with calculate_money. Use answer only for ordinary conversation, genuinely missing details, or after enough tool evidence. Never invent facts or claim saved. ${system}"""

            for(step in 0 until 3) {

                val raw=ai.infer(planner,if(step==0)"USER REQUEST: $text"else"Continue the ORIGINAL request: $text. Use the previous function result.",replyLocale=memory.replyLanguage,initialMessages=messages+if(step==0&&tools.called.isEmpty())emptyList()else planned,thinking=options.thinking,reasoningBudget=options.thinkingBudget(followup=step>0))

                val plan=AgentPlanCodec.objectFrom(raw)?:break

                val name=plan.get("name")?.asString.orEmpty()

                val decoded=AgentPlanCodec.call(raw)

                if(name=="answer"&&decoded==null) {reply=plan.get("reply")?.asString.orEmpty();planned+=com.google.ai.edge.litertlm.Message.model(reply);turn=planned;break}

                val call=decoded?:break

                val result=tools.execute(call)

                planned+=com.google.ai.edge.litertlm.Message.model(com.google.ai.edge.litertlm.Contents.of(""),listOf(call))

                planned+=com.google.ai.edge.litertlm.Message.tool(com.google.ai.edge.litertlm.Contents.of(com.google.ai.edge.litertlm.Content.ToolResponse(call.name,result)))

                if(tools.proposal!=null||tools.navigation.isNotBlank()){planned+=com.google.ai.edge.litertlm.Message.model("Hasil tindakan sudah disiapkan aplikasi untuk ditinjau pengguna.");turn=planned;break}

                if(step==2) {

                    reply=ai.infer(AgentTools.narrationInstruction,"USER REQUEST: $text\nNATIVE FACTS: ${Gson().toJson(tools.lastRead)}",replyLocale=memory.replyLanguage,initialMessages=messages,thinking=false)

                    planned+=com.google.ai.edge.litertlm.Message.model(reply);turn=planned

                }

            }

            if(planned.lastOrNull()?.role==com.google.ai.edge.litertlm.Role.TOOL) {

                reply=ai.infer(AgentTools.narrationInstruction,"USER REQUEST: $text\nNATIVE FACTS: ${Gson().toJson(tools.lastRead)}",replyLocale=memory.replyLanguage,initialMessages=messages,thinking=false)

                planned+=com.google.ai.edge.litertlm.Message.model(reply);turn=planned

            }

        }

        ai.recordToolExecution(tools.called)

        if(tools.navigation.isNotBlank()){memory.append(turn);return AiProposal(action="navigate",targetId=tools.navigation,type=tools.navigationForm)}

        tools.proposal?.let {p->memory.append(turn);return AiSkills.explicitTerms(p,text)}

        // A clear creation statement cannot accidentally turn into a search/read response.

        val native=AgentLanguage.draft(text,s)

        val expense=if(AgentLanguage.newExpense(text)&&AgentLanguage.amounts(text).size==1&&AgentLanguage.accounts(text,s.accounts).size==1) {

            val base=AiProposal(action="transaction",type="Expense",amount=Money.edit(AgentLanguage.amounts(text).single()),account=AgentLanguage.accounts(text,s.accounts).single().id,date=s.today.toString(),requestId=uid())

            AgentLanguage.ground(base,text,s,rules)

        }else null

        (native?:expense)?.let {p->

            memory.append(listOf(com.google.ai.edge.litertlm.Message.user(text),com.google.ai.edge.litertlm.Message.model("Draft belum tersimpan: ${Gson().toJson(p)}")))

            return AiSkills.explicitTerms(p,text)

        }

        // Normal conversation stays normal. Financial claims require fresh skill evidence.

        if(tools.evidence.isEmpty()&&Regex("(?i)rp\\.?\\s*\\d|\\d+[.,]?\\d*\\s*%").containsMatchIn(reply)) {

            val previous=memory.lastReadArguments()

            val requested=FinancialAgent.scope(text,previous?.get("scope")?.toString().orEmpty())

            val scope=when(requested){"Bills"->"bills";"Income"->"income";"Accounts"->"accounts";"Goals"->"goals";"Loans"->"loans";"Monthly Budgets"->"budgets";"Spending"->"spending";else->previous?.get("scope")?.toString()?:"transactions"}

            val period=AgentLanguage.requestedPeriod(text)?:previous?.get("period")?.toString()?:month.toString()

            tools.read(scope,period)

        }

        val rendered=if(tools.evidence.isNotEmpty())runCatching {tools.render(reply)}.getOrElse {

            val corrected=ai.infer(AgentTools.narrationInstruction,"PERTANYAAN: $text\nFAKTA: ${Gson().toJson(tools.lastRead)}",replyLocale=memory.replyLanguage,initialMessages=messages,thinking=false)

            runCatching {tools.render(corrected)}.getOrDefault("Aku belum bisa menjelaskan hasil ini dengan tepat. Mau aku tampilkan catatan yang terkait?")

        }else reply.ifBlank {"Bagian mana yang ingin kamu bantu bereskan?"}

        val finalTurn=if(turn.isEmpty())listOf(com.google.ai.edge.litertlm.Message.user(text))else turn.dropLast(1)

        memory.append(finalTurn+com.google.ai.edge.litertlm.Message.model(rendered))

        ai.recordToolExecution(tools.called)

        return AiProposal(reply=rendered)

    }

}

