package com.ledgerai.personal

import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import java.io.File
import kotlinx.coroutines.runBlocking

/** Owned emulator package only. Tests the actual private activity, not a flag in MainActivity. */
class QuickAskWidgetTest {
    private val compose=createAndroidComposeRule<QuickAskActivity>()
    private var previousLock=false
    private lateinit var ledger:LedgerViewModel
    private val settings=object:ExternalResource(){
        override fun before(){
            val context=InstrumentationRegistry.getInstrumentation().targetContext
            check(context.packageName=="com.ledgerai.personal.benchmark")
            val prefs=context.getSharedPreferences("settings",0);previousLock=prefs.getBoolean("lock",false)
            prefs.edit().putBoolean("lock",true).putBoolean("arqAgentV2Enabled",true).putBoolean("aiAutomaticInsights",false).putString("language","en").commit()
        }
        override fun after(){InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("settings",0).edit().putBoolean("lock",previousLock).commit()}
    }
    @get:Rule(order=0) val rules:RuleChain=RuleChain.outerRule(settings).around(compose)
    private fun vm():LedgerViewModel=ledger
    private fun ready(){
        compose.activityRule.scenario.onActivity {ledger=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm().ready.value&&vm().activeChatSessionId.isNotBlank()}
        if(vm().accounts.value.isEmpty()){compose.runOnIdle {vm().demo()};compose.waitUntil(10000){vm().accounts.value.any {it.type=="Bank"}}}
        compose.onNodeWithTag("ask-arq-fullscreen").assertExists()
        compose.waitUntil(10000){compose.onAllNodesWithTag("ask-chat-scroll").fetchSemanticsNodes().isNotEmpty()}
    }
    private fun write(bitmap:Bitmap,name:String){
        val folder=File(compose.activity.filesDir,"widget-qa").apply {mkdirs()}
        File(folder,"$name.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
    }

    @Test fun privateWidgetBypassesOnlyAppBiometricAndCannotNavigateOtherMenus(){
        ready();val context=compose.activity
        val info=context.packageManager.getActivityInfo(ComponentName(context,QuickAskActivity::class.java),0)
        val main=context.packageManager.getActivityInfo(ComponentName(context,MainActivity::class.java),0)
        Assert.assertFalse(info.exported);Assert.assertNotEquals(main.taskAffinity,info.taskAffinity)
        Assert.assertTrue(info.flags and android.content.pm.ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS!=0)
        Assert.assertTrue(context.getSharedPreferences("settings",0).getBoolean("lock",false))
        compose.onAllNodesWithTag("v6-dock").assertCountEquals(0)
        compose.onAllNodesWithContentDescription(UiCopy.key(R.string.ui_local_ai_d1c4d455)).assertCountEquals(0)
        compose.onAllNodesWithText("Welcome back.").assertCountEquals(0)
        compose.runOnIdle {vm().requestedPage.value="Settings"}
        compose.waitUntil(5000){vm().requestedPage.value==null&&vm().aiRequestError.value.isNotEmpty()}
        compose.onNodeWithTag("ask-arq-fullscreen").assertExists()
        compose.runOnIdle {vm().aiChat.value=listOf(AiChatMessage("arq.","Synthetic navigation result",viewPage="Accounts"))}
        compose.onAllNodesWithText(UiCopy.key(R.string.ui_view_eb22309a)).assertCountEquals(0)
        InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.let {write(it,"quick-ask-private")}
        ActivityScenario.launch<MainActivity>(Intent(context,MainActivity::class.java).putExtra("skipUnlock",true).putExtra("page","Assistant")).use {
            compose.waitUntil(5000){compose.onAllNodesWithText("Welcome back.").fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText("Welcome back.").assertIsDisplayed()
        }
        Assert.assertTrue(context.getSharedPreferences("settings",0).getBoolean("lock",false))
    }

    @Test fun backFinishesTheSeparateAssistantTask(){
        ready();compose.runOnUiThread {compose.activity.onBackPressedDispatcher.onBackPressed()}
        val end=android.os.SystemClock.elapsedRealtime()+5000
        while(compose.activityRule.scenario.state!=Lifecycle.State.DESTROYED&&android.os.SystemClock.elapsedRealtime()<end)android.os.SystemClock.sleep(50)
        Assert.assertEquals(Lifecycle.State.DESTROYED,compose.activityRule.scenario.state)
    }

    @Test fun sharedComposerHasEditableTranscriptCameraAndInAskFileImport(){
        ready();val before=runBlocking {vm().db.ledger().currentEntries()}
        // ASR result boundary: no microphone capture or model-quality claim is made here.
        compose.runOnIdle {vm().aiTranscriptDraft.value="Top up GoPay 110000 dari BCA admin 2500"}
        compose.onNodeWithTag("ask-message-input").assertTextContains("Top up GoPay 110000 dari BCA admin 2500")
        compose.onNodeWithTag("ask-message-input").performTextReplacement("Top up GoPay 110000 dari BCA admin 1500")
        compose.onNodeWithTag("ask-message-input").assertTextContains("admin 1500",substring=true)
        compose.onNodeWithTag("ask-message-input").performTextClearance()
        val voiceDescriptions=listOf(R.string.aiux_speech_start,R.string.aiux_speech_record_limited).map {UiCopy.key(it)}
        Assert.assertTrue(voiceDescriptions.any {compose.onAllNodesWithContentDescription(it).fetchSemanticsNodes().isNotEmpty()})
        compose.onNodeWithContentDescription(UiCopy.key(R.string.ui_scan_receipt_d6eb9adc)).assertIsEnabled()
        compose.onNodeWithContentDescription("Attach image or file").performClick()
        compose.onNodeWithText("Image",substring=false).assertExists()
        compose.onNodeWithText("Scan receipt",substring=false).assertExists()
        compose.onNodeWithText("CSV, Excel or PDF").performClick()
        compose.onNodeWithText("Import into Ask arq.").assertExists()
        compose.onAllNodesWithTag("v6-dock").assertCountEquals(0)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("ask-message-input").assertExists()
        Assert.assertEquals(before,runBlocking {vm().db.ledger().currentEntries()})
    }

    @Test fun textVoiceAndPhotoProposalsUseReviewedIdempotentWritesInTheSharedLedger(){
        ready();val before=runBlocking {vm().db.ledger().currentEntries()}
        val account=vm().accounts.value.first {it.type=="Bank"}
        val ids=mutableListOf<String>()
        try {
            for((index,source) in listOf("text","audio","photo").withIndex()){
                val id=uid();ids+=id
                val proposal=AiProposal(action="transaction",amount=(32900+index*1700).toString(),merchant="Widget $source QA $id",account=account.id,category="Food & Dining",date=java.time.LocalDate.now().toString(),requestId=id)
                // Real agent-output contract, not an inference mock or a claim about ASR/vision accuracy.
                compose.runOnIdle {vm().aiChat.value=listOf(AiChatMessage("You","Synthetic $source fixture"),AiChatMessage("arq.","",proposal))}
                val save=compose.onNodeWithText(UiCopy.text("Simpan transaksi"))
                compose.onNodeWithTag("ask-chat-scroll").performScrollToNode(hasText(UiCopy.text("Simpan transaksi")))
                save.assertIsEnabled()
                Assert.assertFalse(runBlocking {vm().db.ledger().currentEntries()}.any {it.id==id})
                save.performTouchInput {doubleClick()}
                compose.waitUntil(10000){vm().entries.value.any {it.id==id}}
                val rows=runBlocking {vm().db.ledger().currentEntries()}
                Assert.assertEquals(1,rows.count {it.id==id})
                Assert.assertEquals(Money.parse(proposal.amount),rows.single {it.id==id}.amount)
                Assert.assertEquals(account.id,rows.single {it.id==id}.account)
                // Re-displaying the same proposal cannot present another save action.
                compose.runOnIdle {vm().aiChat.value=listOf(AiChatMessage("arq.","",proposal))}
                compose.onAllNodesWithText(UiCopy.text("Simpan transaksi")).assertCountEquals(0)
                Assert.assertTrue(compose.activity.getSharedPreferences("settings",0).getBoolean("lock",false))
            }
        }finally {runBlocking {ids.forEach {vm().db.ledger().deleteEntry(it,true)}}}
        Assert.assertEquals(before,runBlocking {vm().db.ledger().currentEntries()})
    }

    @Test fun relatedTransactionOpensInsideAskAndReturnsWithoutUnlockingOtherMenus(){
        ready();val before=runBlocking {vm().db.ledger().currentEntries()};val entry=before.first {it.type=="Expense"}
        compose.runOnIdle {vm().openEntry(entry.id)}
        compose.onNodeWithText("Transaction details").assertExists()
        compose.onNodeWithText("Back to Ask arq.").performClick()
        compose.onNodeWithTag("ask-message-input").assertExists()
        compose.runOnIdle {vm().requestedPage.value="Accounts"}
        compose.waitUntil(5000){vm().requestedPage.value==null&&vm().aiRequestError.value.isNotBlank()}
        compose.onAllNodesWithText("All accounts").assertCountEquals(0)
        Assert.assertEquals(before,runBlocking {vm().db.ledger().currentEntries()})
    }

    @Test fun reviewedTransfersKeepTheirFeeAndAutomaticallyCreditSavings(){
        ready();val before=runBlocking {vm().db.ledger().currentEntries()}
        val source=vm().accounts.value.first {it.type=="Bank"}
        val targets=listOf(vm().accounts.value.first {it.type=="E-wallet"},vm().accounts.value.first {it.type=="Savings"})
        val ids=mutableListOf<String>()
        try {
            for(target in targets){
                val id=uid();ids+=id
                val proposal=AiProposal(action="transaction",type="Transfer",amount="110000",fee="2500",merchant="Widget transfer QA $id",account=source.id,destination=target.id,date=java.time.LocalDate.now().toString(),requestId=id)
                val prior=runBlocking {vm().db.ledger().currentEntries()}
                compose.runOnIdle {vm().aiChat.value=listOf(AiChatMessage("arq.","",proposal))}
                compose.onNodeWithTag("ask-chat-scroll").performScrollToNode(hasText(UiCopy.text("Simpan transaksi")))
                Assert.assertEquals(prior,runBlocking {vm().db.ledger().currentEntries()})
                compose.onNodeWithText(UiCopy.text("Simpan transaksi")).performClick()
                compose.waitUntil(10000){vm().entries.value.any {it.id==id}}
                val after=runBlocking {vm().db.ledger().currentEntries()}
                Assert.assertEquals(if(target.type=="Savings")"Savings"else"Transfer",after.single {it.id==id}.type)
                Assert.assertEquals(1,after.count {it.id=="transfer-fee-$id"})
                Assert.assertEquals(Money.parse("112500"),Finance.balance(source,prior)-Finance.balance(source,after))
                Assert.assertEquals(Money.parse("110000"),Finance.balance(target,after)-Finance.balance(target,prior))
            }
        }finally {runBlocking {ids.forEach {id->vm().db.ledger().deleteEntry(id,true);vm().db.ledger().deleteEntry("transfer-fee-$id",true)}}}
        Assert.assertEquals(before,runBlocking {vm().db.ledger().currentEntries()})
    }

    @Test fun widgetIsTwoByOnePassivePillWithSingleLineLabel(){
        ready();val context=compose.activity
        val component=ComponentName(context,AskArqWidget::class.java)
        val info=AppWidgetManager.getInstance(context).installedProviders.first {it.provider==component}
        Assert.assertEquals(2,info.targetCellWidth);Assert.assertEquals(1,info.targetCellHeight);Assert.assertEquals(0,info.updatePeriodMillis)
        Assert.assertEquals(QuickAskActivity::class.java.name,AskArqWidget.launchIntent(context).component?.className)
        Assert.assertTrue(AskArqWidget.launchIntent(context).flags and Intent.FLAG_ACTIVITY_CLEAR_TASK!=0)
        compose.runOnUiThread {
            for(width in listOf(160,200,280))for(height in listOf(48,72,96)){
                val root=AskArqWidget.views(context,7001,height).apply(context,FrameLayout(context))
                val density=context.resources.displayMetrics.density
                root.measure(View.MeasureSpec.makeMeasureSpec((width*density).toInt(),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec((height*density).toInt(),View.MeasureSpec.EXACTLY))
                root.layout(0,0,root.measuredWidth,root.measuredHeight)
                val label=root.findViewById<TextView>(R.id.widgetAskText)
                val logo=root.findViewById<ImageView>(R.id.widgetAskLogo)
                val ring=logo.parent as View
                Assert.assertEquals(.30f,logo.width/root.findViewById<View>(R.id.widgetAskPill).height.toFloat(),.04f)
                Assert.assertTrue(label.left-ring.right in 0..(8*density).toInt())
                Assert.assertEquals(ring.width/2f,logo.x+logo.width/2f,1f)
                Assert.assertEquals(ring.height/2f,logo.y+logo.height/2f,1f)
                Assert.assertEquals("Ask arq.",label.text.toString());Assert.assertEquals(1,label.maxLines)
                Assert.assertTrue(label.width>0);Assert.assertTrue(root.isClickable)
                val image=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888);root.draw(Canvas(image));write(image,"pill-$width-$height");image.recycle()
            }
        }
    }

    @Test fun logoAssetsHaveCenteredKeylinesAndNotificationUsesWhiteAlpha(){
        ready();val context=compose.activity
        fun render(id:Int,size:Int)=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888).apply {
            val drawable=requireNotNull(ContextCompat.getDrawable(context,id));drawable.setBounds(0,0,size,size);drawable.draw(Canvas(this))
        }
        fun bounds(bitmap:Bitmap):Rect {
            var left=bitmap.width;var right=0;var top=bitmap.height;var bottom=0
            for(y in 0 until bitmap.height)for(x in 0 until bitmap.width)if(android.graphics.Color.alpha(bitmap.getPixel(x,y))>32){left=minOf(left,x);right=maxOf(right,x+1);top=minOf(top,y);bottom=maxOf(bottom,y+1)}
            return Rect(left,top,right,bottom)
        }
        val foreground=render(R.drawable.ic_arq_foreground,108);val mono=render(R.drawable.ic_arq_monochrome,108);val notification=render(R.drawable.ic_arq_notification,24)
        val b=bounds(foreground);Assert.assertEquals(54f,b.exactCenterX(),1f);Assert.assertEquals(54f,b.exactCenterY(),1f);Assert.assertTrue(b.width() in 42..45)
        Assert.assertEquals(b,bounds(mono));val n=bounds(notification);Assert.assertEquals(12f,n.exactCenterX(),1f);Assert.assertEquals(12f,n.exactCenterY(),1f);Assert.assertTrue(n.width() in 19..22)
        for(y in 0 until 24)for(x in 0 until 24){val c=notification.getPixel(x,y);if(android.graphics.Color.alpha(c)>128)Assert.assertEquals(0xFFFFFF,c and 0xFFFFFF)}
        write(foreground,"launcher-foreground");write(mono,"launcher-monochrome");write(notification,"notification-alpha")
        foreground.recycle();mono.recycle();notification.recycle()
    }

    @Test fun boundedTaskNotificationUsesTheSharedNotificationLogo(){
        ready();val context=compose.activity
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS").use {descriptor->java.io.FileInputStream(descriptor.fileDescriptor).use {it.readBytes()}}
        val manager=context.getSystemService(NotificationManager::class.java)
        var cancelled=false;val lease=AiTaskService.begin(context,true){cancelled=true}
        try {
            compose.waitUntil(5000){manager.activeNotifications.any {it.id==7305}}
            val notification=manager.activeNotifications.first {it.id==7305}.notification
            Assert.assertEquals(R.drawable.ic_arq_notification,notification.smallIcon.resId)
            notification.contentIntent.send()
            compose.onNodeWithTag("ask-arq-fullscreen").assertExists()
            Assert.assertTrue(context.getSharedPreferences("settings",0).getBoolean("lock",false))
        }finally {AiTaskService.finish(context,lease)}
        compose.waitUntil(5000){!AiTaskService.running()}
        Assert.assertFalse(cancelled)
    }

    @Test fun userStartedWorkSurvivesStoppedActivityAndServiceStopsWhenDone(){
        ready();val release=kotlinx.coroutines.CompletableDeferred<Unit>();var completed=false
        fun waitFor(condition:()->Boolean){
            val end=android.os.SystemClock.elapsedRealtime()+5000
            while(!condition()&&android.os.SystemClock.elapsedRealtime()<end)android.os.SystemClock.sleep(25)
            Assert.assertTrue(condition())
        }
        try {
            compose.runOnIdle {vm().launchAiRequest {release.await();completed=true}}
            compose.waitUntil(5000){AiTaskService.running()&&vm().aiWorking.value}
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            Assert.assertTrue(vm().aiWorking.value);Assert.assertTrue(AiTaskService.active())
            Assert.assertFalse(vm().aiForeground.value)
            release.complete(Unit)
            waitFor {completed&&!vm().aiWorking.value&&!AiTaskService.running()}
        }finally {release.complete(Unit);vm().cancelAiRequest();compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)}
        Assert.assertFalse(AiTaskService.active())
    }
}
