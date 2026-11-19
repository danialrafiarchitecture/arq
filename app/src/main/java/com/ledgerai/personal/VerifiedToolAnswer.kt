package com.ledgerai.personal

/** Factual rendering after an AI-selected native read/calculation when prose fails validation. */
object VerifiedToolAnswer {
    fun render(facts:Map<String,Any>,language:String):String? {
        val id=language!="en"
        fun say(a:String,b:String)=if(id)a else b
        fun text(key:String)=facts[key]?.toString().orEmpty()
        @Suppress("UNCHECKED_CAST")
        fun rows(key:String)=(facts[key] as? List<*>)?.mapNotNull {it as? Map<String,Any>}.orEmpty()
        if(facts.containsKey("expression")&&facts.containsKey("result"))return say("Hasil perhitungan skenario: ${text("result")}.","Scenario calculation result: ${text("result")}.")
        return when(text("scope")) {
            "bills"->{
                val next=facts["next_unpaid"] as? Map<*,*>
                val records=rows("records")
                val record=if(records.size==1)records.single()else next
                if (text("status") == FinancialCoverage.INCOMPLETE.name) {
                    val known = text("unpaid").takeIf { it.isNotBlank() }?.let { say(" Tercatat sementara: $it."," Recorded so far: $it.") }.orEmpty()
                    return say("Jadwal atau sumber tagihan belum lengkap untuk ${text("period")}; total belum terverifikasi.","Bill sources or schedules are incomplete for ${text("period")}; the total is unverified.") + known
                }
                if(record!=null)say("${record["name"]}: ${record["amount"]}, jatuh tempo ${record["due"]}.","${record["name"]}: ${record["amount"]}, due ${record["due"]}.")
                else if(facts.containsKey("unpaid"))say("Tagihan belum dibayar pada rentang ini: ${text("unpaid")}. Sudah dibayar: ${text("paid")}.","Unpaid bills in this range: ${text("unpaid")}. Already paid: ${text("paid")}.")else null
            }
            "spending","transactions"->{
                val total=text("spending");if(total.isBlank())return null
                val top=rows("categories").firstOrNull()
                val category=top?.get("category_name")?.toString().orEmpty()
                val label=UiCopy.categoryLabel(category,language)
                say("Pengeluaran tercatat pada ${text("period")}: $total.","Recorded spending for ${text("period")}: $total.")+if(top==null)""else say(" Kategori terbesar $label, ${top["amount"]}."," The largest category is $label, at ${top["amount"]}.")
            }
            "income"->text("income").takeIf {it.isNotBlank()}?.let {say("Pemasukan tercatat pada ${text("period")}: $it.","Recorded income for ${text("period")}: $it.")}
            else->null
        }
    }
}
