package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable fun ReconciliationSheet(vm:LedgerViewModel,account:Account,dismiss:()->Unit) {
    val entries by vm.entries.collectAsState()
    val live=Finance.balance(account,entries)
    var expected by remember(account.id){mutableStateOf(live)}
    val requestId=remember(account.id){uid()}
    var actual by remember(account.id){mutableStateOf(Money.edit(live))}
    var reason by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    var history by remember {mutableStateOf<List<BalanceAdjustment>>(emptyList())}
    val problem by vm.actionError.collectAsState()
    LaunchedEffect(account.id){vm.actionError.value=null;history=withContext(Dispatchers.IO){vm.db.agentState().adjustments().filter {it.accountId==account.id}}}
    LaunchedEffect(problem){if(problem!=null)busy=false}
    val hidden by vm.hidden.collectAsState()
    Form(v6Text("Cocokkan saldo","Reconcile balance"),dismiss,fullScreen=true) {
        GradientSummaryCard(v6Text("Saldo tercatat","Recorded balance"),hidden,{vm.setting("hidden",!hidden)}){
            V6MoneyText(visibleMoney(hidden,expected),fontSize=32.sp,fontWeight=FontWeight.SemiBold)
            Caption(account.name+v6Text(" · Ledger lokal"," · Local ledger"))
        }
        Field(R.string.ui_actual_balance_idr_41b2cb24,actual,{actual=it})
        Field(R.string.ui_reason_eb6f856c,reason,{reason=it},single=false)
        val value=runCatching {Money.parse(actual.removePrefix("-"))*(if(actual.startsWith('-'))-1 else 1)}.getOrNull()
        value?.let {Panel {V6DetailLine(v6Text(if(it==expected)"Saldo cocok"else"Selisih statement",if(it==expected)"Balances match"else"Statement difference"),DisplayMoney.format(it-expected))}}
        V6Link(v6Text("Periksa transaksi","Check transactions"),CoolIcons.Search){dismiss();vm.requestedPage.value="Search"}
        if(live!=expected)TextButton({expected=live}){Text(UiCopy.key(R.string.ui_balance_changed_refresh_review_32a08691))}
        ErrorText(problem)
        Button(onClick={val amount=value?:return@Button;busy=true;vm.run {
            BalanceReconciliation.confirm(vm.db,BalanceReview(requestId,account.id,expected,amount,reason.trim()))
            vm.message.value=UiCopy.key(R.string.ui_balance_reconciled_9b8525eb);dismiss()
        }},enabled=!busy&&live==expected&&value!=null&&value!=expected&&reason.isNotBlank(),modifier=Modifier.fillMaxWidth()) {Text(UiCopy.text(if(busy)"Saving…"else"Confirm adjustment"),maxLines=1)}
        if(history.isNotEmpty()) {
            Section(R.string.ui_adjustment_history_39055e3f)
            history.forEach {row->Column(verticalArrangement=Arrangement.spacedBy(4.dp)){Text(DisplayMoney.format(row.delta));Caption(row.reason);Caption(java.time.Instant.ofEpochMilli(row.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString())}}
        }
    }
}
