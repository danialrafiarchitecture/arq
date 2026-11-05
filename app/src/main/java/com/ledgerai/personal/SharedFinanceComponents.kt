package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun QuickTransactionComposer(amount:String,onAmount:(String)->Unit,type:String,onType:(String)->Unit) {
    TransactionAmountInput(amount,onAmount)
    val core=listOf("Expense","Income","Transfer")
    PillTabs(core,type,onType)
    var more by remember {mutableStateOf(type !in core)}
    TextButton({more=!more}){Text(UiCopy.key(R.string.aiux_more_transaction_types),maxLines=1)}
    if(more)Choice(R.string.ui_type_0150b119,type,listOf("Refund","Savings","Savings withdrawal","Loan payment","Borrow","Repay","Lend","Collect"),onType)
}

@Composable fun TransactionAmountInput(amount:String,onAmount:(String)->Unit) {
    OutlinedTextField(amount,onAmount,visualTransformation=RupiahVisualTransformation,
        label={Text(UiCopy.key(R.string.ui_amount_idr_a68fbf3c))},prefix={Text("Rp",fontSize=22.sp)},
        textStyle=MaterialTheme.typography.headlineLarge.copy(fontWeight=FontWeight.Bold),singleLine=true,
        shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth(),
        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal))
}

@Composable fun AccountSelector(accounts:List<Account>,selected:String,onSelect:(String)->Unit,label:Int=R.string.ui_account_9a4a5c23) {
    Choice(label,accounts.firstOrNull {it.id==selected}?.name.orEmpty(),accounts.map {it.name}) {name->accounts.firstOrNull {it.name==name}?.let {onSelect(it.id)}}
}

@Composable fun CategoryPicker(categories:List<Category>,type:String,selected:String,onSelect:(String)->Unit) {
    Choice(R.string.ui_category_ef14a663,selected,categories.filter {it.group==if(type=="Income")"Income"else"Expense"}.map {it.name},onSelect)
}

@Composable fun AdaptiveReviewSheet(title:String,dismiss:()->Unit,inline:Boolean=false,content:@Composable ColumnScope.()->Unit) {
    if(inline)Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    else Form(title,dismiss,content)
}

data class ContextualAction(val label:Int,val invoke:()->Unit)
@Composable fun ContextualActionMenu(actions:List<ContextualAction>) {
    var expanded by remember {mutableStateOf(false)}
    Box {
        IconButton({expanded=true}){Icon(ArqIcons.MoreVert,UiCopy.key(R.string.aiux_account_actions))}
        DropdownMenu(expanded,{expanded=false}) {actions.forEach {action->
            DropdownMenuItem(text={Text(UiCopy.key(action.label),maxLines=1)},onClick={expanded=false;action.invoke()})
        }}
    }
}

@Composable fun InlineValidationMessage(error:String?) {
    error?.let {Text(UiCopy.text(it),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
}
