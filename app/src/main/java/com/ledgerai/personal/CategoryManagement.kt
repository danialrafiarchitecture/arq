package com.ledgerai.personal

import androidx.room.withTransaction
import com.google.gson.*

private suspend fun remapCategory(db:LedgerDatabase,from:String,to:String) {
    val dao=db.ledger()
    fun change(name:String)=if(Taxonomy.canonical(name)==Taxonomy.canonical(from))to else name
    dao.allEntries().forEach {e->val splits=e.splits.split(';').filter {it.isNotBlank()}.joinToString(";"){part->change(part.substringBefore('|'))+"|"+part.substringAfter('|')};if(change(e.category)!=e.category || splits!=e.splits)dao.put(e.copy(category=change(e.category),splits=splits))}
    dao.currentRules().forEach {dao.put(it.copy(category=change(it.category)))}
    dao.currentBills().forEach {dao.put(it.copy(category=change(it.category)))}
    fun jsonCategories(node:JsonElement){if(node.isJsonArray)node.asJsonArray.forEach(::jsonCategories);if(node.isJsonObject)node.asJsonObject.entrySet().toList().forEach {(k,v)->if(k=="category")node.asJsonObject.addProperty(k,change(v.asString))else jsonCategories(v)}}
    dao.currentTemplates().forEach {t->val node=JsonParser.parseString(t.payload);jsonCategories(node);dao.put(t.copy(payload=node.toString()))}
    val budgets=dao.currentBudgets()
    budgets.filter {change(it.category)!=it.category}.forEach {b->
        val target=dao.currentBudgets().firstOrNull {it.id!=b.id && it.category==to && it.month==b.month}
        if(target==null)dao.put(b.copy(category=to)) else {dao.put(target.copy(amount=Math.addExact(target.amount,b.amount),adjustment=Math.addExact(target.adjustment,b.adjustment),rollover=target.rollover||b.rollover));dao.remove(b)}
    }
    val targetKey=dao.currentCategories().firstOrNull {it.name==to}?.key
    val sourceKey=dao.currentCategories().firstOrNull {it.name==from}?.key
    if(targetKey!=null&&sourceKey!=null&&targetKey!=sourceKey)db.agentState().merchants().filter {it.categoryKey==sourceKey}.forEach {db.agentState().putMerchant(it.copy(categoryKey=targetKey))}
    db.openHelper.writableDatabase.execSQL("UPDATE allocations SET source=? WHERE source=?",arrayOf(to,from))
    db.openHelper.writableDatabase.execSQL("UPDATE allocations SET destination=? WHERE destination=?",arrayOf(to,from))
}
fun LedgerViewModel.saveCategory(before:Category?,name:String,group:String,icon:String=before?.icon.orEmpty(),done:()->Unit)=run {
    val target=name.trim();require(target.isNotEmpty() && target.none {it in ";|"}){"Enter a category name without ; or |"};require(group in listOf("Income","Expense"))
    db.withTransaction {
        val dao=db.ledger();require(dao.currentCategories().none {!it.archived && it.name!=before?.name && Taxonomy.normalized(it.name)==Taxonomy.normalized(target)}){"This category already exists"}
        if(before!=null && before.name!=target){remapCategory(db,before.name,target);dao.put(before.copy(archived=true,replacement=target))}
        dao.put(Category(target,group,key=before?.key?.takeIf {it.isNotBlank()}?:CategoryKey.legacy(target),icon=icon.takeIf {it in CategoryIcons.choices}?:CategoryIcons.default(target)));Taxonomy.configure(dao.currentCategories())
    };done()
}
fun LedgerViewModel.deleteCategory(category:Category,replacement:String,done:()->Unit)=run {
    db.withTransaction {val dao=db.ledger();require(replacement!=category.name && dao.currentCategories().any {!it.archived && it.name==replacement && it.group==category.group}){"Choose a replacement in the same group"};remapCategory(db,category.name,replacement);dao.put(category.copy(archived=true,replacement=replacement));Taxonomy.configure(dao.currentCategories())};done()
}
