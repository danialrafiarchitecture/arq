package com.ledgerai.personal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class DeviceIntegrationTest {
    @Test fun encryptedRoomSurvivesCloseAndReopen():Unit=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        System.loadLibrary("sqlcipher")
        val name="qa-persistence-proof.db"
        context.deleteDatabase(name)
        fun open()=Room.databaseBuilder(context,LedgerDatabase::class.java,name).openHelperFactory(SupportOpenHelperFactory(Vault.key(context))).build()
        val account=Account(id="qa-account",name="QA private account",opening=1_000_000)
        val entry=Entry(id="qa-entry",amount=125_000,account=account.id,merchant="QA persistent expense")
        val first=open()
        first.ledger().put(account);first.ledger().put(entry);first.close()
        val header=context.getDatabasePath(name).inputStream().use {it.readLimited(20_000_000)}.take(16).toByteArray()
        assertFalse(String(header).startsWith("SQLite format 3"))
        val reopened=open()
        assertEquals(account,reopened.ledger().accounts().first().single())
        assertEquals(875_000,Finance.balance(account,reopened.ledger().entries().first()))
        reopened.close();context.deleteDatabase(name);Unit
    }
    @Test fun bundledReceiptOcrWorksWithNoInternetPermission() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,context.checkSelfPermission(android.Manifest.permission.INTERNET))
        val bitmap=Bitmap.createBitmap(1000,600,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap);canvas.drawColor(Color.WHITE)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=Color.BLACK;textSize=62f;typeface=android.graphics.Typeface.MONOSPACE}
        canvas.drawText("CAFE LEDGER",70f,120f,paint)
        canvas.drawText("Lunch     65.000",70f,250f,paint)
        canvas.drawText("TOTAL Rp 65.000",70f,400f,paint)
        val client=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {val result=Tasks.await(client.process(InputImage.fromBitmap(bitmap,0)),30,TimeUnit.SECONDS);assertTrue(result.text.contains("65.000"));assertTrue(result.text.contains("TOTAL"))} finally {client.close();bitmap.recycle()}
    }
}
