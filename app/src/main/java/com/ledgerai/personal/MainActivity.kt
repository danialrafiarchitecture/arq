package com.ledgerai.personal

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.time.format.DateTimeFormatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer

class MainActivity:FragmentActivity() {
    private lateinit var vm:LedgerViewModel
    private var unlocked by mutableStateOf(false)
    private var backgroundAt=0L
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState); enableEdgeToEdge()
        vm=ViewModelProvider(this)[LedgerViewModel::class.java]
        setContent {
            val appearance by vm.appearance.collectAsState(); val dark=when(appearance) {"Dark"->true;"Light"->false;else->isSystemInDarkTheme()}; val lock by vm.locked.collectAsState()
            SideEffect {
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
    private fun unlock() {
        val prompt=BiometricPrompt(this,ContextCompat.getMainExecutor(this),object:BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult) { unlocked=true }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(arqText(R.string.aiux_unlock_title)).setSubtitle(arqText(R.string.aiux_unlock_body)).setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL).build())
    }
    override fun onStop() { super.onStop(); backgroundAt=System.currentTimeMillis(); if(::vm.isInitialized)vm.aiForeground.value=false; if(::vm.isInitialized&&!AiTaskService.active()){vm.ai.cancel();vm.run {vm.ai.release()}} }
    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus && ::vm.isInitialized) {
            val dark=when(vm.appearance.value){"Dark"->true;"Light"->false;else->resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES}
            androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark}
        }
    }
    override fun onStart() { super.onStart(); if(::vm.isInitialized){vm.aiForeground.value=true;vm.hidden.value=true;if(vm.ready.value)vm.run {DailyMaintenance.run(this@MainActivity,vm.db)}}; if(backgroundAt>0 && System.currentTimeMillis()-backgroundAt>60_000) unlocked=false }
}

val Mint=Color(0xFF5EC9A1)
val Coral=Color(0xFFF08070)
val Lavender=Color(0xFFF5CE08)
val ChartColors=listOf(Lavender,Mint,Color(0xFFEDB879),Color(0xFF82B7FA),Coral,Color(0xFFC495CF))
@Composable fun LedgerTheme(dark:Boolean,content:@Composable ()->Unit) {
    val colors=if(dark) darkColorScheme(primary=Lavender,onPrimary=Color.Black,background=Color.Black,surface=Color(0xFF171717),surfaceVariant=Color(0xFF262626),onBackground=Color(0xFFF5F5F2),onSurface=Color(0xFFF5F5F2),onSurfaceVariant=Color(0xFFADADAA),outline=Color(0xFF424242),secondaryContainer=Color(0xFF363636),secondary=Mint)
    else lightColorScheme(primary=Color(0xFF786200),onPrimary=Color.White,primaryContainer=Lavender,onPrimaryContainer=Color.Black,background=Color(0xFFF5F5F2),surface=Color.White,surfaceVariant=Color(0xFFEAEAE5),onBackground=Color(0xFF151515),onSurface=Color(0xFF151515),onSurfaceVariant=Color(0xFF62625E),outline=Color(0xFFCECEC8),secondaryContainer=Color(0xFFE0E0DA),secondary=Color(0xFF167859))
    val font=FontFamily(Font(R.font.sf_regular),Font(R.font.sf_medium,FontWeight.Medium),Font(R.font.sf_bold,FontWeight.Bold))
    val t=Typography()
    MaterialTheme(colorScheme=colors,typography=Typography(
        displayLarge=t.displayLarge.copy(fontFamily=font),displayMedium=t.displayMedium.copy(fontFamily=font),displaySmall=t.displaySmall.copy(fontFamily=font),
        headlineLarge=t.headlineLarge.copy(fontFamily=font),headlineMedium=t.headlineMedium.copy(fontFamily=font,fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold),headlineSmall=t.headlineSmall.copy(fontFamily=font),
        titleLarge=t.titleLarge.copy(fontFamily=font,fontSize=19.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),titleMedium=t.titleMedium.copy(fontFamily=font),titleSmall=t.titleSmall.copy(fontFamily=font),
        bodyLarge=t.bodyLarge.copy(fontFamily=font),bodyMedium=t.bodyMedium.copy(fontFamily=font,fontSize=14.sp,lineHeight=20.sp),bodySmall=t.bodySmall.copy(fontFamily=font,fontSize=13.sp,lineHeight=19.sp),
        labelLarge=t.labelLarge.copy(fontFamily=font),labelMedium=t.labelMedium.copy(fontFamily=font),labelSmall=t.labelSmall.copy(fontFamily=font)),content=content)
}

@Composable fun LedgerApp(vm:LedgerViewModel,initialPage:String="Home") {
    val accounts by vm.accounts.collectAsState(); val ready by vm.ready.collectAsState()
    val initialAssistant=vm.aiUxV2&&initialPage in listOf("Assistant","Scan")
    var history by rememberSaveable { mutableStateOf(listOf("Home").let {if(initialPage=="Home"||initialAssistant)it else it+initialPage}) }
    val page=history.last()
    var ask by androidx.compose.runtime.saveable.rememberSaveable {mutableStateOf(initialAssistant)}
    var startCamera by rememberSaveable {mutableStateOf(initialAssistant&&initialPage=="Scan")}
    val navigate:(String)->Unit={if(it=="Assistant"||it=="Scan"){startCamera=it=="Scan";ask=true}else if(it!=page)history=history+it}
    val requested by vm.requestedPage.collectAsState();LaunchedEffect(requested){requested?.let {navigate(it);vm.requestedPage.value=null}}
    var transactionType by remember {mutableStateOf("Expense")}
    var modal by remember { mutableStateOf("") }; var editing by remember { mutableStateOf<Entry?>(null) }
    BackHandler(history.size>1 && modal.isEmpty() && !ask) {history=history.dropLast(1)}
    val scroll=rememberScrollState()
    val opening=remember {Animatable(1f)}
    val context=androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(page){if(android.provider.Settings.Global.getFloat(context.contentResolver,android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f){opening.snapTo(.82f);opening.animateTo(1f,tween(ArqMotion.Enter,easing=androidx.compose.animation.core.FastOutSlowInEasing))}}
    val message by vm.message.collectAsState(); val snack=remember { SnackbarHostState() }
    LaunchedEffect(page) { scroll.scrollTo(0); snack.currentSnackbarData?.dismiss(); vm.message.value=null }
    LaunchedEffect(message) { if(modal.isEmpty()) message?.let { snack.showSnackbar(UiCopy.text(it)); vm.message.value=null } }
    val edit:(Entry)->Unit={ editing=it; modal="Transaction" }
    val requestedEntry by vm.requestedEntry.collectAsState();LaunchedEffect(requestedEntry,accounts){requestedEntry?.let {id->vm.entries.value.firstOrNull {it.id==id}?.let {edit(it);vm.requestedEntry.value=null}}}
    val requestedType by vm.requestedTransactionType.collectAsState();LaunchedEffect(requestedType){requestedType?.let {transactionType=it;editing=null;modal="Transaction";vm.requestedTransactionType.value=null}}
    val add:()->Unit={transactionType="Expense";editing=null; modal=if(accounts.isEmpty()) "Account" else "Transaction"}
    val keyboard=WindowInsets.ime.getBottom(LocalDensity.current)>0
    Scaffold(containerColor=MaterialTheme.colorScheme.background,snackbarHost={SnackbarHost(snack)},bottomBar={
        if((accounts.isNotEmpty() || page=="Settings") && !keyboard && page!="Search" && !ask) Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to MaterialTheme.colorScheme.background.copy(alpha=0f),.55f to MaterialTheme.colorScheme.background,.999f to MaterialTheme.colorScheme.background)).padding(top=72.dp).navigationBarsPadding().padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Surface(Modifier.weight(1f),shape=CircleShape,color=MaterialTheme.colorScheme.surface,shadowElevation=3.dp) {
                Row(Modifier.padding(5.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
                    val names=listOf("Home","Transactions","Insight","More")
                    val filled=listOf(ArqIcons.Home,ArqIcons.CurrencyExchange,ArqIcons.BarChart,ArqIcons.MoreHoriz)
                    val outline=listOf(ArqIcons.Home,ArqIcons.CurrencyExchange,ArqIcons.BarChart,ArqIcons.MoreHoriz)
                    names.forEachIndexed {i,name->val selected=page==name || (name=="More" && page !in names)
                        Column(Modifier.weight(1f).clip(CircleShape).clickable {history=if(name=="Home")listOf("Home") else listOf("Home",name)}.padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Icon(if(selected)filled[i] else outline[i],null,Modifier.size(23.dp),tint=if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(UiCopy.text(name),fontSize=10.sp,maxLines=1,color=if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            AiOrb({ask=true},Modifier.size(64.dp))
        }
    }) { inset ->
        Box(Modifier.fillMaxSize().graphicsLayer {alpha=opening.value;translationY=(1-opening.value)*10.dp.toPx()}.padding(top=if(ready && accounts.isEmpty() && page!="Settings")0.dp else inset.calculateTopPadding(),bottom=if(page=="Search")0.dp else (inset.calculateBottomPadding()-72.dp).coerceAtLeast(0.dp)),contentAlignment=Alignment.TopCenter) {
            if(ready && accounts.isEmpty() && page!="Settings") Onboarding({modal="Account"},{vm.demo()},{navigate("Settings")}) else if(page=="Search") TransactionSearch(vm,edit,{history=history.dropLast(1)}) else if(ready && page=="Transactions") LedgerScreen(vm,edit,{navigate("Search")},{navigate("Settings")},add,{ask=true}) else Column(Modifier.widthIn(max=650.dp).fillMaxWidth().verticalScroll(scroll).padding(horizontal=20.dp).padding(top=12.dp,bottom=90.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                if(history.size>1 && page !in listOf("Transactions","Insight","More")) TextButton({history=history.dropLast(1)}) {Icon(ArqIcons.ArrowBack,null);Text(UiCopy.key(R.string.ui_back_06301ea1))}
                if(page in listOf("Transactions","Insight","More")) BrandHeader {navigate("Settings")}
                if(!ready) { Text(UiCopy.key(R.string.ui_opening_your_encrypted_ledger_59232628)); LinearProgressIndicator(Modifier.fillMaxWidth()) }
                else if(accounts.isEmpty() && page!="Settings") Onboarding({modal="Account"},{vm.demo()},{navigate("Settings")})
                else {
                when(page) {
                    "Home" -> ArqHome(vm,navigate,edit,{modal=it})
                    "Transactions" -> LedgerScreen(vm,edit,{navigate("Search")},{navigate("Settings")},add,{ask=true})
                    "Monthly Budgets" -> BudgetScreen(vm,{modal="Budget"}){ask=true}
                    "Accounts" -> AccountsScreen(vm,{modal="Account"}){ask=true}
                    "Insight" -> ReportsScreen(vm){ask=true}
                    "Bills" -> BillsScreen(vm,{modal="Bill"}){ask=true}
                    "Goals" -> GoalsScreen(vm,{modal="Goal"}){ask=true}
                    "Calendar" -> CalendarScreen(vm,edit)
                    "Loans" -> DebtScreen(vm,edit){ask=true}
                    "Assistant" -> AssistantScreen(vm,{editing=it;modal="Transaction"})
                    "Settings" -> SettingsScreen(vm)
                    "Local AI" -> AiSettings(vm)
                    "Cashback" -> RewardsScreen(vm)
                    "Rules" -> RulesScreen(vm)
                    "Import" -> SmartImportScreen(vm)
                    "Scan" -> ImportScreen(vm,edit,true)
                    else -> ArqMore(vm,navigate)
                }}
            }
        }
    }
    if(ask)AskArq(vm,page,startCamera=startCamera){ask=false;startCamera=false}
    when(modal) {
        "Transaction" -> TransactionDialog(vm,editing,{modal=""},{modal="";navigate("Scan")},{modal="";navigate("Assistant")},initialType=transactionType)
        "Account" -> AccountDialog(vm,{modal=""})
        "Budget" -> BudgetDialog(vm,null,{modal=""})
        "Bill" -> BillDialog(vm,{modal=""})
        "Goal" -> GoalDialog(vm,null,{modal=""})
    }
    if(!vm.aiUxV2&&message!=null && modal.isNotEmpty()) AlertDialog(onDismissRequest={vm.message.value=null},title={Text(UiCopy.key(R.string.ui_please_check_this_entry_2542acae))},text={Text(UiCopy.text(message.orEmpty()))},confirmButton={TextButton({vm.message.value=null}){Text(UiCopy.key(R.string.ui_ok_2b2821ec))}})
}

@Composable fun PageTitle(title:String,subtitle:String,action:(@Composable ()->Unit)?=null) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(UiCopy.text(title),style=MaterialTheme.typography.headlineMedium,letterSpacing=(-.8).sp); Text(UiCopy.text(subtitle),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp) }; action?.invoke() }
}
@Composable fun Section(title:String,action:String?=null,onClick:()->Unit={}) { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Text(UiCopy.text(title),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis); if(action!=null) TextButton(onClick=onClick) {Text(UiCopy.text(action),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)} } }
@Composable fun Panel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) { Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,RoundedCornerShape(24.dp)).border(1.dp,MaterialTheme.colorScheme.outline.copy(alpha=.24f),RoundedCornerShape(24.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content) }
@Composable fun Caption(text:String) { Text(UiCopy.text(text),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
@Composable fun Empty(title:String,body:String) { Panel { Text(UiCopy.text(title),fontWeight=FontWeight.SemiBold); Caption(body) } }
@Composable fun categoryIcon(category:String):ImageVector=CategoryIcons.vector(category)
@Composable fun TileIcon(icon:ImageVector,color:Color=Lavender) { Box(Modifier.size(44.dp).background(color.copy(alpha=.13f),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center) { Icon(icon,null,Modifier.size(22.dp),tint=color) } }
@Composable fun EntryRow(entry:Entry,accounts:List<Account>,hidden:Boolean=false,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick=onClick).padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        TileIcon(categoryIcon(if(entry.type=="Transfer") "Transfer" else entry.category),if(entry.type in listOf("Income","Refund")) Mint else Lavender)
        Column(Modifier.weight(1f)) { Text(entry.merchant.ifBlank { entry.category },fontSize=14.sp,fontWeight=FontWeight.Medium,maxLines=2); Caption(if(entry.destination.isNotEmpty()) "${accounts.find {it.id==entry.account}?.name.orEmpty()} → ${accounts.find {it.id==entry.destination}?.name.orEmpty()} · ${UiCopy.text(entry.type)}" else "${accounts.find { it.id==entry.account }?.name.orEmpty()} · ${UiCopy.text(entry.category)}") }
        Text(UiCopy.text(if(hidden) "••••" else (if(entry.type in listOf("Income","Refund")) "+" else if(entry.destination.isNotEmpty()) "" else "−")+DisplayMoney.format(entry.amount)),fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=if(entry.type in listOf("Income","Refund")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface)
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
