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
    private fun ready(){compose.activityRule.scenario.onActivity {ledger=ViewModelProvider(it)[LedgerViewModel::class.java]};compose.waitUntil(15000){vm().ready.value};compose.onNodeWithTag("ask-arq-fullscreen").assertExists()}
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

    @Test fun widgetIsTwoByOnePassivePillWithSingleLineLabel(){
        ready();val context=compose.activity
        val component=ComponentName(context,AskArqWidget::class.java)
        val info=AppWidgetManager.getInstance(context).installedProviders.first {it.provider==component}
        Assert.assertEquals(2,info.targetCellWidth);Assert.assertEquals(1,info.targetCellHeight);Assert.assertEquals(0,info.updatePeriodMillis)
        Assert.assertEquals(QuickAskActivity::class.java.name,AskArqWidget.launchIntent(context).component?.className)
        Assert.assertTrue(AskArqWidget.launchIntent(context).flags and Intent.FLAG_ACTIVITY_CLEAR_TASK!=0)
        compose.runOnUiThread {
            for(width in listOf(160,200,280)){
                val root=AskArqWidget.views(context,7001).apply(context,FrameLayout(context))
                val density=context.resources.displayMetrics.density
                root.measure(View.MeasureSpec.makeMeasureSpec((width*density).toInt(),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec((72*density).toInt(),View.MeasureSpec.EXACTLY))
                root.layout(0,0,root.measuredWidth,root.measuredHeight)
                val label=root.findViewById<TextView>(R.id.widgetAskText)
                val logo=root.findViewById<ImageView>(R.id.widgetAskLogo)
                val ring=logo.parent as View
                Assert.assertEquals(22f,logo.width/density,.5f)
                Assert.assertEquals(ring.width/2f,logo.x+logo.width/2f,1f)
                Assert.assertEquals(ring.height/2f,logo.y+logo.height/2f,1f)
                Assert.assertEquals("Ask arq.",label.text.toString());Assert.assertEquals(1,label.maxLines)
                Assert.assertTrue(label.width>0);Assert.assertTrue(root.isClickable)
                val image=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888);root.draw(Canvas(image));write(image,"pill-$width");image.recycle()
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
}
