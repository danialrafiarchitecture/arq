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
        json.entrySet().toList().forEach {(key,value)->if(value.isJsonArray){
            val sorted=com.google.gson.JsonArray()
            value.asJsonArray.sortedBy {it.toString()}.forEach {sorted.add(it)};json.add(key,sorted)
        }}
        return json.toString()
    }
    @Test fun prepareSyntheticBaselineOnPreviousRelease(){
        val context=context()
        val info=context.packageManager.getPackageInfo(context.packageName,0)
        assertTrue("Use a previously delivered release",info.longVersionCode in setOf(20L,21L,22L,23L,24L,25L))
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
                val settled=Backup.snapshot(vm)
                assertEquals(original.entries.sortedBy {it.id},settled.entries.sortedBy {it.id})
                assertEquals(original.budgets.sumOf {it.amount},settled.budgets.sumOf {it.amount})
                original.budgets.forEach {row->assertTrue(settled.budgets.any {it.id==row.id}||settled.histories.any {it.planId=="taxonomy"&&it.payload.contains(row.id)})}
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
        assertEquals(26L,info.longVersionCode);assertEquals("0.3.2",info.versionName)
        assertFalse(context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE!=0)
        val certificate=context.packageManager.getPackageInfo(context.packageName,android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners.single().toByteArray()
        val digest=MessageDigest.getInstance("SHA-256").digest(certificate).joinToString(""){"%02x".format(it)}
        assertEquals("fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87",digest)
        val baseline=File(context.filesDir,"v6-upgrade-baseline.json").readText()
        ActivityScenario.launch(MainActivity::class.java).use {scenario->
            lateinit var vm:LedgerViewModel;scenario.onActivity {vm=ViewModelProvider(it)[LedgerViewModel::class.java]}
            waitFor {vm.ready.value&&vm.accounts.value.isNotEmpty()}
            assertEquals(baseline,runBlocking {canonical(Backup.snapshot(vm))})
            assertEquals(11,vm.db.openHelper.readableDatabase.version)
            assertTrue(vm.aiUxV2)
            val prefs=context.getSharedPreferences("settings",0)
            assertEquals("id",prefs.getString("language",null));assertFalse(prefs.getBoolean("moneyDecimals",true))
            assertEquals("Owned synthetic model-directory preservation marker",File(context.getExternalFilesDir(null),"models/qa-upgrade-sentinel.txt").readText())
        }
        // This marker proves directory preservation, not model inference or checksum validity.
    }
}
