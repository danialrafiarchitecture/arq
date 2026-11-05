package com.ledgerai.personal

import com.google.ai.edge.litertlm.*

object HybridUnderstanding {
    fun prepare(text:String,s:FinancialSnapshot,categories:List<Category>,rules:List<Rule>,pending:AiProposal?):Pair<AiProposal,List<com.google.ai.edge.litertlm.Message>>? {
        if(pending!=null||Regex("(?i)tagihan|bill|lunas|settle|bunga|cicil|cashback|jangan|don't|\\?").containsMatchIn(text))return null
        val names=AgentLanguage.accounts(text,s.accounts)
        if(names.any {a->names.any {b->a.id!=b.id&&Taxonomy.normalized(a.name).contains(Taxonomy.normalized(b.name))}})return null
        val normalized=text.replace(Regex("(?i)^\\s*top[ -]?up\\s+"),"transfer ke ")
        val fee=ExplicitFinancialTerms.transferFee(text)
        val clean=if(fee!=null)normalized.replace(Regex("(?i)\\b(?:biaya\\s+admin|admin|transfer\\s+fee)\\s*(?:rp[.]?\\s*)?\\d[\\d.,]*(?:\\s*(?:rb|ribu|k|jt|juta))?"),"")else normalized
        if(Regex("(?i)\\btransfer\\b").containsMatchIn(AgentLanguage.normalize(clean))&&!Regex("(?i)\\b(?:dari|from|ke|to)\\b").containsMatchIn(clean))return null
        val pair=FastCapture.prepare(clean,s,categories,rules)?:return null
        val prepared=AiSkills.explicitTerms(pair.first,text)
        if(prepared.type=="Expense"&&prepared.category in setOf("","Other","Other Expense"))return null
        ProposalCompatibilityAdapter.adapt(prepared)
        val tools=AgentTools(s,java.time.YearMonth.from(s.today),categories,rules)
        val call=ToolCall("prepare_transaction",mapOf("type" to prepared.type,"amount" to prepared.amount,"source" to prepared.account,"destination" to prepared.destination,"merchant" to prepared.merchant,"category" to prepared.category,"date" to prepared.date,"fee" to prepared.fee))
        val result=tools.execute(call)
        if(tools.lastExecutionFailed)return null
        return requireNotNull(tools.proposal) to listOf(Message.user(text),Message.model(Contents.of(""),listOf(call)),Message.tool(Contents.of(Content.ToolResponse(call.name,result))),Message.model("Draft ready for review; not saved."))
    }
}
