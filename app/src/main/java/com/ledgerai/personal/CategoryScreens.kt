package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun RulesScreen(vm:LedgerViewModel) {
    val rules by vm.rules.collectAsState();val cats by vm.categories.collectAsState()
    var rule by remember {mutableStateOf<Rule?>(null)};var category by remember {mutableStateOf<Category?>(null)};var create by remember {mutableStateOf(false)};var deleting by remember {mutableStateOf<Category?>(null)}
    PageTitle("Rules & categories","Organize how your money is classified")
    Section("Merchant rules","Add"){rule=Rule(category=cats.firstOrNull()?.name.orEmpty())}
    Caption("The first matching rule suggests a category for receipts and Type It. Manual choices always win.")
    rules.forEach {r->Panel {Text(UiCopy.text("${r.contains} → ${r.category}"),fontWeight=FontWeight.Medium);Row {TextButton({rule=r}){Text(UiCopy.text("Edit"))};TextButton({vm.remove(r)}){Text(UiCopy.text("Delete"))}}}}
    Section("Categories","Add"){create=true}
    listOf("Expense","Income").forEach {group->
        Section(group)
        cats.filter {it.group==group}.forEach {c->Panel {Row {Icon(categoryIcon(c.name),null,Modifier.size(24.dp));Spacer(Modifier.width(10.dp));Text(UiCopy.text(c.name),fontWeight=FontWeight.Medium)};val aliases=Taxonomy.aliasesFor(c.name);if(aliases.isNotEmpty())Caption("Includes: ${aliases.joinToString()}");Row {TextButton({category=c}){Text(UiCopy.text("Edit"))};TextButton({deleting=c}){Text(UiCopy.text("Delete / merge"))}}}}
    }
    rule?.let {original->var text by remember(original.id){mutableStateOf(original.contains)};var target by remember(original.id){mutableStateOf(original.category)}
        Form("Merchant rule",{rule=null}){Field("Description contains",text,{text=it});Choice("Category",target,cats.map {it.name}){target=it};SaveButton("Save rule"){vm.save(original.copy(contains=text.trim(),category=target)){rule=null}}}
    }
    if(create || category!=null){val before=category;var name by remember(before){mutableStateOf(before?.name.orEmpty())};var group by remember(before){mutableStateOf(before?.group?:"Expense")};var icon by remember(before){mutableStateOf(before?.icon?.takeIf {it.isNotBlank()}?:CategoryIcons.default(before?.name.orEmpty()))}
        Form(if(before==null)"New category" else "Edit category",{create=false;category=null}){Field("Category name",name,{name=it});Choice("Group",group,listOf("Expense","Income")){group=it};Caption("Category icon");CategoryIconPicker(icon){icon=it};Caption("Renaming updates linked transactions, budgets, bills and rules. Their monetary amounts stay the same.");val similar=cats.filter {it.name!=before?.name && Taxonomy.similar(it.name,name)};if(similar.isNotEmpty())Caption("Similar names: ${similar.joinToString {it.name}}");SaveButton("Save category"){vm.saveCategory(before,name,group,icon){create=false;category=null}}}
    }
    deleting?.let {c->val options=cats.filter {it.name!=c.name && it.group==c.group};var replacement by remember(c){mutableStateOf(options.firstOrNull()?.name.orEmpty())}
        Form("Delete ${c.name}",{deleting=null}){Caption("Choose where its transactions, budgets, bills and rules should go. Financial records are preserved.");Choice("Move to",replacement,options.map {it.name}){replacement=it};SaveButton("Move records & delete category"){vm.deleteCategory(c,replacement){deleting=null}}}
    }
}

@Composable private fun CategoryIconPicker(selected:String,select:(String)->Unit) {
    CategoryIcons.choices.entries.toList().chunked(4).forEach {row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){row.forEach {(key,vector)->
        TextButton({select(key)},Modifier.weight(1f),colors=ButtonDefaults.textButtonColors(contentColor=if(key==selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)){
            Column(horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally){Icon(vector,"$key category icon",Modifier.size(24.dp));Text(UiCopy.text(if(key==selected)"✓ $key" else key),fontSize=10.sp,maxLines=1)}
        }
    }}}
}
