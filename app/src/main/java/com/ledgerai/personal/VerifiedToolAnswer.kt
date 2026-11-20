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
        if (facts.containsKey("domain")) {
            val period = text("period")
            val amounts = facts["facts"] as? Map<*,*> ?: emptyMap<Any,Any>()
            val counts = facts["counts"] as? Map<*,*> ?: emptyMap<Any,Any>()
            val metric = mapOf(
                "income" to say("Pemasukan","Income"), "net_spending" to say("Pengeluaran bersih","Net spending"),
                "recorded_result" to say("Arus bersih tercatat","Recorded net cash flow"),
                "prior_calendar_month_result" to say("Arus bersih bulan lalu","Prior calendar month's net cash flow"),
                "unpaid_due" to say("Kewajiban belum dibayar","Unpaid obligations"),
                "available" to say("Anggaran tersedia","Available budget"),
                "used" to say("Pemakaian bruto","Gross usage"), "carried" to say("Rollover","Rollover"),
                "pending" to say("Cashback tertunda","Pending cashback")
            )
            val summary = amounts.mapNotNull { (key,value) -> metric[key]?.let { "$it $value" } }.joinToString(" · ")
            val records = rows("records").take(3).joinToString(" · ") {
                listOfNotNull(it["label"],it["amount"],it["date"]).joinToString(" · ")
            }
            val unresolved = counts["unresolved_count"]?.let {
                say("$it item perlu ditindaklanjuti.","$it items need follow-up.")
            }.orEmpty()
            val coverage = when (text("status")) {
                FinancialCoverage.INCOMPLETE.name -> say("Catatan untuk $period belum lengkap.","Records for $period are incomplete.")
                FinancialCoverage.EMPTY.name -> say("Belum ada catatan yang cocok untuk $period.","There are no matching records for $period.")
                else -> say("Catatan untuk $period.","Recorded for $period.")
            }
            return listOf(coverage,summary,records,unresolved).filter(String::isNotBlank).joinToString(" ")
        }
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
