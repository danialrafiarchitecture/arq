package com.ledgerai.personal

import androidx.compose.runtime.*

/** Only related records/reviews, never a second application navigator or an auth flag. */
@Composable internal fun QuickAskPanels(vm:LedgerViewModel) {
    val entries by vm.entries.collectAsState();val plans by vm.installments.collectAsState()
    val requestedPage by vm.requestedPage.collectAsState();val requestedEntry by vm.requestedEntry.collectAsState()
    val requestedPlan by vm.requestedPlan.collectAsState();val requestedType by vm.requestedTransactionType.collectAsState()
    var entryId by remember {mutableStateOf<String?>(null)}
    var planId by remember {mutableStateOf<String?>(null)}
    var editing by remember {mutableStateOf<Entry?>(null)}
    var newType by remember {mutableStateOf<String?>(null)}
    var editingPlan by remember {mutableStateOf<InstallmentPlan?>(null)}
    var deletingPlan by remember {mutableStateOf<InstallmentPlan?>(null)}
    var paying by remember {mutableStateOf<Bill?>(null)}
    LaunchedEffect(requestedPage,requestedEntry,requestedPlan,requestedType){
        val related=requestedEntry!=null||requestedPlan!=null||requestedType!=null
        requestedEntry?.let {id->
            if(entries.any {it.id==id})entryId=id
            else vm.aiRequestError.value=v6Text("Transaksi tidak tersedia.","Transaction unavailable.")
        }
        requestedPlan?.let {id->
            if(plans.any {it.id==id}){entryId=null;planId=id}
            else vm.aiRequestError.value=v6Text("Rencana tidak tersedia.","Plan unavailable.")
        }
        requestedType?.let {if(it in listOf("Expense","Income","Transfer","Savings","Refund"))newType=it}
        if(requestedPage!=null&&!related)vm.aiRequestError.value=v6Text("Widget ini khusus Ask arq. Buka aplikasi utama untuk mengakses menu lainnya.","This widget is for Ask arq. Open the main app to access other menus.")
        vm.requestedPage.value=null;vm.requestedEntry.value=null;vm.requestedPlan.value=null;vm.requestedTransactionType.value=null
    }
    entryId?.let {id->entries.firstOrNull {it.id==id}?.let {entry->
        V6TransactionDetail(vm,entry,{editing=entry},{entryId=null},withinAssistant=true)
    }}
    planId?.let {id->plans.firstOrNull {it.id==id}?.let {plan->
        V6LoanDetail(vm,plan,{planId=null},{editingPlan=plan},{deletingPlan=plan}){paying=it}
    }}
    editing?.let {entry->TransactionDialog(vm,entry,{editing=null},expectedOriginal=entry)}
    newType?.let {type->TransactionDialog(vm,null,{newType=null},initialType=type,expectedOriginal=null)}
    editingPlan?.let {plan->InstallmentDialog(vm,plan){editingPlan=null}}
    deletingPlan?.let {plan->PlanDeleteConfirmation(vm,plan,{deletingPlan=null},{deletingPlan=null;planId=null})}
    paying?.let {bill->InstallmentBillDialog(vm,bill){paying=null}}
}
