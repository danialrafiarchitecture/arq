package com.ledgerai.personal

import java.time.YearMonth

/** A complete finding for the small Wallet preview when narration exceeds its budget. */
object InsightCardCopy {
    fun wallet(s:FinancialSnapshot,month:YearMonth,language:String):String {
        val spending=Finance.total(s.entries,"Expense",month)
        val largest=Finance.categoryTotals(s.entries,month,false).maxByOrNull {it.value}
        if(spending>0&&largest!=null&&largest.value>0){
            val share=(largest.value.toDouble()*100/spending).toInt()
            val category=if(language==UiCopy.language)UiCopy.text(largest.key)else largest.key
            val label=category.takeIf {it.length<=48}?:if(language=="en")"The leading category"else"Kategori terbesar"
            return if(language=="en")"$label accounts for $share% of recorded spending; review its transactions in Flow."else"$label menyerap $share% pengeluaran tercatat; tinjau transaksinya di Flow."
        }
        return if(language=="en")"There is no recorded spending in this period; open Flow to review income and account activity."else"Belum ada pengeluaran tercatat pada periode ini; buka Flow untuk meninjau pemasukan dan aktivitas rekening."
    }
}
