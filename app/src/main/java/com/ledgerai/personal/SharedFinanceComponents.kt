package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun QuickTransactionComposer(amount:String,onAmount:(String)->Unit,type:String,onType:(String)->Unit) {
    val group=when(type){"Savings","Savings withdrawal"->"Savings";"Borrow","Repay","Loan payment"->"Loans";"Lend","Collect"->"Receivables";else->type}
    V6CaptureTypes(listOf("Expense","Income","Transfer","Refund","Savings","Loans","Receivables"),group,select={onType(when(it){"Loans"->"Borrow";"Receivables"->"Lend";else->it})})
    val directions=when(group){"Savings"->listOf("Savings","Savings withdrawal");"Loans"->listOf("Borrow","Repay","Loan payment");"Receivables"->listOf("Lend","Collect");else->emptyList()}
    Spacer(Modifier.height(15.dp))
    TransactionAmountInput(amount,onAmount)
    if(directions.isNotEmpty()){
        Text(v6Text("Aktivitas","Activity"),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        V6CaptureTypes(directions,type,onType){when(it){
            "Savings"->v6Text("Setor","Deposit");"Savings withdrawal"->v6Text("Tarik","Withdraw")
            "Borrow"->v6Text("Pinjam","Borrow");"Repay"->v6Text("Bayar utang","Repay");"Loan payment"->v6Text("Cicilan","Credit payment")
            "Lend"->v6Text("Pinjamkan","Lend");"Collect"->v6Text("Terima bayar","Collect");else->UiCopy.text(it)
        }}
    }
}

@Composable fun TransactionAmountInput(amount:String,onAmount:(String)->Unit) {
    Column(Modifier.padding(bottom=20.dp),verticalArrangement=Arrangement.spacedBy(17.dp)){
        Text(v6Text("Jumlah","Amount"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        val amountStyle=LocalTextStyle.current.copy(fontSize=38.sp,lineHeight=46.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onBackground,platformStyle=androidx.compose.ui.text.PlatformTextStyle(includeFontPadding=false))
        Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
            Text("Rp ",Modifier.alignByBaseline(),style=amountStyle)
            androidx.compose.foundation.text.BasicTextField(amount,onAmount,textStyle=amountStyle,singleLine=true,visualTransformation=RupiahVisualTransformation,cursorBrush=androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),modifier=Modifier.weight(1f).alignByBaseline().v6RevealOnFocus().testTag("transaction-amount-input"),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal),decorationBox={field->Box(contentAlignment=androidx.compose.ui.Alignment.CenterStart){if(amount.isBlank())Text("0",style=amountStyle.copy(color=MaterialTheme.colorScheme.onSurfaceVariant));field()}})
        }
        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.3f))
    }
}

@Composable fun AccountSelector(accounts:List<Account>,selected:String,onSelect:(String)->Unit,label:Int=R.string.ui_account_9a4a5c23) {
    Choice(label,accounts.firstOrNull {it.id==selected}?.name.orEmpty(),accounts.map {it.name}) {name->accounts.firstOrNull {it.name==name}?.let {onSelect(it.id)}}
}

@Composable fun CategoryPicker(categories:List<Category>,type:String,selected:String,onSelect:(String)->Unit) {
    Choice(R.string.ui_category_ef14a663,selected,categories.filter {it.group==if(type=="Income")"Income"else"Expense"}.map {it.name},onSelect)
}

@Composable fun AdaptiveReviewSheet(title:String,dismiss:()->Unit,inline:Boolean=false,content:@Composable ColumnScope.()->Unit) {
    if(inline)Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
    else Form(title,dismiss,content=content)
}

data class ContextualAction(val label:Int,val invoke:()->Unit)
@Composable fun ContextualActionMenu(actions:List<ContextualAction>) {
    var expanded by remember {mutableStateOf(false)}
    Box {
        IconButton({expanded=true}){Icon(ArqIcons.MoreVert,UiCopy.key(R.string.aiux_account_actions))}
        V6DropdownMenu(expanded,{expanded=false}) {actions.forEach {action->
            DropdownMenuItem(text={Text(UiCopy.key(action.label),maxLines=1)},onClick={expanded=false;action.invoke()})
        }}
    }
}

@Composable fun InlineValidationMessage(error:String?) {
    error?.let {Text(UiCopy.text(it),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
}
