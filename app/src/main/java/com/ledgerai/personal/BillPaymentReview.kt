package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable fun BillPaymentReview(vm:LedgerViewModel,p:AiProposal,dismiss:()->Unit,inline:Boolean=false) {
    val bills by vm.bills.collectAsState();val accounts by vm.accounts.collectAsState()
    val bill=bills.firstOrNull {it.id==p.targetId}
    var source by remember(p.requestId){mutableStateOf(p.account)}
    var date by remember(p.requestId){mutableStateOf(p.date)}
    var saving by remember {mutableStateOf(false)}
    var completed by remember {mutableStateOf(false)}
    val error by vm.actionError.collectAsState()
    LaunchedEffect(error){if(error!=null)saving=false}
    val content:@Composable ColumnScope.()->Unit={
        if(bill==null)Caption(R.string.ui_bill_unavailable_804c4772)
        else {
            Text(bill.name,style=MaterialTheme.typography.titleMedium)
            Text(DisplayMoney.format(bill.amount),style=MaterialTheme.typography.headlineSmall)
            Caption(UiCopy.key(R.string.ui_due_date_316bb368)+": "+bill.due)
            if(completed||bill.status=="Paid")Text(UiCopy.key(R.string.ui_paid_a756c5fe),color=MaterialTheme.colorScheme.primary)
            else {
                Choice(R.string.ui_pay_from_8da1cae8,accounts.firstOrNull {it.id==source}?.name.orEmpty(),accounts.map {it.name}){name->source=accounts.first {it.name==name}.id}
                DateField(R.string.ui_payment_date_e034b9ea,date){date=it}
                ErrorText(error)
                Button(onClick={saving=true;vm.pay(bill,source,date){
                    saving=false;completed=true
                    vm.aiConversation.append(listOf(com.google.ai.edge.litertlm.Message.user("[APP EVENT] User confirmed paying bill ${bill.id}."),com.google.ai.edge.litertlm.Message.model("Payment recorded.")))
                    dismiss()
                }},enabled=!saving&&source.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text(UiCopy.text(if(saving)"Saving…"else"Confirm payment"),maxLines=1)}
            }
        }
    }
    AdaptiveReviewSheet(UiCopy.original(R.string.ui_review_payment_0d723368),dismiss,inline,content)
}
