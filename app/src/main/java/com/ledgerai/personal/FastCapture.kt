package com.ledgerai.personal

import com.google.ai.edge.litertlm.*

/** A conservative structured-input shortcut, not an LLM or a claim of model training. */
object FastCapture {
    fun prepare(text:String,s:FinancialSnapshot,categories:List<Category>,rules:List<Rule>,pending:AiProposal?=null):Pair<AiProposal,List<Message>>? {
        if(pending!=null||text.length>220)return null
        val t=AgentLanguage.normalize(text).trim()
        // A shortcut must never reinterpret a question, correction, negation, two actions or
        // financing as a plain purchase. The conversational model handles those requests.
        if(Regex("(?i)[?;\\n]|\\b(?:cari|cek|lihat|tampilkan|kenapa|berapa|how|why|find|show|check|jangan|tidak|gak|nggak|ga|bukan|ubah|ganti|tadi|yang|kalau|jika|and|dan|lalu|kemudian|cicil|cicilan|bunga|cashback|diskon|refund|pinjam|hutang|utang|kembalikan|besok|minggu|bulan|jangan|not|don't|instead|tomorrow|interest|installment|discount|cashback|also)\\b").containsMatchIn(t))return null
        val amounts=AgentLanguage.amounts(t)
        if(amounts.size!=1)return null
        val named=AgentLanguage.accounts(t,s.accounts)
        if(named.map {Taxonomy.normalized(it.name)}.distinct().size!=named.size)return null
        var p=AgentLanguage.draft(t,s)
        if(p==null) {
            if(!AgentLanguage.newExpense(t)||named.size!=1||named.single().type=="Credit")return null
            val number=Regex("(?i)(?<![a-z0-9])\\d[\\d.,]*(?:\\s*(?:k|rb|ribu|jt|juta))?(?![a-z0-9])").find(t)?:return null
            val prefix=t.substring(0,number.range.first).trim().trimEnd(',')
            val merchant=prefix.replace(Regex("(?i)^(?:(?:kemarin|yesterday|today|hari ini)\\s+)?(?:(?:aku|saya|gw|gue|I|we)\\s+)?(?:(?:baru|just)\\s+)?(?:beli|belanja|makan|jajan|bought|buy|purchased|spent|paid for|catat pengeluaran)\\s+(?:(?:makan|minum|food|coffee)\\s+)?(?:(?:di|at)\\s+)?"),"").trim()
            if(merchant.isBlank()||merchant.length>90||Regex("(?i)\\bpakai|using|pake\\b").containsMatchIn(merchant))return null
            val category=Taxonomy.canonical(Finance.category(t,rules))
            p=AgentLanguage.ground(AiProposal(action="transaction",type="Expense",amount=Money.edit(amounts.single()),account=named.single().id,merchant=merchant,category=category,date=s.today.toString()),t,s,rules)
            p=p.copy(merchant=merchant) // Exact text span, including previously unseen merchants.
        }
        if(p.type=="Transfer"&&named.size!=2)return null
        val category=categories.firstOrNull {Taxonomy.normalized(it.name)==Taxonomy.normalized(p.category)}?.name
            ?:categories.firstOrNull {Taxonomy.canonical(it.name)==Taxonomy.canonical(p.category)}?.name
            ?:return null
        val args=mapOf("type" to p.type,"amount" to p.amount,"source" to p.account,"destination" to p.destination,"merchant" to p.merchant,"category" to category,"date" to p.date,"fee" to p.fee)
        val tools=AgentTools(s,java.time.YearMonth.from(s.today),categories,rules,request=if(p.type=="Expense")""else text)
        val call=ToolCall("prepare_transaction",args)
        val result=tools.execute(call)
        val prepared=tools.proposal?:return null
        val history=listOf(Message.user(text),Message.model(Contents.of(""),listOf(call)),Message.tool(Contents.of(Content.ToolResponse(call.name,result))),Message.model("Draft disiapkan untuk ditinjau, belum tersimpan."))
        return prepared to history
    }
}
