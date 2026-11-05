package com.ledgerai.personal

import java.text.Normalizer
import java.util.Locale

object Taxonomy {
    @Volatile private var configured:List<String> = emptyList()
    @Volatile private var configuredLookup:Map<String,String> = emptyMap()
    @Volatile private var redirects:Map<String,String> = emptyMap()
    fun configure(categories:List<Category>){CategoryIcons.records=categories;configured=categories.filter {!it.archived}.map {it.name};configuredLookup=configured.asReversed().associateBy(::normalized);redirects=categories.filter {it.archived && it.replacement.isNotBlank()}.associate {normalized(it.name) to it.replacement}}
    fun aliasesFor(name:String)=aliases.filterValues {it==name}.keys.toList()
    val income=listOf("Salary","Business & Freelance","Interest & Rewards","Other Income")
    val expense=listOf("Food & Dining","Shopping","Transport","Home & Utilities","Health","Personal","Pets","Charity","Family","Entertainment","Education & Work","Fees & Taxes","Other Expense")
    val defaults=expense+income
    fun normalized(s:String)=Normalizer.normalize(s,Normalizer.Form.NFKC).lowercase(Locale.ROOT).replace("&"," and ").replace(Regex("[^\\p{L}\\p{N}]+")," ").trim().replace(Regex("\\s+")," ")
    private val aliases=mapOf("Groceries" to "Food & Dining","Transportation" to "Transport","Housing" to "Home & Utilities","Utilities & Bills" to "Home & Utilities","Health & Wellness" to "Health","Lifestyle" to "Personal","Family & Gifts" to "Family","Personal Care" to "Personal","Charity" to "Charity","Pets" to "Pets","Travel" to "Transport","Subscriptions" to "Entertainment","Education" to "Education & Work","Work & Business" to "Education & Work","Tax & Fees" to "Fees & Taxes","Debt Payments" to "Fees & Taxes","Other" to "Other Expense","Allowance" to "Other Income","Bonus" to "Other Income","Freelance" to "Business & Freelance","Interest" to "Interest & Rewards","Refund" to "Other Income").mapKeys {normalized(it.key)}
    private val defaultLookup=defaults.associateBy(::normalized)
    fun canonical(name:String):String {
        val key=normalized(name)
        var result=configuredLookup[key]?:defaultLookup[key]?:aliases[key]?:name.trim()
        val seen=mutableSetOf<String>()
        while(seen.add(normalized(result)))result=redirects[normalized(result)]?:return result
        return result
    }
    fun forEntry(name:String,type:String)=if(type=="Income" && canonical(name)=="Other Expense")"Other Income" else canonical(name)
    fun similar(a:String,b:String):Boolean {
        val x=normalized(a);val y=normalized(b)
        if(x==y)return true
        if(x.length<4 || y.length<4)return false
        var row=IntArray(y.length+1){it}
        x.forEachIndexed {i,c->val next=IntArray(y.length+1);next[0]=i+1;y.forEachIndexed {j,d->next[j+1]=minOf(next[j]+1,row[j+1]+1,row[j]+if(c==d)0 else 1)};row=next}
        return row.last()<=1
    }
    suspend fun initialize(dao:LedgerDao) {
        val existing=dao.currentCategories()
        if(existing.any {it.name=="Personal & Family"} && existing.none {it.name=="Personal"}) {
            listOf("Personal","Pets","Charity","Family").filter {name->existing.none {it.name==name}}.forEach {dao.put(Category(it))}
        }
        configure(existing)
        val budgets=dao.currentBudgets()
        budgets.groupBy {canonical(it.category) to it.month}.forEach {(key,rows)->
            if(rows.size>1 || rows.first().category!=key.first) {
                // Preserve the original allocation records before consolidating aliases.
                dao.put(ScheduleHistory("taxonomy-budget-${rows.first().id}","taxonomy",1,com.google.gson.Gson().toJson(rows)))
                val merged=rows.first().copy(category=key.first,amount=rows.sumOf {it.amount},adjustment=rows.sumOf {it.adjustment},rollover=rows.any {it.rollover})
                rows.drop(1).forEach {dao.remove(it)};dao.put(merged)
            }
        }
        if(existing.isEmpty())defaults.forEach {dao.put(Category(it,if(it in income)"Income" else "Expense"))}
        configure(dao.currentCategories())
    }
}
