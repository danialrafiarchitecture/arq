package com.ledgerai.personal

/** Catch paragraphs that switch languages, without rejecting an isolated custom name. */
object NarrativeLanguage {
    fun consistent(text:String,language:String,preservedNames:List<String> = emptyList(),strict:Boolean=false):Boolean {
        val foreign=if(language=="en")setOf("pengeluaran","pemasukan","tagihan","anggaran","sehingga","untuk","dengan","sebesar","sisihkan","tindakan","konkretnya","sudah","belum","adalah")
            else setOf("your","spending","income","because","therefore","should","would","remaining","recorded","allocation","payments")+(if(strict)setOf("by","with","the","for","and","which")else emptySet())
        val prose=preservedNames.filter {it.isNotBlank()&&text.contains(it,true)}.distinct().sortedByDescending(String::length).fold(text){value,name->namePattern(name).replace(value," ")}
        val limit=if(strict)1 else 3
        return Regex("[a-zA-Z]+").findAll(prose).map {it.value.lowercase()}.filter {it in foreign}.distinct().take(limit).count()<limit
    }
    private fun namePattern(name:String)=Regex("(?i)(?<![\\p{L}\\p{N}])"+Regex.escape(name)+"(?![\\p{L}\\p{N}])")
    fun localizedCategories(text:String,labels:Map<String,String>,preservedNames:List<String>):String {
        val names=mutableListOf<Pair<String,String>>()
        val protected=preservedNames.filter {it.isNotBlank()&&text.contains(it,true)}.distinct().sortedByDescending(String::length).fold(text){prose,name->
            namePattern(name).replace(prose){match->val token="\u0000arq${names.size}\u0000";names+=token to match.value;token}
        }
        val localized=labels.entries.sortedByDescending {it.key.length}.fold(protected){prose,(canonical,label)->if(canonical==label)prose else namePattern(canonical).replace(prose){label}}
        return names.fold(localized){prose,(token,name)->prose.replace(token,name)}
    }
    fun compactCard(text:String):Boolean {
        val words=Regex("\\S+").findAll(text).count()
        val sentences=text.trim().split(Regex("(?<=[.!?])\\s+(?=[\\p{Lu}])")).size
        return words<=45&&sentences<=2
    }
}
