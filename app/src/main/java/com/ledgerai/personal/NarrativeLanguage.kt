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
        if(text.any {it<' '&&it !in "\n\r\t"})return false
        // A sentence boundary may wrap; a broken word/line inside a compact paragraph may not.
        if(Regex("[^.!?\\s][ \\t]*\\r?\\n").containsMatchIn(text))return false
        val words=Regex("\\S+").findAll(text).count()
        val sentences=text.trim().split(Regex("(?<=[.!?])\\s+(?=[\\p{Lu}])")).size
        return words<=45&&sentences<=2
    }

    /** Join two adjacent clauses without dropping evidence, limitations or the suggested action. */
    fun compactParagraph(text:String):String {
        val single=text.replace(Regex("(?<=[.!?])\\s+")," ").trim()
        val sentences=single.split(Regex("(?<=[.!?])\\s+(?=[\\p{Lu}])"))
        if(sentences.size!=3||sentences.drop(1).any {!it.endsWith('.')}||Regex("\\S+").findAll(single).count()>45)return single
        return sentences[0]+" "+sentences[1].trimEnd('.')+"; "+sentences[2]
    }

    /** Recorded balances/commitments never establish that all other needs are funded. */
    fun avoidsUnsupportedAssurance(text:String,preservedNames:List<String> = emptyList()):Boolean {
        val prose=preservedNames.filter(String::isNotBlank).distinct().sortedByDescending(String::length)
            .fold(text){value,name->namePattern(name).replace(value," ")}
        val claims=Regex("(?i)\\bdana bebas\\b|\\bbebas (?:untuk )?dibelanjakan\\b|\\baman (?:untuk )?dibelanjakan\\b|\\bfree (?:money|funds|to spend)\\b|\\bsafe to spend\\b|\\bterjamin\\b|\\bguaranteed?\\b")
        return claims.findAll(prose).all {claim->
            val clause=prose.substring(0,claim.range.first).substringAfterLast(';').substringAfterLast('!').substringAfterLast('?').substringAfterLast('\n').substringAfterLast(". ")
            val preceding=Regex("[\\p{L}']+").findAll(clause).map {it.value.lowercase()}.toList().takeLast(7)
            preceding.any {it in setOf("bukan","belum","tidak","jangan","not","never","cannot","can't","no")}
        }
    }
    fun firstSentence(text:String,names:List<String> = emptyList()):String {
        val protected=names.filter(String::isNotBlank).flatMap {namePattern(it).findAll(text).map {match->match.range}.toList()}
        val end=Regex("(?<=[.!?])\\s+(?=[\\p{Lu}])").findAll(text).firstOrNull {gap->protected.none {gap.range.first in it}}?.range?.first?:text.length
        return text.take(end).trim()
    }
    fun hasRecordReference(text:String,names:List<String>):Boolean =
        names.none(String::isNotBlank)||names.filter(String::isNotBlank).any {namePattern(it).containsMatchIn(firstSentence(text,names))}
    fun withoutCategoryHeading(text:String,categories:Collection<String>,recordNames:List<String>):String {
        for(category in categories.filter(String::isNotBlank).sortedByDescending(String::length)) {
            val heading=Regex("(?i)^"+Regex.escape(category)+"\\s*:\\s*").find(text)?:continue
            val remainder=text.drop(heading.range.last+1)
            // Strip presentation metadata only when the remaining text starts with the
            // actual record; a legitimate user title containing a colon stays intact.
            if(recordNames.filter(String::isNotBlank).any {namePattern(it).find(remainder)?.range?.first==0})return remainder
        }
        return text
    }
}
