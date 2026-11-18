package com.ledgerai.personal

import android.Manifest
import android.app.NotificationManager
import android.app.NotificationChannel
import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.After
import org.junit.Test
import org.junit.Rule
import org.junit.FixMethodOrder
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runners.MethodSorters
import java.io.File

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class CaptureUiTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private lateinit var vm:LedgerViewModel
    private lateinit var repo:CaptureRepository
    private val setup=object:ExternalResource(){override fun before(){
        val c=InstrumentationRegistry.getInstrumentation().targetContext;check(c.packageName=="com.ledgerai.personal.benchmark")
        c.getSharedPreferences("settings",0).edit().putBoolean("lock",false).putString("language","en").putBoolean("aiAutomaticInsights",false).putBoolean("arqAgentV2Enabled",true).putBoolean("autoCapture",false).putString("capturePrivacy","Generic").commit()
        if(Build.VERSION.SDK_INT>=33&&InstrumentationRegistry.getArguments().getString("denyPost")!="true")InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(c.packageName,Manifest.permission.POST_NOTIFICATIONS)
    }}
    @get:Rule val rules:RuleChain=RuleChain.outerRule(setup).around(compose)
    @After fun finishOwnedActivities(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val monitor=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
            androidx.test.runner.lifecycle.Stage.values().filter {it!=androidx.test.runner.lifecycle.Stage.DESTROYED}.forEach {stage->monitor.getActivitiesInStage(stage).toList().forEach {it.finish()}}
        }
    }
    private fun ready(){
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
        compose.waitUntil(15000){vm.ready.value}
        if(vm.accounts.value.isEmpty()){compose.runOnIdle {vm.demo()};compose.waitUntil(15000){vm.accounts.value.isNotEmpty()&&vm.entries.value.isNotEmpty()}}
        repo=CaptureRepository(vm.db);runBlocking {repo.clear()}
        compose.runOnIdle {UiCopy.set(compose.activity,"en");vm.hidden.value=false;vm.message.value=null}
        compose.activity.getSystemService(NotificationManager::class.java).cancelAll()
    }
    private fun seed():CaptureCandidate=runBlocking {
        val bank=vm.accounts.value.first {it.type=="Bank"}
        repo.dao.put(CaptureBinding("com.gojek.gopay",bank.id,referenceScope="qa",accountHint="QA funding"))
        repo.ingest(CapturedEvent("com.gojek.gopay",uid(),System.currentTimeMillis(),"Payment successful","QRIS payment Rp45.000 at QA Coffee ${uid().take(6)} Ref: TX${uid().take(8)} QA funding"))!!
    }
    private fun show(page:String){compose.runOnIdle {vm.requestedPage.value=page};compose.waitUntil(10000){compose.onAllNodesWithTag("v6-page-$page").fetchSemanticsNodes().isNotEmpty()};compose.waitForIdle()}
    private fun open(c:CaptureCandidate){show("Notifications");compose.waitUntil(5000){compose.onAllNodesWithTag("notice-capture:${c.id}").fetchSemanticsNodes().isNotEmpty()};compose.onNodeWithTag("notice-capture:${c.id}").performClick();compose.waitUntil(10000){compose.onAllNodesWithTag("transaction-amount-input").fetchSemanticsNodes().isNotEmpty()}}
    private fun shot(name:String){
        compose.waitForIdle();android.os.SystemClock.sleep(300)
        val bitmap=InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()!!
        val out=File(compose.activity.filesDir,"v032-ui").apply {mkdirs()}
        File(out,"$name.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
    }
    @Test fun aBellPrecedesVisibilityAndUnreadReadDoesNotApprove(){
        ready();val c=seed();show("Home")
        compose.onNodeWithTag("notification-unread-dot",useUnmergedTree=true).assertExists()
        val bell=compose.onNodeWithTag("notification-bell").fetchSemanticsNode().boundsInRoot
        val eye=compose.onNodeWithContentDescription("Hide amounts").fetchSemanticsNode().boundsInRoot
        Assert.assertTrue(bell.right<=eye.left+2);Assert.assertTrue(kotlin.math.abs(bell.center.y-eye.center.y)<2)
        shot("wallet-bell");compose.onNodeWithTag("notification-bell").performClick();compose.waitUntil(5000){compose.onAllNodesWithTag("notification-list").fetchSemanticsNodes().isNotEmpty()};shot("inbox")
        compose.onNodeWithTag("notice-capture:${c.id}").performClick()
        compose.waitUntil(10000){compose.onAllNodesWithTag("transaction-amount-input").fetchSemanticsNodes().isNotEmpty()}
        Assert.assertEquals(0L,runBlocking {repo.dao.notice("capture:${c.id}")!!.completedAt})
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitUntil(5000){compose.onAllNodesWithTag("transaction-amount-input").fetchSemanticsNodes().isEmpty()}
        compose.onNodeWithTag("notice-capture:${c.id}").assertIsDisplayed()
        Assert.assertEquals("NEEDS_REVIEW",runBlocking {repo.resolve(c.id)!!.state});Assert.assertNull(runBlocking {vm.db.ledger().entry(repo.entry(c).id)})
    }
    @Test fun bReviewEditsUseExistingEditorAndSaveOneRealEntry(){
        ready();val c=seed();val before=runBlocking {vm.db.ledger().currentEntries()};open(c)
        compose.onNodeWithTag("transaction-amount-input").performTextReplacement("46000")
        compose.onNodeWithText("Other Expense",substring=false).performScrollTo().performClick()
        compose.onNodeWithText("Food & Dining",substring=false).performClick()
        compose.onNodeWithText("Review transaction",substring=false).performClick()
        compose.waitUntil(10000){compose.onAllNodesWithText("Confirm & save",substring=false).fetchSemanticsNodes().isNotEmpty()};shot("confirm-review")
        compose.onNodeWithText("Confirm & save",substring=false).assertIsDisplayed()
        compose.onNodeWithText("Confirm & save",substring=false).performClick()
        compose.waitUntil(15000){runBlocking {repo.resolve(c.id)?.entryId?.isNotBlank()==true}}
        val stored=runBlocking {vm.db.ledger().entry(repo.entry(c).id)}!!
        Assert.assertEquals(4600000L,stored.amount);Assert.assertEquals("Food & Dining",stored.category);Assert.assertEquals(before.size+1,runBlocking {vm.db.ledger().currentEntries().size})
        show("Notifications");compose.onNodeWithText("Read",substring=false).performClick();compose.onNodeWithTag("notice-capture:${c.id}").performClick();compose.waitUntil(5000){compose.onAllNodesWithText("Adjust transaction",substring=false).fetchSemanticsNodes().isNotEmpty()};shot("saved-detection")
        Assert.assertEquals(before.size+1,runBlocking {vm.db.ledger().currentEntries().size})
    }
    @Test fun cRejectMovesToReadAndKeepsFinancialSnapshotEqual(){
        ready();val c=seed();val before=runBlocking {Backup.snapshot(vm)};open(c)
        compose.onNodeWithText("Reject detection",substring=false).performClick();compose.waitUntil(5000){runBlocking {repo.resolve(c.id)?.state=="REJECTED"}}
        show("Notifications")
        compose.onAllNodesWithTag("notice-capture:${c.id}").assertCountEquals(0)
        compose.onNodeWithText("Read",substring=false).performClick()
        compose.onNodeWithTag("notice-capture:${c.id}").assertIsDisplayed()
        Assert.assertTrue(runBlocking {repo.dao.notice("capture:${c.id}")!!.completedAt>0})
        Assert.assertEquals(before,runBlocking {Backup.snapshot(vm)})
    }
    @Test fun dNotificationDenialStillPersistsTheInbox(){
        ready();if(Build.VERSION.SDK_INT>=33&&InstrumentationRegistry.getArguments().getString("denyPost")!="true")InstrumentationRegistry.getInstrumentation().uiAutomation.revokeRuntimePermission(compose.activity.packageName,Manifest.permission.POST_NOTIFICATIONS)
        val c=seed();runBlocking {CaptureNotifications.publish(compose.activity,c.id)}
        Assert.assertNotNull(runBlocking {repo.dao.notice("capture:${c.id}")});Assert.assertTrue(compose.activity.getSystemService(NotificationManager::class.java).activeNotifications.none {it.tag=="capture:${c.id}"})
        show("Notifications");compose.onNodeWithTag("notice-capture:${c.id}").assertExists();shot("notifications-denied")
    }
    @Test fun eActualAndroidListenerAndPendingIntentShareOneCanonicalReview(){
        ready();val source="com.ledgerai.personal.capturefixture";val bank=vm.accounts.value.first {it.type=="Bank"}
        runBlocking {repo.dao.put(CaptureBinding(source,bank.id,accountHint="QA funding"))}
        vm.prefs.edit().putBoolean("autoCapture",true).putStringSet("captureSources",setOf(source)).commit()
        Assert.assertTrue("Owned QA listener permission must be granted by the host",CaptureSources.granted(compose.activity))
        val token=uid().take(8)
        val launch=Intent().setClassName(source,"$source.FixtureReceiver").putExtra("title","Payment successful").putExtra("text","QRIS payment Rp45.000 at QA Fixture Ref: QAT$token QA funding").putExtra("id",404)
        compose.activity.sendBroadcast(launch)
        compose.waitUntil(15000){runBlocking {repo.dao.page(50,0).isNotEmpty()}}
        val notice=runBlocking {repo.dao.page(50,0).single()};val c=runBlocking {repo.resolve(notice.target)}!!
        Assert.assertEquals(source,runBlocking {repo.dao.evidenceFor(c.id).single().source})
        val manager=compose.activity.getSystemService(NotificationManager::class.java)
        compose.waitUntil(10000){manager.activeNotifications.any {it.tag=="capture:${c.id}"}}
        val n=manager.activeNotifications.first {it.tag=="capture:${c.id}"}.notification
        Assert.assertFalse(n.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString().contains("45.000"))
        Assert.assertNotNull(n.publicVersion);Assert.assertEquals(1,n.actions.size)
        n.contentIntent.send()
        compose.waitUntil(10000){compose.onAllNodesWithTag("transaction-amount-input").fetchSemanticsNodes().isNotEmpty()}
        Assert.assertEquals(c.id,runBlocking {repo.dao.page(50,0).single().target});Assert.assertEquals(0L,runBlocking {repo.dao.notice(notice.id)!!.completedAt});Assert.assertNull(runBlocking {vm.db.ledger().entry(repo.entry(c).id)})
        shot("actual-listener-review")
    }
    @Test fun fDraftEditsSurviveActivityRecreation(){
        ready();val c=seed();open(c);compose.onNodeWithTag("transaction-amount-input").performTextReplacement("47000")
        compose.waitUntil(5000){runBlocking {repo.entry(repo.resolve(c.id)!!).amount==4700000L}}
        compose.activityRule.scenario.recreate()
        compose.waitUntil(10000){compose.onAllNodesWithTag("transaction-amount-input").fetchSemanticsNodes().isNotEmpty()}
        Assert.assertEquals(4700000L,runBlocking {CaptureRepository(vm.db).entry(CaptureRepository(vm.db).resolve(c.id)!!).amount});shot("restored-review")
    }
    @Test fun gAppLockGatesNotificationReview(){
        ready();val c=seed();compose.runOnIdle {vm.setting("lock",true)}
        compose.activity.startActivity(CaptureRoutes.intent(compose.activity,"capture:${c.id}"))
        compose.waitUntil(5000){compose.onAllNodesWithText("Welcome back.").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodesWithTag("transaction-amount-input").assertCountEquals(0)
        Assert.assertNull(runBlocking {vm.db.ledger().entry(repo.entry(c).id)});shot("locked-notification")
        compose.runOnIdle {vm.setting("lock",false)}
    }
    @Test fun hUnavailableNotificationHasAResolvedDestination(){
        ready();compose.activity.startActivity(CaptureRoutes.intent(compose.activity,"capture:missing-record"))
        compose.waitUntil(5000){compose.onAllNodesWithText("Notification unavailable",substring=false).fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodesWithTag("transaction-amount-input").assertCountEquals(0);shot("unavailable-notification")
    }
    @Test fun iReusedAndroidNotificationSlotRespectsDeliveredAndConcealedContent(){
        ready()
        val source="com.ledgerai.personal.capturefixture"
        val bank=vm.accounts.value.first {it.type=="Bank"}
        runBlocking {repo.dao.put(CaptureBinding(source,bank.id))}
        vm.prefs.edit().putBoolean("autoCapture",true).putStringSet("captureSources",setOf(source)).commit()
        val before=runBlocking {vm.db.ledger().currentEntries()}
        fun post(amount:String){
            compose.activity.sendBroadcast(Intent().setClassName(source,"$source.FixtureReceiver")
                .putExtra("title","Payment successful").putExtra("text","QRIS payment Rp${amount}.000 at QA Market")
                .putExtra("id",405))
        }
        post("45")
        compose.waitUntil(15000){runBlocking {repo.dao.page(50,0).isNotEmpty()}}
        val callbacksBeforeSecond=vm.prefs.getLong("captureLastCallbackAt",0)
        post("49")
        compose.waitUntil(15000){vm.prefs.getLong("captureLastCallbackAt",0)>callbacksBeforeSecond}
        compose.waitUntil(15000){runBlocking {repo.dao.allCandidates().size==2||repo.dao.page(50,0).any {it.category=="CAPTURE_BLOCKED"}}}
        val drafts=runBlocking {repo.dao.allCandidates().map(repo::entry)}
        val concealed=runBlocking {repo.dao.page(50,0).filter {it.category=="CAPTURE_BLOCKED"}}
        val status=android.os.Bundle()
        if(concealed.isEmpty()){
            Assert.assertEquals(setOf(4500000L,4900000L),drafts.map {it.amount}.toSet())
            Assert.assertEquals(2,runBlocking {repo.dao.page(50,0).size})
            status.putString("stockListenerOutcome","two unresolved candidates")
        }else{
            // The OS owns its redaction policy. This test never grants a bypass app-op.
            Assert.assertEquals(1,concealed.size)
            Assert.assertTrue(drafts.size<2&&drafts.all {it.amount in setOf(4500000L,4900000L)})
            status.putString("stockListenerOutcome","Android concealed content; one informational notice")
        }
        InstrumentationRegistry.getInstrumentation().sendStatus(2,status)
        Assert.assertEquals(before,runBlocking {vm.db.ledger().currentEntries()})
    }
    @Test fun zDisabledChannelCannotBreakTheDurableInbox(){
        ready();val c=seed();val manager=compose.activity.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CaptureNotifications.CHANNEL,"arq. Auto Capture",NotificationManager.IMPORTANCE_NONE))
        Assert.assertEquals(NotificationManager.IMPORTANCE_NONE,manager.getNotificationChannel(CaptureNotifications.CHANNEL).importance)
        runBlocking {CaptureNotifications.publish(compose.activity,c.id)}
        Assert.assertTrue(manager.activeNotifications.none {it.tag=="capture:${c.id}"});Assert.assertNotNull(runBlocking {repo.dao.notice("capture:${c.id}")})
    }
}
