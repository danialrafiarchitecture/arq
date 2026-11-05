package com.ledgerai.personal

/** Conservative ID/EN detection; terse slot answers inherit the active conversation. */
object ConversationLanguage {
    fun detect(text:String,previous:String?,fallback:String):String {
        val words=Regex("[a-z]+").findAll(text.lowercase()).map {it.value}.toList()
        val neutral=setOf("ya","iya","yes","no","ok","oke","okay")
        val id=setOf("beli","gue","gw","aku","saya","pakai","pake","gaji","tagihan","bayar","pengeluaran","tolong","ubah","ganti","berapa","dari","ke","kemarin","nggak","tidak")
        val en=setOf("please","buy","bought","spent","using","salary","bills","bill","pay","spending","change","how","what","from","to","yesterday","explain","hello")
        val inherited=previous?:fallback
        if(words.isEmpty()||words.all {it in neutral})return inherited
        val a=words.count {it in id};val b=words.count {it in en}
        return when {a>b->"id";b>a->"en";else->inherited}
    }
}
