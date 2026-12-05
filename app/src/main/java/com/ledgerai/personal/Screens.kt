package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.*
import java.time.format.DateTimeFormatter

@Composable fun AccountsScreen(vm:LedgerViewModel,add:()->Unit,openAccount:((Account)->Unit)?=null,ask:()->Unit={}) {
    val accounts by vm.accounts.collectAsState();val tx by vm.entries.collectAsState();val hidden by vm.hidden.collectAsState();var accountEdit by remember {mutableStateOf<Account?>(null)};var selected by remember {mutableStateOf<Account?>(null)};var statement by remember {mutableStateOf("")};var statementDate by remember {mutableStateOf(LocalDate.now().toString())}
    PageTitle(R.string.ui_accounts_5e68d764,"The whole picture")
    val balanceMap=remember(accounts,tx){Finance.balances(accounts,tx)}
    val values=accounts.map {balanceMap[it.id]?:it.opening}
    val activityCounts=remember(accounts,tx){val counts=mutableMapOf<String,Int>();tx.forEach {e->counts[e.account]=(counts[e.account]?:0)+1;if(e.destination.isNotBlank() && e.destination!=e.account)counts[e.destination]=(counts[e.destination]?:0)+1};counts}
    GradientSummaryCard(R.string.ui_net_worth_371d8d00,hidden,{vm.setting("hidden",!hidden)}) {
        Text(visibleMoney(hidden,Finance.netWorth(accounts,tx)),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground)
        Text(UiCopy.text("Account assets ${visibleMoney(hidden,values.filter {it>0}.sum())} · Account liabilities ${visibleMoney(hidden,-values.filter {it<0}.sum())}"),fontSize=12.sp,color=HeroForeground)
    }

    CircleAdd(R.string.ui_create_account_7ea27285,add)
    var accountFilter by remember {mutableStateOf("All")}
    PillTabs(listOf("All")+accounts.map {it.type}.distinct(),accountFilter){accountFilter=it}
    accounts.filter {accountFilter=="All" || it.type==accountFilter}.forEach {a->
        Panel(Modifier.clip(RoundedCornerShape(24.dp)).clickable {if(openAccount!=null)openAccount(a)else selected=a;statement="";statementDate=vm.prefs.getString("reconcile-date-${a.id}",LocalDate.now().toString()).orEmpty()}) {
            Row(verticalAlignment=Alignment.CenterVertically){TileIcon(if(a.icon.isBlank()||a.icon.startsWith(BankCardCatalog.CUSTOM_PREFIX))ArqIcons.AccountBalanceWallet else CategoryIcons.vector(a.icon));Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(a.name,fontWeight=FontWeight.SemiBold);Caption("${a.type} · ${activityCounts[a.id]?:0} entries")};Text(UiCopy.text(if(hidden) "••••" else DisplayMoney.format(balanceMap[a.id]?:a.opening)),fontWeight=FontWeight.SemiBold)}
        }
    }
    accountEdit?.let {AccountDialog(vm,{accountEdit=null},it)}
    var reconciling by remember {mutableStateOf<Account?>(null)}
    reconciling?.let {ReconciliationSheet(vm,it){reconciling=null}}
    selected?.let {a->Form(a.name,{selected=null}){
        ContextualActionMenu(buildList {
            add(ContextualAction(R.string.ui_edit_account_abd8452f){accountEdit=a;selected=null})
            if(a.type!="Credit")add(ContextualAction(R.string.ui_reconcile_balance_48e89610){reconciling=a;selected=null})
        })
        AccountActivity(vm,a)
        if(!vm.aiUxV2) {var details by remember {mutableStateOf(false)};TextButton({details=!details}){Text(UiCopy.text(if(details)"Fewer details" else "More Details"))};if(details){TextButton({accountEdit=a;selected=null}){Text(UiCopy.key(R.string.ui_edit_account_details_ac80bf9e))};Caption("Opening ${visibleMoney(hidden,a.opening)} + money in − money out = ${visibleMoney(hidden,Finance.balance(a,tx))}. Internal transfers are included in account balances, not income or expenses.");Caption(R.string.ui_reconcile_a_bank_statement_choose_its_closing_date_and_enter_t_78fc873e);Field(R.string.ui_statement_date_yyyy_mm_dd_bdc52d2c,statementDate,{statementDate=it;vm.prefs.edit().putString("reconcile-date-${a.id}",it).apply()});Field(R.string.ui_statement_balance_idr_e906aafd,statement,{statement=it});val result=runCatching {val v=Money.parse(statement.removePrefix("-"))*(if(statement.startsWith('-')) -1 else 1);v-Finance.balance(a,tx,LocalDate.parse(statementDate))}.getOrNull();if(result!=null) Text(UiCopy.text("Difference: ${visibleMoney(hidden,result)}"),fontWeight=FontWeight.Bold);Caption(R.string.ui_no_balancing_entry_is_created_automatically_review_your_ledger_de0f9a0d)}}}}
}
@Composable fun GoalsScreen(vm:LedgerViewModel,add:()->Unit,ask:()->Unit={}) {
    val tx by vm.entries.collectAsState();val goals by vm.goals.collectAsState();var edit by remember {mutableStateOf<Goal?>(null)}
    PageTitle(R.string.ui_worth_saving_for_929a6497,"Small steps. Meaningful progress."){IconButton(add){Icon(ArqIcons.Add,UiCopy.key(R.string.ui_create_goal_9031102a))}}
    val hidden by vm.hidden.collectAsState()
    val saved=remember(goals,tx){goals.sumOf {Finance.goalSaved(it,tx,goals)}};val target=goals.sumOf {it.target}
    GradientSummaryCard(R.string.ui_goals_5c8521f2,hidden,{vm.setting("hidden",!hidden)}){Text(visibleMoney(hidden,saved),fontSize=30.sp,fontWeight=FontWeight.Bold,color=HeroForeground);Text(UiCopy.text("${goals.size} goals · ${visibleMoney(hidden,(target-saved).coerceAtLeast(0))} remaining"),color=HeroForeground,fontSize=12.sp)}

    if(goals.isEmpty()) Empty(R.string.ui_what_s_next_for_you_ec07d70d,"An emergency fund, a holiday, or something just for you. Tap + above to start.")
    goals.forEach {GoalCard(it.copy(saved=Finance.goalSaved(it,tx,goals)),hidden){edit=it}}
    edit?.let {GoalDialog(vm,it,{edit=null})}
}
@Composable fun GoalCard(goal:Goal,hidden:Boolean=false,click:()->Unit) {Panel(Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick=click)){Row(verticalAlignment=Alignment.CenterVertically){TileIcon(ArqIcons.Flag,Mint);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(goal.name,fontWeight=FontWeight.SemiBold);Caption("Target ${LocalDate.parse(goal.due).format(DateTimeFormatter.ofPattern("MMM yyyy").withLocale(UiCopy.locale))}")};Text(UiCopy.text("${if(goal.target>0)goal.saved*100/goal.target else 0}%"),fontWeight=FontWeight.Bold)};LinearProgressIndicator(progress={if(goal.target>0)(goal.saved.toFloat()/goal.target).coerceIn(0f,1f) else 0f},modifier=Modifier.fillMaxWidth().height(6.dp),color=Mint,trackColor=MaterialTheme.colorScheme.surfaceVariant);Caption("${visibleMoney(hidden,goal.saved)} of ${visibleMoney(hidden,goal.target)}");val months=java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.now(),YearMonth.from(LocalDate.parse(goal.due))).coerceAtLeast(1);Caption("${visibleMoney(hidden,((goal.target-goal.saved).coerceAtLeast(0)+months-1)/months)} / month to reach your target")}}

@Composable fun LegacyBillsScreen(vm:LedgerViewModel,add:()->Unit) {
    val bills by vm.bills.collectAsState();val payments by vm.entries.collectAsState();var selected by remember {mutableStateOf<Bill?>(null)}
    PageTitle(R.string.ui_bills_bee8a019,"Services, subscriptions & upcoming payments")
    val month=YearMonth.now();val paid=payments.filter {it.billId.isNotEmpty() && it.date.startsWith(month.toString())}.sumOf {it.amount}
    val unpaid=bills.sumOf {b->Finance.occurrences(b,month.atEndOfMonth()).count {YearMonth.from(it)==month}*b.amount}
    Panel {Caption(R.string.ui_this_month_s_bills_a19a3bd0);Text(DisplayMoney.format(paid+unpaid),fontSize=30.sp,fontWeight=FontWeight.Bold);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption("Paid ${DisplayMoney.format(paid)}");Caption("Unpaid ${DisplayMoney.format(unpaid)}")}}
    CircleAdd(R.string.ui_create_bill_2d365094,add)
    var categoryFilter by remember {mutableStateOf("All")}
    PillTabs(listOf("All")+bills.map {it.category}.distinct(),categoryFilter){categoryFilter=it}
    if(bills.isEmpty())Empty(R.string.ui_plan_what_s_next_e2389913,"Add a bill or subscription. Tap it any time to edit.")
    bills.filter {categoryFilter=="All" || it.category==categoryFilter}.forEach {bill->BillPill(bill){selected=bill}}
    val history=payments.filter {it.billId.isNotEmpty()}
    if(history.isNotEmpty()){Section(R.string.ui_payment_history_c8e5b037);Panel {history.take(30).forEach {e->Text(e.merchant,fontWeight=FontWeight.Medium);Caption("${e.date} · ${DisplayMoney.format(e.amount)} · ${e.type}")}}}
    selected?.let {BillDialog(vm,{selected=null},it)}
}

@Composable fun CalendarScreen(vm:LedgerViewModel,edit:(Entry)->Unit) {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    val tx by vm.entries.collectAsState();val bills by vm.bills.collectAsState();val accounts by vm.accounts.collectAsState();var month by remember {mutableStateOf(YearMonth.now())};var selected by remember {mutableStateOf(LocalDate.now())}
    var selectedBill by remember {mutableStateOf<Bill?>(null)}
    selectedBill?.let {V6BillDetail(vm,it){selectedBill=null}}
    val hidden by vm.hidden.collectAsState()
    var syncEnabled by remember {mutableStateOf(AndroidCalendarSync.isEnabled(context))}
    var syncPerm by remember {mutableStateOf(AndroidCalendarSync.hasPermission(context))}
    var syncStatus by remember {mutableStateOf("")}
    val calendarPermission=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()){grants->
        val ok=grants[android.Manifest.permission.READ_CALENDAR]==true && grants[android.Manifest.permission.WRITE_CALENDAR]==true
        syncPerm=ok
        if(ok){
            syncEnabled=true
            vm.prefs.edit().putBoolean(AndroidCalendarSync.PREF_ENABLED,true).apply()
            scope.launch {
                val res=AndroidCalendarSync.syncNow(context,bills)
                syncStatus=if(res.ok)v6Text("${res.syncedCount} jadwal tersinkron ke kalender \"arq.\"","${res.syncedCount} events synced to \"arq.\" calendar")else res.message
            }
        } else {
            syncStatus=v6Text("Izinkan akses kalender di Android.","Allow calendar access in Android settings.")
        }
    }
    PageTitle(UiCopy.text("Calendar"),"")
    Surface(
        shape=RoundedCornerShape(18.dp),
        color=MaterialTheme.colorScheme.surface,
        border=BorderStroke(.5.dp,MaterialTheme.colorScheme.outline.copy(alpha=.65f)),
        modifier=Modifier.fillMaxWidth()
    ){
        Row(Modifier.padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Icon(CoolIcons.Calendar,null,Modifier.size(18.dp),tint=if(syncEnabled&&syncPerm)Mint else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(v6Text("Sinkronisasi kalender HP","Phone calendar sync"),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                Text(
                    when {
                        syncStatus.isNotBlank()->syncStatus
                        syncEnabled&&syncPerm->v6Text("Aktif · kalender \"arq.\" (satu arah)","Active · \"arq.\" calendar (one-way)")
                        else->v6Text("Sinkronkan tagihan ke kalender bawaan HP","Sync upcoming bills to your phone calendar")
                    },
                    fontSize=11.sp,
                    color=MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton({
                if(!syncPerm)calendarPermission.launch(arrayOf(android.Manifest.permission.READ_CALENDAR,android.Manifest.permission.WRITE_CALENDAR))
                else {
                    if(!syncEnabled){syncEnabled=true;vm.prefs.edit().putBoolean(AndroidCalendarSync.PREF_ENABLED,true).apply()}
                    scope.launch {
                        val res=AndroidCalendarSync.syncNow(context,bills)
                        syncStatus=if(res.ok)v6Text("${res.syncedCount} jadwal tersinkron","${res.syncedCount} synced")else res.message
                    }
                }
            }){Text(v6Text(if(syncEnabled&&syncPerm)"Sinkronkan"else"Aktifkan",if(syncEnabled&&syncPerm)"Sync now"else"Enable"),fontSize=11.sp,fontWeight=FontWeight.SemiBold)}
        }
    }
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){MonthPicker(month,emptyList()){month=it;selected=it.atDay(1)}}
    Panel {Row {(if(UiCopy.language=="en")listOf("M","T","W","T","F","S","S")else listOf("S","S","R","K","J","S","M")).forEach {Text(it,Modifier.weight(1f),textAlign=TextAlign.Center,fontSize=11.sp,fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurfaceVariant)}};val offset=month.atDay(1).dayOfWeek.value-1;val count=((offset+month.lengthOfMonth()+6)/7)*7;(0 until count step 7).forEach {start->Row {repeat(7){col->val day=start+col-offset+1;Box(Modifier.weight(1f).height(50.dp),contentAlignment=Alignment.Center){if(day in 1..month.lengthOfMonth()){val date=month.atDay(day);val activity=tx.any {it.date==date.toString()};val due=bills.any {Finance.occurrences(it,month.atEndOfMonth()).contains(date)};val isSelected=selected==date;Column(Modifier.size(42.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if(isSelected)MaterialTheme.colorScheme.onBackground else Color.Transparent,androidx.compose.foundation.shape.CircleShape).clickable {selected=date},horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(day.toString(),fontSize=12.sp,fontWeight=if(isSelected)FontWeight.SemiBold else FontWeight.Normal,color=if(isSelected)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"));if(activity||due)Row(Modifier.padding(top=2.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){if(activity)Box(Modifier.size(4.dp).background(Mint,androidx.compose.foundation.shape.CircleShape));if(due)Box(Modifier.size(4.dp).background(Coral,androidx.compose.foundation.shape.CircleShape))}}}}}}}}
    Section(selected.format(DateTimeFormatter.ofPattern("d MMMM").withLocale(UiCopy.locale)))
    val rows=tx.filter {it.date==selected.toString()};if(rows.isEmpty())Caption(R.string.ui_no_recorded_transactions_on_this_day_b39d7044) else Panel {rows.forEach {EntryRow(it,accounts,hidden){edit(it)}}}
    bills.filter {Finance.occurrences(it,selected).contains(selected)}.forEach {b->BillPill(b,hidden){selectedBill=b}}
}

@Composable fun LegacyDebtScreen(vm:LedgerViewModel,edit:(Entry)->Unit) {
    val tx by vm.entries.collectAsState();val accounts by vm.accounts.collectAsState();val plans by vm.installments.collectAsState();val bills by vm.bills.collectAsState()
    val rows=tx.filter {it.type in listOf("Borrow","Repay","Lend","Collect")}
    var filter by remember {mutableStateOf("All")};var planning by remember {mutableStateOf<InstallmentPlan?>(null)};var cancelling by remember {mutableStateOf<InstallmentPlan?>(null)};var paying by remember {mutableStateOf<Bill?>(null)}
    PageTitle(R.string.ui_loans_0efc95ec,"Your repayments, clearly planned")
    PillTabs(listOf("All","Active","Settled"),filter){filter=it}
    fun visible(active:Boolean)=filter=="All" || if(active)filter=="Active" else filter=="Settled"
    accounts.filter {it.type=="Credit"}.forEach {a->
        val outstanding=(-Finance.balance(a,tx)).coerceAtLeast(0)
        val reserved=bills.filter {it.loanAccount==a.id && it.installmentId.isNotEmpty() && it.status=="Active"}.sumOf {it.principalAmount}
        if(visible(outstanding>0))Panel {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(a.name,fontWeight=FontWeight.Bold);TileIcon(ArqIcons.AccountBalance)}
            Caption("${a.provider} · ${a.loanKind}");Text(DisplayMoney.format(outstanding),fontSize=28.sp,fontWeight=FontWeight.Bold)
            Caption("Outstanding principal · ${DisplayMoney.format(reserved)} in installment plans")
            Caption("Limit ${DisplayMoney.format(a.creditLimit)} · available ${DisplayMoney.format((a.creditLimit-outstanding).coerceAtLeast(0))}")
            if(outstanding>reserved) {
                TextButton({planning=InstallmentPlan(name=a.name,loanAccount=a.id,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty(),principal=outstanding-reserved)}){Text(UiCopy.key(R.string.ui_plan_installments_e19a28ae))}
                TextButton({edit(Entry(type="Loan payment",amount=outstanding-reserved,destination=a.id,account=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty(),merchant=a.name))}){Text(UiCopy.key(R.string.ui_record_repayment_263e5b27))}
            }
        }
    }
    plans.forEach {plan->
        val parts=bills.filter {it.installmentId==plan.id};val active=parts.filter {it.status=="Active"};val paid=parts.filter {it.status=="Paid"}.sumOf {it.principalAmount}
        if(visible(active.isNotEmpty()))Panel {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(plan.name,fontWeight=FontWeight.Bold);TileIcon(ArqIcons.CalendarMonth)}
            Caption(if(active.isNotEmpty())"Active installment plan" else if(parts.any {it.status=="Cancelled"})"Closed · unpaid schedule cancelled" else "Settled")
            Text(DisplayMoney.format(active.sumOf {it.amount}),fontSize=28.sp,fontWeight=FontWeight.Bold)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Caption("Paid principal ${DisplayMoney.format(paid)}");Caption("Term ${plan.months} months")}
            LinearProgressIndicator(progress={(paid.toFloat()/plan.principal.coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth(),color=Lavender)
            Caption("Created ${plan.createdDate} · total interest ${DisplayMoney.format(plan.interest)}")
            val next=active.minByOrNull {it.due}
            if(next!=null){Caption("Next ${next.due} · ${DisplayMoney.format(next.amount)}");TextButton({paying=next}){Text(UiCopy.key(R.string.ui_review_next_payment_1b6a16c0))};TextButton({cancelling=plan}){Text(UiCopy.key(R.string.ui_cancel_unpaid_plan_8684e74a))}}
        }
    }
    rows.groupBy {it.merchant.trim().lowercase()}.forEach {(_,items)->
        val owe=items.sumOf {when(it.type){"Borrow"->it.amount;"Repay"->-it.amount;else->0L}};val owed=items.sumOf {when(it.type){"Lend"->it.amount;"Collect"->-it.amount;else->0L}}
        val name=items.first().merchant;val reserved=bills.filter {it.status=="Active" && plans.any {p->p.id==it.installmentId && p.counterparty.equals(name.trim(),true)}}.sumOf {it.principalAmount}
        if(visible(owe>0 || owed>0))Panel {Text(UiCopy.text(name),fontWeight=FontWeight.SemiBold);Caption("You owe ${DisplayMoney.format(owe)} · Owed to you ${DisplayMoney.format(owed)}")
            if(owe>reserved)TextButton({planning=InstallmentPlan(name=name,counterparty=name.trim(),principal=owe-reserved,sourceAccount=accounts.firstOrNull {it.type!="Credit"}?.id.orEmpty())}){Text(UiCopy.key(R.string.ui_plan_installments_e19a28ae))}
            items.take(5).forEach {EntryRow(it,accounts){edit(it)}}
        }
    }
    if(rows.isEmpty() && accounts.none {it.type=="Credit"})Empty(R.string.ui_nothing_owed_nothing_pending_dc62def4,"Add a credit account or record a Borrow transaction to get started.")
    planning?.let {InstallmentDialog(vm,it){planning=null}};paying?.let {InstallmentBillDialog(vm,it){paying=null}}
    cancelling?.let {plan->AlertDialog(onDismissRequest={cancelling=null},title={Text(UiCopy.key(R.string.ui_cancel_unpaid_installments_7cd08979))},text={Text(UiCopy.key(R.string.ui_paid_history_stays_remaining_principal_is_still_owed_and_can_b_e3f7c2f5))},confirmButton={TextButton({vm.cancelInstallment(plan){cancelling=null}}){Text(UiCopy.key(R.string.ui_cancel_unpaid_plan_8684e74a))}},dismissButton={TextButton({cancelling=null}){Text(UiCopy.key(R.string.ui_keep_plan_bb52375b))}})}
}
@Composable fun AssistantScreen(vm:LedgerViewModel,review:(Entry)->Unit) {
    val accounts by vm.accounts.collectAsState();val rules by vm.rules.collectAsState();val text by vm.naturalDraft.collectAsState();var error by remember {mutableStateOf<String?>(null)}
    PageTitle(R.string.ui_just_put_it_into_words_b08fc87a,"Private, on-device quick entry")
    Panel {TileIcon(ArqIcons.AutoAwesome);Text(UiCopy.key(R.string.ui_what_happened_today_b35d6a1b),fontSize=22.sp,fontWeight=FontWeight.SemiBold);Caption(R.string.ui_try_spent_65k_on_lunch_using_bca_or_moved_500k_from_bca_to_gop_c363df04);Field(R.string.ui_describe_a_transaction_eb74c3bd,text,{vm.naturalDraft.value=it},false);ErrorText(error);SaveButton(R.string.ui_review_transaction_19305b0c){runCatching {review(Finance.natural(text,accounts,rules))}.onFailure {error=it.message}}}
    Caption(R.string.ui_review_amounts_accounts_dates_and_categories_before_saving_not_61126e66)
}

@Composable fun LegacyRulesScreen(vm:LedgerViewModel) {
    val rules by vm.rules.collectAsState();val cats by vm.categories.collectAsState();var match by remember {mutableStateOf("")};var category by remember {mutableStateOf("Other")};var newCategory by remember {mutableStateOf("")};var allowSimilar by remember {mutableStateOf(false)}
    PageTitle(R.string.ui_rules_f5687f73,"Automatically suggest the right category")
    Panel {Text(UiCopy.key(R.string.ui_how_a_rule_works_c559abac),fontWeight=FontWeight.Bold);Text(UiCopy.key(R.string.ui_if_a_receipt_or_type_it_description_contains_your_word_arq_sug_c58d77fb));Caption(R.string.ui_example_contains_spotify_suggests_entertainment_d36005d9);Caption(R.string.ui_use_a_specific_merchant_name_not_broad_words_such_as_shop_matc_ce4931e9);Caption(R.string.ui_rules_apply_to_new_receipt_and_type_it_suggestions_they_do_not_b2da605f)}

    Panel {Text(UiCopy.key(R.string.ui_create_a_merchant_rule_76e3858d),fontWeight=FontWeight.SemiBold);Field(R.string.ui_if_description_contains_1970c6ba,match,{match=it});Choice(R.string.ui_use_category_f4604c5b,category,cats.map {it.name}){category=it};SaveButton(R.string.ui_add_rule_f6becba1){vm.save(Rule(contains=match,category=category)){match=""}};Caption(R.string.ui_first_matching_user_rule_wins_then_built_in_keywords_rules_app_a4c65308)}
    rules.forEach {r->Panel {Text(UiCopy.text("“${r.contains}” → ${r.category}"));TextButton({vm.remove(r)}){Text(UiCopy.key(R.string.ui_remove_rule_eee95327))}}}
    Section(R.string.ui_categories_6ba95bb5);Panel {Field(R.string.ui_new_category_3ec72eb2,newCategory,{newCategory=it});TextButton({vm.category(newCategory,allowSimilar)}){Text(UiCopy.key(R.string.ui_add_category_50f039e7))};Toggle(R.string.ui_allow_a_similar_name_e5b4508b,"Exact duplicates remain blocked",allowSimilar){allowSimilar=it};Caption(cats.joinToString(" · "){it.name})}
}
