package com.ledgerai.personal

/** A model may echo defaults. Unchanged draft fields are not edit operations. */
object DraftChanges {
    fun kind(p:AiProposal)=when(p.action){"transaction","transaction_edit"->"transaction";"bill_edit"->"bill";"loan_edit"->"loan";else->null}
    /** Select the latest review, never an older transaction hidden behind a newer/committed task. */
    fun pending(messages:List<AiChatMessage>,applied:Set<String>,entries:List<Entry>):AiProposal? = messages.asReversed()
        .mapNotNull {it.proposal}.firstOrNull {it.requestId.isNotBlank()}?.takeIf {
            kind(it)!=null&&it.requestId !in applied&&(it.action!="transaction"||entries.none {e->e.id==it.requestId})
        }
    /** Merge only requested slots. Saved-record revisions receive a fresh review ID at the tool. */
    fun editSlots(p:AiProposal):Map<String,Any?> {
        val slots=mapOf("amount" to p.amount,"source" to p.account,"destination" to p.destination,"type" to p.type,
            "fee" to p.fee,"merchant" to p.merchant,"category" to p.category,"date" to p.date,"effectiveFrom" to p.effectiveFrom,
            "months" to p.months.takeIf {it>0},"rate" to p.rate,"interestMethod" to p.interestMethod)
        val legacy=when(p.action){
            "bill_edit"->setOf("amount","source","category","effectiveFrom")+if(p.date.isNotBlank()&&p.date!=p.effectiveFrom)setOf("date")else emptySet()
            "loan_edit"->setOf("amount","source","months","rate","date","effectiveFrom")+if(p.rate.isNotBlank())setOf("interestMethod")else emptySet()
            else->slots.keys
        }
        val supplied=p.changedFields?.toSet()?:legacy
        return slots.filter {(key,value)->key in supplied&&value!=null&&value.toString().isNotBlank()}
    }
    fun decode(raw:String,p:AiProposal,request:String="",resolveAccount:(String)->String?={null}):MutableMap<String,Any?> {
        val obj=AgentPlanCodec.objectFrom(raw)?:return mutableMapOf()
        val wrapped=obj.has("name")||obj.has("function")||obj.has("tool_name")||obj.has("tool")||obj.has("function_name")
        val call=if(wrapped)AgentPlanCodec.call(raw)else AgentPlanCodec.call(com.google.gson.Gson().toJson(mapOf("name" to "change_record","arguments" to obj)))
        val args=call?.takeIf {it.name=="change_record"}?.arguments.orEmpty().toMutableMap()
        listOf("source","destination").forEach {key->args[key]?.toString()?.let(resolveAccount)?.let {args[key]=it}}
        val changes=onlyChanged(args,p)
        // A repeated effective date is not evidence of a requested bill due-date change.
        if(request.isNotBlank()&&p.action=="bill_edit"&&p.date.isBlank()&&p.effectiveFrom.isNotBlank()&&changes["date"]==p.effectiveFrom&&
            ExplicitFinancialTerms.literalDate(request)==null&&!Regex("(?i)jatuh\\s+tempo|\\b(?:tanggal|tgl|due|reschedule|geser|undur|maju)\\b").containsMatchIn(request))changes.remove("date")
        return changes
    }
    fun onlyChanged(args:Map<String,Any?>,p:AiProposal):MutableMap<String,Any?> {
        val previous=mapOf("amount" to p.amount,"source" to p.account,"destination" to p.destination,"type" to p.type,
            "merchant" to p.merchant,"fee" to p.fee,"category" to p.category,"date" to p.date,"effectiveFrom" to p.effectiveFrom,"months" to p.months.toString(),"rate" to p.rate,"interestMethod" to p.interestMethod)
        return args.filter { (key,value)->
            if(key !in previous||value==null||value.toString().isBlank())false
            else {
                val old=previous.getValue(key);val next=value.toString()
                val equal=when(key) {
                    "amount","fee"->runCatching {Money.parse(next)==Money.parse(old)}.getOrDefault(next==old)
                    "months","rate"->runCatching {next.toBigDecimal().compareTo(old.toBigDecimal())==0}.getOrDefault(next==old)
                    else->next==old
                }
                !equal
            }
        }.toMutableMap()
    }
}

