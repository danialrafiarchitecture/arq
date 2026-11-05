package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Form(title:String,dismiss:()->Unit,content:@Composable ColumnScope.()->Unit) {
    ModalBottomSheet(onDismissRequest=dismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(topStart=32.dp,topEnd=32.dp)) {
        Column(Modifier.fillMaxWidth().imePadding(),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(Modifier.padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {Text(UiCopy.text(title),Modifier.weight(1f),fontSize=23.sp,fontWeight=FontWeight.Bold);IconButton(dismiss){Icon(ArqIcons.Close,"Close")}}
            Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState()).padding(horizontal=22.dp).padding(bottom=30.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {content()}
        }
    }
}
@Composable fun Field(label:String,value:String,onChange:(String)->Unit,single:Boolean=true) {
    if(label.contains("date",true)) DateField(label.substringBefore(" ·"),value,onChange)
    else OutlinedTextField(value,onChange,visualTransformation=if(label.contains("IDR") || label=="Amount")RupiahVisualTransformation else androidx.compose.ui.text.input.VisualTransformation.None,label={Text(UiCopy.text(label))},modifier=Modifier.fillMaxWidth(),singleLine=single,shape=RoundedCornerShape(18.dp))
}
@Composable fun Choice(label:String,value:String,options:List<String>,change:(String)->Unit) {
    var expanded by remember {mutableStateOf(false)}
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    Box {Surface(onClick={focus.clearFocus();keyboard?.hide();expanded=true},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp),shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.45f)) {
        Row(Modifier.padding(horizontal=16.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            if(label.isNotBlank())Text(UiCopy.text(label),Modifier.weight(1f),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(if(label in listOf("Account","Akun","Dari","To","Ke","Pay from","Savings account","Received into"))value.ifBlank {UiCopy.text("Choose")}else UiCopy.text(value.ifBlank {"Choose"}),if(label.isBlank())Modifier.weight(1f)else Modifier.widthIn(max=190.dp),fontSize=14.sp,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Icon(ArqIcons.ExpandMore,null,Modifier.size(19.dp))
        }
    };DropdownMenu(expanded,{expanded=false},Modifier.heightIn(max=320.dp)){options.forEach {option->DropdownMenuItem(text={Text(if(label in listOf("Account","Akun","Dari","To","Ke","Pay from","Savings account","Received into"))option else UiCopy.text(option))},onClick={change(option);expanded=false})}}}
}
@Composable fun ErrorText(error:String?) { error?.let {Text(UiCopy.text(it),color=MaterialTheme.colorScheme.error,fontSize=13.sp)} }
@Composable fun SaveButton(text:String="Save",save:()->Unit) { Button(save,Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(50)) {Text(UiCopy.text(text),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)} }

@Composable fun TransactionDialog(vm:LedgerViewModel,original:Entry?,dismiss:()->Unit,scan:()->Unit={},typeIt:()->Unit={},onSaved:(Entry)->Unit={},initialType:String="Expense") {
    val goals by vm.goals.collectAsState(); var goalId by remember {mutableStateOf(original?.goalId.orEmpty())}
    val accounts by vm.accounts.collectAsState(); val categories by vm.categories.collectAsState(); val entries by vm.entries.collectAsState()
    val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState()
    val linkedPlan=original?.let {entry->plans.firstOrNull {it.originEntry==entry.id || (entry.billId.isNotEmpty() && bills.any {b->b.id==entry.billId && b.installmentId==it.id})}}
    var amount by remember {mutableStateOf(original?.amount?.let(Money::edit).orEmpty())};var type by remember {mutableStateOf(original?.type?:initialType)}
    var account by remember {mutableStateOf(original?.account?:vm.prefs.getString("lastAccount",null)?.takeIf {id->accounts.any {it.id==id}}?:accounts.firstOrNull()?.id.orEmpty())}
    var destination by remember {mutableStateOf(original?.destination?:accounts.firstOrNull {it.id!=account}?.id.orEmpty())}
    var merchant by remember {mutableStateOf(original?.merchant.orEmpty())};var category by remember {mutableStateOf(original?.category?:vm.prefs.getString("lastCategory","Food & Dining").orEmpty())}
    var date by remember {mutableStateOf(original?.date?:LocalDate.now().toString())};var note by remember {mutableStateOf(original?.note.orEmpty())};var splits by remember {mutableStateOf(original?.splits.orEmpty())}
    var extra by remember {mutableStateOf(original!=null)};var allow by remember {mutableStateOf(false)};var error by remember {mutableStateOf<String?>(null)};var confirmDelete by remember {mutableStateOf(false)}
    var transferFee by remember {mutableStateOf(Money.edit(original?.transferFee?:0))}
    var interestMethod by remember {mutableStateOf(linkedPlan?.interestMethod?:"Monthly flat")};var monthlyRate by remember {mutableStateOf(linkedPlan?.monthlyRate?:"0")}
    var installmentOn by remember {mutableStateOf(linkedPlan!=null)};var term by remember {mutableStateOf(linkedPlan?.months?.toString()?:"3")};var installmentInterest by remember {mutableStateOf(Money.edit(linkedPlan?.interest?:0))}
    var firstDue by remember {mutableStateOf(linkedPlan?.firstDue?:LocalDate.now().plusMonths(1).toString())};var payFrom by remember {mutableStateOf(linkedPlan?.sourceAccount?:accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty())}
    LaunchedEffect(type,categories) {
        if(type in listOf("Income","Expense","Refund")) {
            val options=categories.filter {it.group==if(type=="Income")"Income" else "Expense"}
            category=options.firstOrNull {it.name==Taxonomy.canonical(category)}?.name?:options.firstOrNull()?.name.orEmpty()
        }
    }
    LaunchedEffect(account,date,linkedPlan?.id) {if(linkedPlan==null)accounts.find {it.id==account}?.takeIf {it.type=="Credit" && it.statementDay>0 && it.dueDay>0}?.let {a->runCatching {firstDue=CreditEngine.cycle(LocalDate.parse(date),a.statementDay,a.dueDay).due.toString()}}}
    LaunchedEffect(linkedPlan?.id) {linkedPlan?.let {term=it.months.toString();installmentInterest=Money.edit(it.interest);interestMethod=it.interestMethod;monthlyRate=it.monthlyRate;firstDue=it.firstDue;payFrom=it.sourceAccount;installmentOn=true}}
    Form(if(original==null) "Add transaction" else if(original.method!="manual" && entries.none {it.id==original.id}) "Review before saving" else "Transaction details",dismiss) {
        PillTabs(listOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Loan payment","Borrow","Repay","Lend","Collect"),type) {type=it;if(it=="Income") category="Salary" else if(it in listOf("Expense","Refund") && category in listOf("Salary","Allowance","Freelance","Bonus"))category="Other";if(it=="Savings")destination=accounts.firstOrNull {a->a.type=="Savings"&&a.id!=account}?.id.orEmpty();if(it=="Loan payment")destination=accounts.firstOrNull {a->a.type=="Credit"&&a.id!=account}?.id.orEmpty()}
        OutlinedTextField(amount,{amount=it},visualTransformation=RupiahVisualTransformation,label={Text(UiCopy.text("Amount · IDR"))},prefix={Text(UiCopy.text("Rp"),fontSize=22.sp)},textStyle=MaterialTheme.typography.headlineLarge.copy(fontWeight=FontWeight.Bold),singleLine=true,shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal))
        Choice("Account",accounts.find {it.id==account}?.name.orEmpty(),accounts.map {it.name}) {n->account=accounts.first {it.name==n}.id}
        if(type in listOf("Savings","Savings withdrawal")) Choice("Goal",goals.find {it.id==goalId}?.name?:"None",listOf("None")+goals.map {it.name}) {name->goalId=goals.firstOrNull {it.name==name}?.id.orEmpty();val target=goals.firstOrNull {it.id==goalId}?.account.orEmpty();if(type=="Savings")destination=target else if(target.isNotEmpty())account=target}
        if(type=="Savings" && goalId.isNotEmpty())Caption("To ${accounts.find {it.id==goals.find {g->g.id==goalId}?.account}?.name?:"Set this goal’s savings account in Goals first"}")
        if(type in listOf("Transfer","Savings","Savings withdrawal","Loan payment") && !(type=="Savings"&&goalId.isNotEmpty())) Choice("To",accounts.find {it.id==destination}?.name.orEmpty(),accounts.filter {it.id!=account && when(type){"Savings"->it.type=="Savings";"Loan payment"->it.type=="Credit";else->true}}.map {it.name}) {n->destination=accounts.first {it.name==n}.id}
        if(type=="Transfer") {
            val boundary=SavingsTransfers.classify(Entry(type=type,account=account,destination=destination),accounts)
            val savingAccount=if(boundary=="Savings")destination else if(boundary=="Savings withdrawal")account else ""
            val choices=goals.filter {it.account==savingAccount&&savingAccount.isNotBlank()}
            if(choices.size>1)Choice("Goal",choices.find {it.id==goalId}?.name?:"None",listOf("None")+choices.map {it.name}){n->goalId=choices.firstOrNull {it.name==n}?.id.orEmpty()}
            if(boundary!="Transfer")Text(UiCopy.text(if(boundary=="Savings")"Savings"else"Savings withdrawal"),style=MaterialTheme.typography.labelMedium)
        }
        if(type in listOf("Expense","Income","Refund")) Choice("Category",category,categories.filter {it.group==if(type=="Income")"Income" else "Expense"}.map {it.name}) {category=it}
        if(type in SavingsTransfers.movementTypes)Field("Biaya admin · IDR",transferFee,{transferFee=it})
        Field(if(type in listOf("Borrow","Repay","Lend","Collect")) "Person / lender (same name for repayments)" else "Merchant or description",merchant,{merchant=it})
        if(type in listOf("Borrow","Repay","Lend","Collect")) Caption("Principal only. Record interest as a separate expense. Use the same person name to link repayments.")
        if(type=="Refund")Caption("Refunds explicitly reduce category spending in reports. Budget envelopes continue to track gross expenses. Use Income for an unlinked reimbursement.")
        DateField("Date",date){date=it}
        val paidLinked=linkedPlan!=null && bills.any {it.installmentId==linkedPlan.id && it.status=="Paid"}
        val canInstallment=!paidLinked && (type=="Borrow" || (type=="Expense" && accounts.find {it.id==account}?.type=="Credit"))
        if(canInstallment) {
            if(type=="Expense")Caption("Credit purchase · the expense is recorded today; installments become bills on their due dates.")
            Toggle("Pay in installments","Set the term, interest and payment account here",installmentOn){installmentOn=it}
            if(installmentOn)InstallmentFields(accounts,term,{term=it},installmentInterest,{installmentInterest=it},firstDue,{firstDue=it},payFrom,{payFrom=it},runCatching {Money.parse(amount)}.getOrDefault(0),interestMethod,{interestMethod=it},monthlyRate,{monthlyRate=it})
            if(linkedPlan!=null && !installmentOn)Caption("The existing plan remains. To remove it and its linked records, open the plan in Loans.")
        }
        if(paidLinked)TextButton({dismiss();vm.openLoanPlan(linkedPlan!!.id)}){Text(UiCopy.text("Adjust unpaid installments in Loans"))}
        TextButton({extra=!extra}) {Text(UiCopy.text(if(extra) "Fewer details" else "Notes & splits"))}
        if(extra) {Field("Notes",note,{note=it},false);if(type=="Expense") {Field("Category splits (optional)",splits,{splits=it},false);Caption("Format: Groceries|75000;Shopping|25000. Split amounts must equal the total.")};Row(verticalAlignment=Alignment.CenterVertically){Checkbox(allow,{allow=it});Text(UiCopy.text("Allow a possible duplicate"),fontSize=13.sp)}}
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){OutlinedButton(scan,Modifier.weight(1f)){Icon(ArqIcons.CameraAlt,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(UiCopy.text("Scan receipt"))};OutlinedButton(typeIt,Modifier.weight(1f)){Icon(ArqIcons.Edit,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(UiCopy.text("Type it"))}}
        ErrorText(error)
        SaveButton(if(canInstallment && installmentOn)"Save transaction & installments" else if(original==null) "Save transaction" else "Confirm & save") {
            runCatching {val e=(original?:Entry()).copy(type=type,amount=Money.parse(amount),account=account,destination=if(type in listOf("Transfer","Savings","Savings withdrawal","Loan payment")) destination else "",goalId=if(type in SavingsTransfers.movementTypes)goalId else "",merchant=merchant.trim(),category=Taxonomy.forEntry(category,type),transferFee=if(type in SavingsTransfers.movementTypes)Money.parse(transferFee) else 0,date=LocalDate.parse(date).toString(),note=note,splits=if(type=="Expense") splits else "");Finance.validate(e,accounts);require(allow||vm.entries.value.none {Finance.duplicate(e,it)}) {"Possible duplicate. Review the ledger or enable Allow a possible duplicate in details."};vm.save(e,allow,if(canInstallment && installmentOn)InstallmentDraft(term.toInt(),Money.parse(installmentInterest),LocalDate.parse(firstDue),payFrom,interestMethod,monthlyRate) else null) {vm.prefs.edit().putString("lastAccount",account).putString("lastCategory",category).apply();onSaved(e);dismiss()} }.onFailure {error=it.message?:"Check the amount and date"}
        }
        if(original!=null && entries.any {it.id==original.id}) {
            if(linkedPlan!=null)Caption("Deleting this purchase also deletes its installment plan and all related bills and payments.")
            TextButton({if(linkedPlan!=null){dismiss();vm.openLoanPlan(linkedPlan.id)}else confirmDelete=true}) {Text(UiCopy.text(if(linkedPlan!=null)"Delete through installment plan" else "Delete transaction"),color=MaterialTheme.colorScheme.error)}
        }
    }
    if(confirmDelete) AlertDialog(onDismissRequest={confirmDelete=false},title={Text(UiCopy.text("Delete this transaction?"))},text={Text(UiCopy.text("The balance will update. You can undo from Transactions."))},confirmButton={TextButton({vm.delete(original!!,dismiss);confirmDelete=false}){Text(UiCopy.text("Delete"))}},dismissButton={TextButton({confirmDelete=false}){Text(UiCopy.text("Keep"))}})
}

@Composable fun AccountDialog(vm:LedgerViewModel,dismiss:()->Unit,original:Account?=null) {
    var name by remember {mutableStateOf(original?.name.orEmpty())};var type by remember {mutableStateOf(original?.type?:"Bank")};var opening by remember {mutableStateOf(original?.opening?.let {Money.edit(kotlin.math.abs(it))}?:"0")};var error by remember {mutableStateOf<String?>(null)}
    var provider by remember {mutableStateOf(original?.provider.orEmpty())};var limit by remember {mutableStateOf(original?.creditLimit?.let(Money::edit)?:"0")};var kind by remember {mutableStateOf(original?.loanKind?:"Credit card")};var statement by remember {mutableStateOf(original?.statementDay?.takeIf {it>0}?.toString().orEmpty())};var due by remember {mutableStateOf(original?.dueDay?.takeIf {it>0}?.toString().orEmpty())}
    var more by remember {mutableStateOf(false)}
    var monthly by remember {mutableStateOf(original?.monthlyEnabled?:false)}
    var interest by remember {mutableStateOf(original?.annualRate?:"0")}
    var interestMode by remember {mutableStateOf(original?.interestMode?:"Daily annual")}
    var interestStart by remember {mutableStateOf(original?.interestStart?.takeIf {it.isNotBlank()}?:LocalDate.now().toString())}
    var included by remember {mutableStateOf(original?.included?:true)}
    var tax by remember {mutableStateOf(((original?.interestTaxBps?:0)/100.0).toString())}
    var admin by remember {mutableStateOf(original?.adminFee?.let(Money::edit)?:"0")}
    var card by remember {mutableStateOf(original?.cardFee?.let(Money::edit)?:"0")}
    var posting by remember {mutableStateOf(original?.nextPosting?.takeIf {it.isNotBlank()}?:LocalDate.now().plusMonths(1).withDayOfMonth(1).toString())}
    Form(if(original==null)"New account" else "Edit account",dismiss) {
        Field("Account name",name,{name=it});if(original==null)Choice("Type",type,listOf("Bank","Cash","E-wallet","Savings","Credit","Investment","Other")){type=it}
        Field(if(type=="Credit") "Outstanding debt · IDR" else "Opening balance · IDR",opening,{opening=it})
        if(type=="Credit") {
            Field("Provider",provider,{provider=it});Choice("Loan type",kind,listOf("Credit card","PayLater","Personal loan","Installment","Other")){kind=it}
            Field("Credit / spending limit · IDR",limit,{limit=it})
            Caption("Credit is a liability, never an asset. Purchases count as spending once; principal repayments do not.")
        } else Caption("Start with today's cleared balance. Record future income when received.")
        TextButton({more=!more}){Text(UiCopy.text(if(more)"Fewer details" else "More Details"),fontSize=12.sp)}
        if(more)Toggle("Include in net worth","Controls dashboard totals",included){included=it}
        if(more && type=="Credit") {Field("Statement day · 1–31",statement,{statement=it});Field("Payment due day · 1–31",due,{due=it});Caption("Purchases follow this statement cycle; due dates are the first configured day after closing.")}
        if(more && type in listOf("Bank","E-wallet","Savings")) {
            Toggle("Monthly interest & fees","Daily-balance interest and monthly account charges",monthly){monthly=it}
            if(monthly) {
                if(interestMode=="Legacy fixed") {Caption("Existing fixed interest: ${DisplayMoney.format(original?.monthlyInterest?:0)} monthly. Kept until you convert it.");TextButton({interestMode="Daily annual"}){Text(UiCopy.text("Use annual percentage"))}}
                else {Field("Annual savings interest · %",interest,{interest=it});DateField("Interest period starts",interestStart){interestStart=it}}
                Field("Interest tax · %",tax,{tax=it})
                Field("Monthly admin fee · IDR",admin,{admin=it});Field("Monthly card fee · IDR",card,{card=it})
                DateField("Next posting date",posting){posting=it}
                Caption("Interest sums daily closing balance × annual rate ÷ 365 (366 in leap years), from the period start through the day before posting. Tax and fees are Fees & Taxes. Missed postings catch up offline.")
            }
        }
        ErrorText(error);SaveButton(if(original==null)"Create account" else "Save account") {runCatching {
            require(name.isNotBlank()){ "Enter a name" };val statementDay=if(statement.isBlank())0 else statement.toInt();val dueDay=if(due.isBlank())0 else due.toInt();require(statementDay in 0..31 && dueDay in 0..31){"Use days between 1 and 31"}
            vm.save((original?:Account()).copy(name=name.trim(),type=type,opening=Money.parse(opening)*(if(type=="Credit")-1 else 1),provider=provider,creditLimit=Money.parse(limit),loanKind=kind,statementDay=statementDay,dueDay=dueDay,monthlyEnabled=monthly && type in listOf("Bank","E-wallet","Savings"),included=included,annualRate=CreditEngine.rate(interest).toPlainString(),interestStart=LocalDate.parse(interestStart).toString(),interestMode=interestMode,monthlyInterest=original?.monthlyInterest?:0,interestTaxBps=tax.replace(',','.').toBigDecimal().multiply(100.toBigDecimal()).intValueExact(),adminFee=Money.parse(admin),cardFee=Money.parse(card),nextPosting=posting,postingDay=if(original?.nextPosting==posting)original.postingDay else LocalDate.parse(posting).dayOfMonth),dismiss)
        }.onFailure {error=it.message}}
    }
}

@Composable fun BudgetDialog(vm:LedgerViewModel,original:Budget?,dismiss:()->Unit,initialMonth:java.time.YearMonth=java.time.YearMonth.now()) {
    val cats by vm.categories.collectAsState()
    var category by remember {mutableStateOf(original?.category?:"Food & Dining")}
    var amount by remember {mutableStateOf(original?.amount?.let(Money::edit).orEmpty())}
    var month by remember {mutableStateOf(java.time.YearMonth.parse(original?.month?:initialMonth.toString()))}
    var rollover by remember {mutableStateOf(original?.rollover?:false)};var error by remember {mutableStateOf<String?>(null)}
    Form(if(original==null) "Create a budget" else "Adjust budget",dismiss) {
        Caption("Allocation month")
        MonthPicker(month,(-6L..0L).map {java.time.YearMonth.now().plusMonths(it)}){month=it}
        Choice("Category",category,cats.filter {it.group=="Expense"}.map {it.name}){category=it}
        Field("Assigned · IDR",amount,{amount=it})
        if(original?.adjustment!=null && original.adjustment!=0L)Caption("Allocation moves this month: ${DisplayMoney.format(original.adjustment)}. These are separate from the amount above.")
        Row(verticalAlignment=Alignment.CenterVertically){Switch(rollover,{rollover=it});Spacer(Modifier.width(12.dp));Text(UiCopy.text("Roll remaining money forward"))}
        Caption("This allocation belongs to the selected month. Rollover carries its remaining balance, including overspending, into the next month. New monthly allocations add to that balance.")
        Caption("Budgets track gross expenses. Returned money does not increase your budget allocation automatically.")
        ErrorText(error)
        SaveButton {runCatching {vm.save((original?:Budget()).copy(category=category,amount=Money.parse(amount),rollover=rollover,month=month.toString()),dismiss)}.onFailure {error=it.message}}
        if(original!=null)TextButton({vm.remove(original);dismiss()}){Text(UiCopy.text("Remove this month's allocation"))}
    }
}
@Composable fun GoalDialog(vm:LedgerViewModel,original:Goal?,dismiss:()->Unit) {
    val accounts by vm.accounts.collectAsState();val savings=accounts.filter {it.type=="Savings"}
    var account by remember {mutableStateOf(original?.account.orEmpty())}
    var name by remember {mutableStateOf(original?.name.orEmpty())};var target by remember {mutableStateOf(original?.target?.let(Money::edit).orEmpty())};var saved by remember {mutableStateOf(original?.saved?.let(Money::edit)?:"0")};var due by remember {mutableStateOf(original?.due?:LocalDate.now().plusYears(1).toString())};var error by remember {mutableStateOf<String?>(null)}
    Form(if(original==null)"A new goal" else "Update goal",dismiss) {
        Field("What are you saving for?",name,{name=it});Choice("Savings account",accounts.find {it.id==account}?.name?:"Choose",savings.map {it.name}){n->account=savings.first {it.name==n}.id}
        Caption(if(savings.isEmpty())"Create a Savings account in Accounts first." else "Choosing this goal in a Savings transaction automatically selects this destination account. Changing it affects future contributions only.")
        Field("Target · IDR",target,{target=it});Field("Starting amount · IDR",saved,{saved=it});DateField("Target date",due){due=it}
        Caption("Starting amount preserves your existing progress. New linked savings contributions and withdrawals update it automatically.")
        ErrorText(error);SaveButton {runCatching {require(account.isNotEmpty()){ "Choose a savings account" };vm.save((original?:Goal()).copy(name=name,account=account,target=Money.parse(target),saved=Money.parse(saved),due=LocalDate.parse(due).toString()),dismiss)}.onFailure {error=it.message}}
        if(original!=null)TextButton({vm.remove(original);dismiss()}){Text(UiCopy.text("Remove goal"))}
    }
}

@Composable fun BillDialog(vm:LedgerViewModel,dismiss:()->Unit,original:Bill?=null) {
    if(original?.installmentId?.isNotEmpty()==true){InstallmentBillDialog(vm,original,dismiss);return}
    val hidden by vm.hidden.collectAsState()
    if(original?.status=="Paid"){Form("Paid bill",dismiss){Text(original.name);Text(visibleMoney(hidden,original.amount));Caption("Paid amount for ${original.due} is preserved. Edit an upcoming bill to change future prices.")};return}
    val accounts by vm.accounts.collectAsState();val cats by vm.categories.collectAsState();val context=androidx.compose.ui.platform.LocalContext.current
    var name by remember {mutableStateOf(original?.name.orEmpty())};var plan by remember {mutableStateOf(original?.plan.orEmpty())};var amount by remember {mutableStateOf(original?.amount?.let(Money::edit).orEmpty())};var account by remember {mutableStateOf(original?.account?:accounts.firstOrNull()?.id.orEmpty())};var category by remember {mutableStateOf(original?.category?:"Utilities & Bills")};var due by remember {mutableStateOf(original?.due?:LocalDate.now().plusDays(1).toString())};var recurrence by remember {mutableStateOf(if(original?.templateId?.isNotEmpty()==true)BillOccurrences.recurrence(vm.templates.value.firstOrNull {it.id==original.templateId},original.due) else original?.recurrence?:"Monthly")};var error by remember {mutableStateOf<String?>(null)};var actions by remember {mutableStateOf(false)};var confirmPay by remember {mutableStateOf(false)};var confirmErase by remember {mutableStateOf(false)}
    Form(if(original==null)"Plan a payment" else "Edit bill",dismiss) {
        Field("Service / provider",name,{name=it});Field("Subscription / plan",plan,{plan=it});Field("Amount · IDR",amount,{amount=it});DateField("Due date",due){due=it}
        Choice("Repeats",recurrence,listOf("Once","Weekly","Monthly","Yearly")){recurrence=it};Choice("Pay from",accounts.find {it.id==account}?.name?:"Choose",accounts.filter {original?.loanAccount.isNullOrEmpty() || it.type!="Credit"}.map {it.name}){n->account=accounts.first {it.name==n}.id};Choice("Category",category,cats.map {it.name}){category=it}
        Caption(if(original?.loanAccount.isNullOrEmpty())"A bill becomes an expense only when you record payment." else "This bill repays recorded loan principal; it does not create a second expense.")
        if(original?.templateId?.isNotEmpty()==true)Caption("Changes apply from this bill onward. Earlier paid amounts stay unchanged.")
        ErrorText(error);SaveButton("Save bill"){runCatching {val date=LocalDate.parse(due);vm.save((original?:Bill()).copy(name=name,plan=plan,amount=Money.parse(amount),account=account,category=category,due=date.toString(),recurrence=recurrence,anchor=date.dayOfMonth),dismiss)}.onFailure {error=it.message}}
        if(original!=null) {
            if(original.status=="Active")OutlinedButton({confirmPay=true},Modifier.fillMaxWidth()){Text(UiCopy.text("Record payment"))}
            TextButton({if(original.loanAccount.isNotEmpty()){dismiss();vm.openLoans()}else confirmErase=true}){Text(UiCopy.text(if(original.loanAccount.isNotEmpty())"Manage / delete in Loans" else "Delete bill schedule"))}
            TextButton({actions=!actions}){Text(UiCopy.text(if(actions)"Hide bill actions" else "More bill actions"))}
            if(actions){if(original.status=="Active"){TextButton({vm.skip(original);dismiss()}){Text(UiCopy.text("Skip this occurrence"))};TextButton({vm.save(original.copy(status="Paused"),dismiss)}){Text(UiCopy.text("Pause schedule"))}}else if(original.status=="Paused")TextButton({vm.save(original.copy(status="Active"),dismiss)}){Text(UiCopy.text("Resume schedule"))};TextButton({CalendarExport.insert(context,original)}){Text(UiCopy.text("Add to calendar"))}}
        }
    }
    if(confirmErase && original!=null)AlertDialog(onDismissRequest={confirmErase=false},title={Text(UiCopy.text("Delete bill schedule?"))},text={Text(UiCopy.text("Remove this schedule and its unpaid bills. Paid records remain in history."))},confirmButton={TextButton({vm.deleteBill(original,dismiss);confirmErase=false}){Text(UiCopy.text("Delete"))}},dismissButton={TextButton({confirmErase=false}){Text(UiCopy.text("Cancel"))}})
    if(confirmPay && original!=null)AlertDialog(onDismissRequest={confirmPay=false},title={Text(UiCopy.text("Record payment?"))},text={Text(UiCopy.text("Record ${visibleMoney(hidden,original.amount)} using the saved bill details. Save any edits before paying."))},confirmButton={TextButton({vm.pay(original);confirmPay=false;dismiss()}){Text(UiCopy.text("Confirm payment"))}},dismissButton={TextButton({confirmPay=false}){Text(UiCopy.text("Cancel"))}})
}
