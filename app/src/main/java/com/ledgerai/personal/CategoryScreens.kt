package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun RulesScreen(vm:LedgerViewModel,merchantRules:Boolean=false,categoryList:Boolean=false) {
    val rules by vm.rules.collectAsState();val cats by vm.categories.collectAsState()
    var rule by remember {mutableStateOf<Rule?>(null)};var category by remember {mutableStateOf<Category?>(null)};var create by remember {mutableStateOf(false)};var deleting by remember {mutableStateOf<Category?>(null)}
    PageTitle(if(merchantRules)UiCopy.text("Merchant rules")else UiCopy.text("Categories"),"")
    if(!merchantRules&&!categoryList){
        V6MenuGroup {
            V6Link(v6Text("Kategori transaksi","Transaction categories"),CoolIcons.Shopping){vm.requestedPage.value="Category list"}
            V6Link(UiCopy.text("Merchant rules"),ArqIcons.Rule){vm.requestedPage.value="Merchant rules"}
        }
        return
    }
    if(merchantRules){
    Section(R.string.ui_merchant_rules_7f1084ab,"Add"){rule=Rule(category=cats.firstOrNull()?.name.orEmpty())}

    rules.forEach {r->Panel {Text(UiCopy.text("${r.contains} → ${r.category}"),fontWeight=FontWeight.Medium);Row {TextButton({rule=r}){Text(UiCopy.key(R.string.ui_edit_d063e592))};TextButton({vm.remove(r)}){Text(UiCopy.key(R.string.ui_delete_f7083080))}}}}
    }
    if(!merchantRules){
    Section(R.string.ui_categories_6ba95bb5,"Add"){create=true}
    listOf("Expense","Income").forEach {group->
        Section(group)
        cats.filter {it.group==group}.forEach {c->Panel {Row {Icon(categoryIcon(c.name),null,Modifier.size(24.dp));Spacer(Modifier.width(10.dp));Text(UiCopy.text(c.name),fontWeight=FontWeight.Medium)};val aliases=Taxonomy.aliasesFor(c.name);if(aliases.isNotEmpty())Caption("Includes: ${aliases.joinToString {UiCopy.text(it)}}");Row {TextButton({category=c}){Text(UiCopy.key(R.string.ui_edit_d063e592))};TextButton({deleting=c}){Text(UiCopy.key(R.string.ui_delete_merge_11ba9d51))}}}}
    }
    }
    rule?.let {original->var text by remember(original.id){mutableStateOf(original.contains)};var target by remember(original.id){mutableStateOf(original.category)}
        Form(R.string.ui_merchant_rule_f2b49c15,{rule=null}){Field(R.string.ui_description_contains_e39ea702,text,{text=it});Choice(R.string.ui_category_ef14a663,target,cats.map {it.name}){target=it};SaveButton(R.string.ui_save_rule_f97b2405){vm.save(original.copy(contains=text.trim(),category=target)){rule=null}}}
    }
    if(create || category!=null){val before=category;var name by remember(before){mutableStateOf(before?.name.orEmpty())};var group by remember(before){mutableStateOf(before?.group?:"Expense")};var icon by remember(before){mutableStateOf(before?.icon?.takeIf {it.isNotBlank()}?:CategoryIcons.default(before?.name.orEmpty()))}
        Form(if(before==null)"New category" else "Edit category",{create=false;category=null}){Field(R.string.ui_category_name_08af9d19,name,{name=it});Choice(R.string.ui_group_36ea8eeb,group,listOf("Expense","Income")){group=it};Caption(R.string.ui_category_icon_3dd0494e);CategoryIconPicker(icon){icon=it};Caption(R.string.ui_renaming_updates_linked_transactions_budgets_bills_and_rules_t_de0e21c3);val similar=cats.filter {it.name!=before?.name && Taxonomy.similar(it.name,name)};if(similar.isNotEmpty())Caption("Similar names: ${similar.joinToString {it.name}}");SaveButton(R.string.ui_save_category_e6562574){vm.saveCategory(before,name,group,icon){create=false;category=null}}}
    }
    deleting?.let {c->val options=cats.filter {it.name!=c.name && it.group==c.group};var replacement by remember(c){mutableStateOf(options.firstOrNull()?.name.orEmpty())}
        Form("Delete ${c.name}",{deleting=null}){Caption(R.string.ui_choose_where_its_transactions_budgets_bills_and_rules_should_g_c39a9c9f);Choice(R.string.ui_move_to_fce64c13,replacement,options.map {it.name}){replacement=it};SaveButton(R.string.ui_move_records_delete_category_a83850de){vm.deleteCategory(c,replacement){deleting=null}}}
    }
}

@Composable fun CategoryIconPicker(selected:String,select:(String)->Unit) {
    CategoryIcons.choices.entries.toList().chunked(4).forEach {row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){row.forEach {(key,vector)->
        TextButton({select(key)},Modifier.weight(1f),colors=ButtonDefaults.textButtonColors(contentColor=if(key==selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)){
            Column(horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally){Icon(vector,UiCopy.text("$key category icon"),Modifier.size(24.dp));Text(UiCopy.text(if(key==selected)"✓ $key" else key),fontSize=10.sp,maxLines=1)}
        }
    }}}
}
