package com.ledgerai.personal

import android.os.Build
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.room.withTransaction
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Host-controlled two-phase upgrade proof. Never permitted on a physical primary install. */
class V6ReleaseUpgradeTest {
    private fun context()=InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName=="com.ledgerai.personal")
        check(Build.HARDWARE in setOf("ranchu","goldfish")||Build.FINGERPRINT.contains("generic")){"Production-package upgrade QA is emulator-only"}
    }
    private fun waitFor(condition:()->Boolean){
        val end=android.os.SystemClock.elapsedRealtime()+15000
        while(!condition()&&android.os.SystemClock.elapsedRealtime()<end)android.os.SystemClock.sleep(25)
        assertTrue(condition())
    }
    private fun canonical(snapshot:Snapshot):String {
        val json=Gson().toJsonTree(snapshot).asJsonObject
        if (json.getAsJsonArray("upcomingBudgetPlans")?.size() == 0) json.remove("upcomingBudgetPlans")
        json.entrySet().toList().forEach {(key,value)->if(value.isJsonArray){
            val sorted=com.google.gson.JsonArray()
            value.asJsonArray.sortedBy {it.toString()}.forEach {sorted.add(it)};json.add(key,sorted)
        }}
        return json.toString()
    }
    @Test fun prepareSyntheticBaselineOnPreviousRelease(){
        val context=context()
        val info=context.packageManager.getPackageInfo(context.packageName,0)
        assertTrue("Use a previously delivered release",info.longVersionCode in setOf(20L,21L,22L,23L,24L,25L,26L,27L,28L,29L,30L,31L))
        context.getSharedPreferences("settings",0).edit().putBoolean("lock",false).putBoolean("aiAutomaticInsights",false).commit()
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel;scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            waitFor {vm.ready.value}
            assertTrue("The old release must be a fresh emulator install",vm.accounts.value.isEmpty())
            scenario.onActivity {vm.demo()};waitFor {vm.accounts.value.isNotEmpty()&&vm.entries.value.isNotEmpty()}
            // demo() inserts legacy fixture aliases after startup initialization. Settle them
            // with the OLD APK's own existing initializer before freezing an upgrade baseline.
            val snapshot=runBlocking {
                val original=Backup.snapshot(vm)
                vm.db.withTransaction {Taxonomy.initialize(vm.db.ledger())}
                // Freeze the same recurring-bill representation a subsequent daily launch reads.
                if (info.longVersionCode == 29L) ScheduledFinance.postDue(vm.db)
                val settled=Backup.snapshot(vm)
                assertEquals(original.entries.sortedBy {it.id},settled.entries.sortedBy {it.id})
                assertEquals(original.budgets.sumOf {it.amount},settled.budgets.sumOf {it.amount})
                original.budgets.forEach {row->assertTrue(settled.budgets.any {it.id==row.id}||settled.histories.any {it.planId=="taxonomy"&&it.payload.contains(row.id)})}
                if(info.longVersionCode==26L){
                    // Both rows were marked seen by v0.3.2. Only the second is actually terminal.
                    val sql=vm.db.openHelper.writableDatabase
                    val now=System.currentTimeMillis()
                    sql.execSQL("INSERT INTO capture_candidates VALUES ('upgrade-pending','NEEDS_REVIEW','{}','IDR','',0,'','',?,?,1,0)",arrayOf(now,now))
                    sql.execSQL("INSERT INTO capture_candidates VALUES ('upgrade-rejected','REJECTED','{}','IDR','',1,'','',?,?,1,0)",arrayOf(now,now))
                    for((id,state) in listOf("upgrade-pending" to "NEEDS_REVIEW","upgrade-rejected" to "REJECTED")){
                        sql.execSQL("INSERT INTO app_notifications VALUES (?,'AUTO_CAPTURE',?,'','',?,1,?,?,?,'')",arrayOf("capture:$id",id,state,now,now,now))
                    }
                    File(context.filesDir,"v033-notice-migration-fixture").writeText("schema11")
                }
                if(info.longVersionCode==29L) {
                    val category=vm.db.ledger().currentCategories().first { it.group=="Expense" && !it.archived }
                    val month=java.time.YearMonth.now().plusMonths(1).toString()
                    val originalRow=vm.db.ledger().currentBudgets().firstOrNull { it.month==month && it.category==category.name }
                    val review=BudgetPlanProposal(month,listOf(BudgetPlanLine(category.key,category.name,1234,originalRow)))
                    val repo=BudgetPlanRepository(vm.db)
                    val draft=repo.stage("rc3-upgrade-plan",review,true)
                    assertEquals("APPROVED_UPCOMING",repo.approve(draft.id,draft.version,mapOf(category.key to 1234L),true).state)
                    val chat="rc3-upgrade-chat"
                    vm.db.agentState().putSession(StoredChatSession(chat,"Synthetic",1L,1L,"saved"))
                    vm.db.agentState().putMessage(StoredChatMessage("fixture-message",chat,0,"""{"role":"You","text":"Synthetic previous release note","id":"fixture-message"}"""))
                    File(context.filesDir,"rc3-upgrade-fixture").writeText("schema13")
                    return@runBlocking Backup.snapshot(vm)
                }
                settled
            }
            File(context.filesDir,"v6-upgrade-baseline.json").writeText(canonical(snapshot))
            File(context.getExternalFilesDir(null),"models/qa-upgrade-sentinel.txt").apply {parentFile!!.mkdirs();writeText("Owned synthetic model-directory preservation marker")}
            context.getSharedPreferences("settings",0).edit().putString("language","id").putBoolean("moneyDecimals",false).commit()
            assertTrue(snapshot.accounts.isNotEmpty());assertTrue(snapshot.entries.isNotEmpty())
        }
    }
    @Test fun verifyCandidateRetainsEntireSnapshotPreferencesAndModelDirectory(){
        val context=context();val info=context.packageManager.getPackageInfo(context.packageName,0)
        assertEquals(35L,info.longVersionCode);assertEquals("0.4.0-rc8",info.versionName)
        assertFalse(context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE!=0)
        val certificate=context.packageManager.getPackageInfo(context.packageName,android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners.single().toByteArray()
        val digest=MessageDigest.getInstance("SHA-256").digest(certificate).joinToString(""){"%02x".format(it)}
        assertEquals("fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87",digest)
        val baseline=File(context.filesDir,"v6-upgrade-baseline.json").readText()
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel;scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            waitFor {vm.ready.value&&vm.accounts.value.isNotEmpty()}
            assertEquals(baseline,runBlocking {canonical(Backup.snapshot(vm))})
            assertEquals(14,vm.db.openHelper.readableDatabase.version)
            if(File(context.filesDir,"rc3-upgrade-fixture").exists())runBlocking {
                assertEquals("APPROVED_UPCOMING",vm.db.budgetPlans().get("rc3-upgrade-plan")?.state)
                assertEquals("Synthetic previous release note",SqlChatSessions(context,vm.db).load().single { it.id=="rc3-upgrade-chat" }.messages.first().text)
            }
            else assertTrue(runBlocking { vm.db.budgetPlans().approved().isEmpty() })
            if(File(context.filesDir,"v033-notice-migration-fixture").exists())runBlocking {
                val pending=vm.db.capture().notice("capture:upgrade-pending")!!
                assertEquals(0L,pending.completedAt)
                assertFalse(pending.isRead)
                assertEquals(0L,pending.archivedAt)
                assertEquals(1L,vm.db.capture().notice("capture:upgrade-rejected")!!.completedAt)
                assertNotNull(vm.db.capture().candidate("upgrade-rejected"))
            }
            assertTrue(vm.aiUxV2)
            val prefs=context.getSharedPreferences("settings",0)
            assertEquals("id",prefs.getString("language",null));assertFalse(prefs.getBoolean("moneyDecimals",true))
            assertEquals("Owned synthetic model-directory preservation marker",File(context.getExternalFilesDir(null),"models/qa-upgrade-sentinel.txt").readText())
        }
        // This marker proves directory preservation, not model inference or checksum validity.
    }
}
