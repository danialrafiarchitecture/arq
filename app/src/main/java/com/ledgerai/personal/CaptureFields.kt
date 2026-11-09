package com.ledgerai.personal

/** Conservative field recovery. Unknown merchants stay literal; no account is invented. */
object CaptureFields {
    fun merchant(text:String):String? {
        val t=AgentLanguage.normalize(text).trim()
        if(!AgentLanguage.newExpense(t))return null
        val number=Regex("(?i)(?<![a-z0-9])\\d[\\d.,]*(?:\\s*(?:k|rb|ribu|jt|juta))?").find(t)?:return null
        val name=t.substring(0,number.range.first)
            .replace(Regex("(?i)^(?:(?:kemarin|tadi|barusan|today|yesterday|hari ini)\\s+)?(?:(?:aku|saya|gw|gue|sy|I|we)\\s+)?(?:(?:baru|just)\\s+)?(?:beli|belanja|minum|makan|jajan|spent|bought|buy|purchased|paid for|catat pengeluaran)\\s+(?:(?:makan|minum)\\s+)?(?:(?:di|at)\\s+)?"),"")
            .trim().trimEnd(',','.')
            .replace(Regex("(?i)\\s+(?:costs?|total(?:nya)?|habis)(?:\\s+(?:IDR|Rp\\.?))?$|\\s+(?:IDR|Rp\\.?)$"),"").trim().trimEnd(',',';').trim()
        return name.takeIf {it.isNotBlank()&&it.length<=90&&!Regex("(?i)\\b(?:pakai|using|atau|dan|lalu|kemudian)\\b").containsMatchIn(it)}
    }
    fun category(text:String,merchant:String,fallback:String,rules:List<Rule>):String {
        rules.firstOrNull {it.contains.isNotBlank()&&merchant.contains(it.contains,true)}?.let {return Taxonomy.canonical(it.category)}
        val food=Regex("(?i)\\b(?:makan|minum|donu?t|martabak|kopi|coffee|restoran|restaurant|kfc|jco|mcd|esteh|bakso|nasi|roti|bakery)\\b").containsMatchIn(text)
        return if(food)"Food & Dining" else Taxonomy.canonical(fallback.ifBlank {Finance.category(text,rules)})
    }
    fun correct(text:String,p:AiProposal?,s:FinancialSnapshot):AiProposal? {
        if(p==null||p.action!="transaction"||p.requestId.isBlank())return null
        val t=AgentLanguage.normalize(text).trim()
        // A narrowly expressed amount correction changes only that field. Multiple numbers,
        // new actions, questions, dates and percentages continue through conversational tools.
        if(Regex("(?i)^(?:(?:ya|iya|betul|jumlahnya|nominalnya|jadi|ubah jadi|ganti jadi|yang tadi)\\s+)?(?:rp\\.?\\s*)?\\d[\\d.,]*(?:\\s*(?:rb|ribu|k|jt|juta))?[.!]?$").matches(t)) {
            val amount=AgentLanguage.amounts(t).singleOrNull()?:return null
            return p.copy(amount=Money.edit(amount),reply="")
        }
        val named=AgentLanguage.accounts(t,s.accounts).singleOrNull()?:return null
        if(Regex("(?i)^(?:pakai|pindah ke|ganti akun(?: ke)?|ubah akun(?: ke)?|bukan,? pakai)\\s+.+[.!]?$").matches(t))
            return p.copy(account=named.id,reply="")
        return null
    }
}

