package com.ledgerai.personal

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer

class MainActivity:FragmentActivity() {
    private lateinit var vm:LedgerViewModel
    private var unlocked by mutableStateOf(false)
    private var backgroundAt=0L
    private var wasBackgrounded=false
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState); enableEdgeToEdge()
        if(android.os.Build.VERSION.SDK_INT>=29)window.isNavigationBarContrastEnforced=false
        vm=ViewModelProvider(this)[LedgerViewModel::class.java]
        CaptureRoutes.target(intent)?.let {vm.requestedNotice.value=it}
        setContent {
            val appearance by vm.appearance.collectAsState(); val dark=when(appearance) {"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}; val lock by vm.locked.collectAsState()
            SideEffect {
                vm.memoryAuthenticated=unlocked
                androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).isAppearanceLightStatusBars=!dark
                androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).isAppearanceLightNavigationBars=!dark
            }
            LedgerTheme(dark) {
                CompositionLocalProvider(LocalFormFeedback provides if(vm.aiUxV2)FormFeedback(vm.actionError){vm.actionError.value=null;vm.message.value=null}else null) {
                    if(lock && !unlocked) LockScreen {unlock()} else LedgerApp(vm,intent.getStringExtra("page")?:"Home")
                }
            }
        }
    }
    override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);CaptureRoutes.target(intent)?.let {this.intent.putExtra(CaptureRoutes.EXTRA,it);vm.requestedNotice.value=it}}
    private fun unlock() {
        val prompt=BiometricPrompt(this,ContextCompat.getMainExecutor(this),object:BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult) { unlocked=true }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(arqText(R.string.aiux_unlock_title)).setSubtitle(arqText(R.string.aiux_unlock_body)).setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL).build())
    }
    override fun onStop() { super.onStop(); backgroundAt=System.currentTimeMillis(); wasBackgrounded=true; if(::vm.isInitialized)vm.aiForeground.value=false; if(::vm.isInitialized&&!AiTaskService.active()){vm.ai.cancel();vm.run {vm.ai.release()}} }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus && ::vm.isInitialized) {
            val dark=when(vm.appearance.value){"Dark"->true;"Light"->false;else->resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES}
            androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}
        }
    }
    override fun onStart() { super.onStart(); val now=System.currentTimeMillis(); if(::vm.isInitialized){vm.aiForeground.value=true;if(wasBackgrounded&&AutoHidePolicy.shouldHideOnStart(vm.hidden.value,backgroundAt,now))vm.hidden.value=true;if(vm.ready.value)vm.run {DailyMaintenance.run(this@MainActivity,vm.db)}}; CaptureRecovery.rebind(this); if(wasBackgrounded&&backgroundAt>0&&now-backgroundAt>60_000) unlocked=false; wasBackgrounded=false }
}

val Mint=Color(0xFF5EC9A1)
val Coral=Color(0xFFF08070)
val Lavender=Color(0xFFFBD102)
val ChartColors=listOf(Lavender,Mint,Color(0xFFEDB879),Color(0xFF82B7FA),Coral,Color(0xFFC495CF))
@Composable fun LedgerTheme(dark:Boolean,content:@Composable ()->Unit) {
    val colors=if(dark) darkColorScheme(primary=Lavender,onPrimary=Color.Black,background=Color.Black,surface=Color(0xFF0E0F0D),surfaceVariant=Color(0xFF161714),onBackground=Color(0xFFF4F4EF),onSurface=Color(0xFFF4F4EF),onSurfaceVariant=Color(0xFFA6A89F),outline=Color(0xFF232520),secondaryContainer=Color(0xFF363636),secondary=Color(0xFF91D6AC),error=Color(0xFFF2A18E),onError=Color(0xFF191A18))
    else lightColorScheme(primary=Color(0xFF806400),onPrimary=Color.White,primaryContainer=Lavender,onPrimaryContainer=Color.Black,background=Color(0xFFFAF8F4),surface=Color(0xFFF3F0EA),surfaceVariant=Color(0xFFEBE7DF),onBackground=Color(0xFF191A18),onSurface=Color(0xFF191A18),onSurfaceVariant=Color(0xFF53564D),outline=Color(0xFFDAD5CA),secondaryContainer=Color(0xFFE0E0DA),secondary=Color(0xFF347454),error=Color(0xFFB55642),onError=Color.White)
    val font=FontFamily(Font(R.font.inter_regular),Font(R.font.inter_medium,FontWeight.Medium),Font(R.font.inter_semibold,FontWeight.SemiBold),Font(R.font.inter_bold,FontWeight.Bold))
    val t=Typography()
    MaterialTheme(colorScheme=colors,typography=Typography(
        displayLarge=t.displayLarge.copy(fontFamily=font),displayMedium=t.displayMedium.copy(fontFamily=font),displaySmall=t.displaySmall.copy(fontFamily=font),
        headlineLarge=t.headlineLarge.copy(fontFamily=font),headlineMedium=t.headlineMedium.copy(fontFamily=font,fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold),headlineSmall=t.headlineSmall.copy(fontFamily=font),
        titleLarge=t.titleLarge.copy(fontFamily=font,fontSize=19.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),titleMedium=t.titleMedium.copy(fontFamily=font,fontSize=14.sp,lineHeight=20.sp),titleSmall=t.titleSmall.copy(fontFamily=font),
        bodyLarge=t.bodyLarge.copy(fontFamily=font,fontSize=13.sp,lineHeight=19.sp),bodyMedium=t.bodyMedium.copy(fontFamily=font,fontSize=14.sp,lineHeight=20.sp),bodySmall=t.bodySmall.copy(fontFamily=font,fontSize=13.sp,lineHeight=19.sp),
        labelLarge=t.labelLarge.copy(fontFamily=font,fontSize=12.sp,lineHeight=18.sp),labelMedium=t.labelMedium.copy(fontFamily=font),labelSmall=t.labelSmall.copy(fontFamily=font)),content={V6MotionPolicy {V6TouchTheme(content)}})
}

@Composable fun LedgerApp(vm:LedgerViewModel,initialPage:String="Home") {
    V6LedgerApp(vm,initialPage)
}

@Composable private fun V6LedgerApp(vm:LedgerViewModel,initialPage:String) {
    val accounts by vm.accounts.collectAsState();val entries by vm.entries.collectAsState();val ready by vm.ready.collectAsState()
    val initial=V6Navigation.canonical(initialPage)
    var history by rememberSaveable {mutableStateOf(if(initial in listOf("Home","Assistant","Scan"))listOf("Home")else listOf("Home",initial))}
    val page=history.last()
    var ask by rememberSaveable {mutableStateOf(initial in listOf("Assistant","Scan"))}
    var startCamera by rememberSaveable {mutableStateOf(initial=="Scan")}
    var accountId by rememberSaveable {mutableStateOf("")}
    var entryId by rememberSaveable {mutableStateOf("")}
    var transactionType by remember {mutableStateOf("Expense")}
    var incomingNotice by rememberSaveable {mutableStateOf("")}
    var modal by remember {mutableStateOf("")};var editing by remember {mutableStateOf<Entry?>(null)}
    var accountEditRequested by remember {mutableStateOf(false)}
    var newPlanRequested by remember {mutableStateOf(false)}
    var recorded by remember {mutableStateOf<Entry?>(null)}
    var linkedTarget by remember {mutableStateOf<AgentNavigationTarget?>(null)}
    val linkedBills by vm.bills.collectAsState()
    val linkedGoals by vm.goals.collectAsState()
    val navigate:(String)->Unit={raw->val route=V6Navigation.canonical(raw);if(route=="Add"){transactionType="Expense";editing=null;modal=if(accounts.isEmpty())"Account"else"Transaction"}else if(route in listOf("Assistant","Scan")){startCamera=route=="Scan";ask=true}else if(route!=page){history=if(route in V6Navigation.roots)listOf(route)else history+route}}
    val back:()->Unit={history=if(history.size>1)history.dropLast(1)else listOf("Home")}
    val edit:(Entry)->Unit={entry->if(entries.any {it.id==entry.id}){entryId=entry.id;navigate("Transaction")}else {editing=entry;modal="Transaction"}}
    val openAccount:(Account)->Unit={accountId=it.id;navigate("Account")}
    val add:()->Unit={transactionType="Expense";editing=null;modal=if(accounts.isEmpty())"Account"else"Transaction"}
    val agentTarget by vm.requestedAgentTarget.collectAsState()
    LaunchedEffect(agentTarget) {
        agentTarget?.let { target ->
            when(target.kind) {
                AgentTargetKind.ACCOUNT -> accounts.firstOrNull { it.id == target.id }?.let(openAccount)
                AgentTargetKind.BILL, AgentTargetKind.GOAL -> { navigate(target.kind.route); linkedTarget = target }
                else -> Unit
            }
            vm.requestedAgentTarget.value = null
        }
    }
    val noticeRequest by vm.requestedNotice.collectAsState();LaunchedEffect(noticeRequest){noticeRequest?.let {if(ask)vm.closeChatSession();ask=false;incomingNotice=it;navigate("Notifications");vm.requestedNotice.value=null}}
    val requested by vm.requestedPage.collectAsState();LaunchedEffect(requested){requested?.let {navigate(it);vm.requestedPage.value=null}}
    val requestedEntry by vm.requestedEntry.collectAsState();LaunchedEffect(requestedEntry,entries){requestedEntry?.let {id->entries.firstOrNull {it.id==id}?.let {entryId=id;if(history.lastOrNull()!="Transaction")history=history+"Transaction";vm.requestedEntry.value=null}}}
    val requestedType by vm.requestedTransactionType.collectAsState();LaunchedEffect(requestedType){requestedType?.let {transactionType=it;editing=null;modal="Transaction";vm.requestedTransactionType.value=null}}
    BackHandler(modal.isEmpty()&&!ask&&page!="Home"){back()}
    val message by vm.message.collectAsState();val snack=remember {SnackbarHostState()}
    LaunchedEffect(message){if(modal.isEmpty())message?.let {snack.showSnackbar(UiCopy.text(it));vm.message.value=null}}
    val keyboard=WindowInsets.ime.getBottom(LocalDensity.current)>0
    val screen=if(ask)"Assistant"else page
    val root=screen in V6Navigation.roots
    val statusInset=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomClearance=v6BottomClearance()
    val headerHeight=statusInset+64.dp
    val showDock=ready&&accounts.isNotEmpty()&&root&&!keyboard
    val footerHeight=if(showDock)bottomClearance+64.dp else bottomClearance
    // V6 positions its fading header/dock using the explicit system insets above.
    Box(Modifier.fillMaxSize()){
    V6PageTransition(screen,history.size){rendered->
        if(rendered=="Assistant")AskArq(vm,page,startCamera=startCamera,rootNavigation={route->ask=false;startCamera=false;navigate(route)},sharedDock=true){ask=false;startCamera=false}
        else {
            val page=rendered
            val root=page in V6Navigation.roots
            val scroll=rememberScrollState()
    Scaffold(containerColor=MaterialTheme.colorScheme.background,contentWindowInsets=WindowInsets(0),snackbarHost={SnackbarHost(snack,Modifier.padding(bottom=bottomClearance+if(showDock||page in listOf("Transactions","Search","Settings","Notifications"))80.dp else 16.dp).testTag("v6-snackbar"))}) { scaffoldInsets->
        Box(Modifier.fillMaxSize().consumeWindowInsets(scaffoldInsets).testTag("v6-page-$page"),contentAlignment=Alignment.TopCenter){
        CompositionLocalProvider(LocalV6InsideMenu provides V6Preferences.contains(page),LocalV6ContentInsets provides PaddingValues(top=headerHeight+34.dp,bottom=footerHeight),LocalV6PageSection provides when(page){"Transactions","Transaction"->v6Text("FLOW / TRANSAKSI","FLOW / TRANSACTIONS");"Accounts","Loans"->v6Text("POSISI KEUANGAN","FINANCIAL POSITION");"Monthly Budgets","Bills","Goals","Calendar"->"PLAN";"Features"->v6Text("SEMUA FITUR","ALL FEATURES");"Import"->"IMPORT";else->v6Text("PENGATURAN","SETTINGS")}) {
            if(!ready)V6LedgerLoading()
            else if(accounts.isEmpty()&&page !in listOf("Settings","Notifications","Auto Capture","Backup","Backup create","Backup restore","Export","Appearance","Privacy","Reminders","Budget method","Profile","About","Local AI","AI install","AI preferences","AI advanced","AI capabilities","AI benchmark","AI feedback","AI guide","AI memory"))Onboarding({modal="Account"},{vm.demo()},{navigate("Backup")})
            else Column(Modifier.widthIn(max=650.dp).fillMaxSize()){
                Box(Modifier.weight(1f)){
                    when(page){
                        "Transactions"->LedgerScreen(vm,edit,{navigate("Search")},{navigate("Settings")},add,{ask=true})
                        "Search"->TransactionSearch(vm,edit,back)
                        "Settings"->V6SettingsIndex(navigate)
                        "Notifications"->NotificationCenterScreen(vm,incomingNotice,{incomingNotice=""},navigate)
                        else->Column(Modifier.fillMaxSize().padding(bottom=footerHeight).v6FooterFade().verticalScroll(scroll).padding(horizontal=24.dp).padding(top=headerHeight+34.dp,bottom=48.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                            when(page){
                                "Home"->V6Wallet(vm,navigate,openAccount,edit,add,{ask=true})
                                "Insight"->V6Flow(vm,navigate){ask=true}
                                "Plan"->V6Plan(vm,navigate){ask=true}
                                "Features"->V6Features(navigate)
                                "Monthly Budgets"->BudgetScreen(vm,{modal="Budget"}){ask=true}
                                "Accounts"->V6Accounts(vm,{modal="Account"},openAccount){ask=true}
                                "Account"->accounts.firstOrNull {it.id==accountId}?.let {V6AccountDetail(vm,it,edit,accountEditRequested){accountEditRequested=false}}?:Empty(v6Text("Rekening tidak ditemukan","Account not found"),v6Text("Kembali ke daftar rekening.","Return to your accounts."))
                                "Transaction"->entries.firstOrNull {it.id==entryId}?.let {e->V6TransactionDetail(vm,e,{editing=e;modal="Transaction"},back)}?:Empty(v6Text("Transaksi tidak tersedia","Transaction unavailable"),v6Text("Catatan telah dihapus atau berubah.","The record was removed or changed."))
                                "Bills"->BillsScreen(vm,{modal="Bill"}){ask=true}
                                "Goals"->V6Goals(vm,{modal="Goal"}){ask=true}
                                "Calendar"->CalendarScreen(vm,edit)
                                "Loans"->DebtScreen(vm,edit,newPlanRequested,{newPlanRequested=false}){ask=true}
                                "Settings","Privacy","Backup create","Backup restore","Export","Reminders","Budget method","Profile","About"->SettingsScreen(vm,page)
                                "Auto Capture"->AutoCaptureSettings(vm)
                                "Appearance"->V6Appearance(vm)
                                "Backup"->V6BackupMenu(navigate)
                                "Local AI"->V6AiSettingsHome(vm,navigate)
                                "AI install","AI preferences","AI advanced","AI capabilities","AI benchmark","AI feedback"->AiSettings(vm,page)
                                "AI guide"->V6AiGuide(navigate)
                                "AI memory"->MemorySettings(vm)
                                "Cashback"->RewardsScreen(vm)
                                "Rules"->RulesScreen(vm)
                                "Merchant rules"->RulesScreen(vm,merchantRules=true)
                                "Category list"->RulesScreen(vm,categoryList=true)
                                "Import"->SmartImportScreen(vm)
                                else->V6Features(navigate)
                            }
                        }
                    }
                }
            }
        }
            if(ready&&(accounts.isNotEmpty()||page in listOf("Settings","Backup","Appearance","Privacy","Backup create","Backup restore","Export","Local AI"))){
                ArqAmbientBackdrop(page,Modifier.align(Alignment.TopCenter))
                V6EdgeFade(true,Modifier.align(Alignment.TopCenter).fillMaxWidth().height(headerHeight+34.dp))
                Box(Modifier.align(Alignment.TopCenter).widthIn(max=650.dp).fillMaxWidth().statusBarsPadding().padding(horizontal=if(root)24.dp else 12.dp).padding(top=26.dp)){
                    if(root){
                        val hidden by vm.hidden.collectAsState()
                        V6Brand(
                            actionIcon=when(page){"Insight"->CoolIcons.Search;"Plan"->if(hidden)CoolIcons.EyeOff else CoolIcons.Eye;else->CoolIcons.Settings},
                            actionLabel=when(page){"Insight"->UiCopy.text("Search transactions");"Plan"->v6Text(if(hidden)"Tampilkan nominal"else"Sembunyikan nominal",if(hidden)"Show amounts"else"Hide amounts");else->UiCopy.text("Settings")},
                            beforeAction=when(page){"Home"->{{V6WalletHeaderControls(vm)}};"Insight"->{{FlowReportExport(vm);V6MoneyVisibilityButton(vm)}};else->null},
                            actionModifier=if(page=="Plan")Modifier.semantics {stateDescription=if(hidden)"Hidden"else"Visible"} else Modifier
                        ){if(page=="Plan")vm.setting("hidden",!hidden) else navigate(when(page){"Insight"->"Search";else->"Settings"})}
                    }
                    else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        IconButton(back,Modifier.clip(CircleShape)){Icon(CoolIcons.Back,UiCopy.key(R.string.ui_back_06301ea1),tint=MaterialTheme.colorScheme.onBackground)}
                        Spacer(Modifier.weight(1f))
                        if(page in listOf("Transactions","Transaction","Accounts","Account","Monthly Budgets","Bills","Goals","Loans","Calendar","Search"))V6MoneyVisibilityButton(vm)
                        if(page=="Account")IconButton({accountEditRequested=true}){Icon(CoolIcons.Settings,UiCopy.text("Edit account"),tint=MaterialTheme.colorScheme.onBackground)}
                        if(page in listOf("Transactions","Accounts","Bills","Goals","Loans"))IconButton({when(page){"Transactions"->add();"Loans"->newPlanRequested=true;else->modal=when(page){"Accounts"->"Account";"Bills"->"Bill";else->"Goal"}}}){Icon(CoolIcons.Add,v6Text("Tambah","Add"),tint=MaterialTheme.colorScheme.onBackground)}
                    }
                }
            }
            if(showDock){
                V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(footerHeight+24.dp))
            }else if(ready&&page !in listOf("Transactions","Search","Settings","Notifications"))V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottomClearance+38.dp))
        }
    }

        }
    }
    if(showDock)Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal=16.dp).padding(bottom=bottomClearance),contentAlignment=Alignment.Center){V6Dock(screen){route->if(route=="Assistant"){ask=true;startCamera=false}else{if(ask)vm.closeChatSession();ask=false;startCamera=false;navigate(route)}}}
    val activeAi by vm.ai.activeTask.collectAsState()
    activeAi?.let { task ->
        val reduceMotion = LocalV6ReduceMotion.current
        val pulseAlpha = if (reduceMotion) 1f else {
            val transition = rememberInfiniteTransition(label = "ai active pulse")
            transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "ai active dot"
            ).value
        }
        val dark = MaterialTheme.colorScheme.background == Color.Black
        val pillBg = if (dark) Color(0xFF161714).copy(alpha = 0.96f) else Color(0xFFF7F4EE).copy(alpha = 0.97f)
        val pillBorder = Lavender.copy(alpha = if (dark) 0.42f else 0.55f)
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 10.dp, start = 20.dp, end = 20.dp)
                .widthIn(max = 420.dp)
                .testTag("v6-ai-active-pill"),
            shape = CircleShape,
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Lavender.copy(alpha = pulseAlpha))
                )
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (task.detail.isNotBlank()) {
                        Text(
                            text = task.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = {
                        vm.cancelAiRequest()
                        vm.ai.cancel()
                        vm.ai.endActivity()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Text(
                        text = v6Text("Hentikan", "Stop"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Coral
                    )
                }
            }
        }
    }
    }
    when(modal){
        "Transaction"->TransactionDialog(vm,editing,{modal=""},{modal="";navigate("Scan")},{modal="";navigate("Assistant")},onSaved={recorded=it},initialType=transactionType,expectedOriginal=editing?.takeIf {e->entries.any {it.id==e.id}})
        "Account"->AccountDialog(vm,{modal=""})
        "Budget"->BudgetDialog(vm,null,{modal=""})
        "Bill"->BillDialog(vm,{modal=""})
        "Goal"->GoalDialog(vm,null,{modal=""})
    }
    linkedTarget?.let { target ->
        when (target.kind) {
            AgentTargetKind.BILL -> linkedBills.firstOrNull { it.id == target.id }?.let { V6BillDetail(vm,it) { linkedTarget = null } }
            AgentTargetKind.GOAL -> linkedGoals.firstOrNull { it.id == target.id }?.let { GoalDialog(vm,it,{ linkedTarget = null }) }
            else -> Unit
        }
    }
    recorded?.let {entry->V6Recorded(entry,accounts,vm.hidden.value,{recorded=null}){recorded=null;vm.openEntry(entry.id)}}
    if(!vm.aiUxV2&&message!=null&&modal.isNotEmpty())AlertDialog(onDismissRequest={vm.message.value=null},title={Text(UiCopy.key(R.string.ui_please_check_this_entry_2542acae))},text={Text(UiCopy.text(message.orEmpty()))},confirmButton={TextButton({vm.message.value=null}){Text(UiCopy.key(R.string.ui_ok_2b2821ec))}})
}

@Composable fun PageTitle(title:String,subtitle:String,action:(@Composable ()->Unit)?=null) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){
        val section=if(LocalV6InsideMenu.current)""else LocalV6PageSection.current
        if(section.isNotBlank()){Text(section,fontSize=9.sp,letterSpacing=1.1.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Spacer(Modifier.height(12.dp))}
        Text(UiCopy.text(title),fontSize=if(LocalV6InsideMenu.current)24.sp else 29.sp,lineHeight=if(LocalV6InsideMenu.current)30.sp else 34.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.7).sp)
    };action?.invoke()}
}
@Composable fun Section(title:String,action:String?=null,onClick:()->Unit={}) { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Text(UiCopy.text(title),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis); if(action!=null) TextButton(onClick=onClick) {Text(UiCopy.text(action),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)} } }
@Composable fun Panel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    val dark=MaterialTheme.colorScheme.background==Color.Black
    val shape=RoundedCornerShape(24.dp)
    val borderBrush=if(dark)Brush.verticalGradient(0.0f to Color(0xFFFBD102).copy(alpha=.18f),0.28f to Color.White.copy(alpha=.10f),1.0f to Color.White.copy(alpha=.05f)) else Brush.verticalGradient(0.0f to Color.White.copy(alpha=.90f),0.28f to Color(0xFFE8CA4B).copy(alpha=.28f),1.0f to MaterialTheme.colorScheme.outline.copy(alpha=.75f))
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,shape).border(.5.dp,borderBrush,shape).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
}
@Composable fun Caption(text:String) { Text(UiCopy.text(text),fontSize=11.sp,lineHeight=17.sp,color=v6SummaryMuted(LocalV6SummaryTone.current)) }
@Composable fun Empty(title:String,body:String) { Panel { Text(UiCopy.text(title),fontWeight=FontWeight.SemiBold); Caption(body) } }
@Composable fun categoryIcon(category:String):ImageVector=CategoryIcons.vector(category)
@Composable fun TileIcon(icon:ImageVector,color:Color=Lavender) { Box(Modifier.size(44.dp).background(color.copy(alpha=.13f),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center) { Icon(icon,null,Modifier.size(22.dp),tint=color) } }
@Composable fun EntryRow(entry:Entry,accounts:List<Account>,hidden:Boolean=false,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick=onClick).padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        TileIcon(categoryIcon(if(entry.type=="Transfer") "Transfer" else entry.category),if(entry.type in listOf("Income","Refund")) Mint else Lavender)
        Column(Modifier.weight(1f)) { Text(entry.merchant.ifBlank { entry.category },fontSize=14.sp,fontWeight=FontWeight.Medium,maxLines=2); Caption(if(entry.destination.isNotEmpty()) "${accounts.find {it.id==entry.account}?.name.orEmpty()} → ${accounts.find {it.id==entry.destination}?.name.orEmpty()} · ${UiCopy.text(entry.type)}" else "${accounts.find { it.id==entry.account }?.name.orEmpty()} · ${UiCopy.text(entry.category)}") }
        Text(UiCopy.text(if(hidden) "••••" else (if(entry.type in listOf("Income","Refund")) "+" else if(entry.destination.isNotEmpty()) "" else "−")+DisplayMoney.format(entry.amount)),fontSize=13.sp,fontWeight=FontWeight.SemiBold,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"),color=if(entry.type in listOf("Income","Refund")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface)
    }
}
@Composable fun Metric(title:String,amount:Long,icon:ImageVector,color:Color,hidden:Boolean,modifier:Modifier) { Panel(modifier) { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {Icon(icon,null,Modifier.size(17.dp),tint=color);Caption(title)};Text(UiCopy.text(if(hidden) "••••" else DisplayMoney.format(amount)),fontSize=18.sp,fontWeight=FontWeight.SemiBold) } }
@Composable fun QuickAction(title:String,icon:ImageVector,action:()->Unit) { Column(Modifier.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {Surface(onClick=action,modifier=Modifier.size(70.dp),shape=CircleShape,color=MaterialTheme.colorScheme.surface,border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.3f))){Box(contentAlignment=Alignment.Center){Icon(icon,null,Modifier.size(28.dp),tint=MaterialTheme.colorScheme.onSurface)}};Text(UiCopy.text(title),fontSize=12.sp)} }

@Composable fun MoreScreen(navigate:(String)->Unit) {
    PageTitle(R.string.ui_your_money_toolkit_e94591bd,"Everything in one private place")
    listOf(Triple("Accounts","Balances & net worth",ArqIcons.AccountBalanceWallet),Triple("Bills","Subscriptions & upcoming payments",ArqIcons.Event),Triple("Goals","Make space for what matters",ArqIcons.Flag),Triple("Monthly Budgets","Your monthly spending plan",ArqIcons.DonutSmall),Triple("Calendar","Your month at a glance",ArqIcons.CalendarMonth),Triple("Loans","Borrowed, lent & repaid",ArqIcons.Handshake),Triple("Assistant","Offline natural-language entry",ArqIcons.AutoAwesome),Triple("Import","Scan receipts & review CSV files",ArqIcons.DocumentScanner),Triple("Rules","Your categories & local rules",ArqIcons.Rule),Triple("Settings","Appearance, privacy & backups",ArqIcons.Settings)).forEach { (title,sub,icon) ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {navigate(title)}.padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {TileIcon(icon);Column(Modifier.weight(1f)){Text(UiCopy.text(title),fontWeight=FontWeight.SemiBold);Caption(sub)};Icon(ArqIcons.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)}
    }
}
