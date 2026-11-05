package com.ledgerai.personal

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Run explicitly once a verified model has been provisioned to this test device. */
class V030ModelTest {
    @Test fun localGemmaProducesAnIndonesianTransactionDraft()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val ai=LocalAi(context)
        org.junit.Assume.assumeTrue("Provision the optional model before running this hardware test",ai.file.exists())
        val verify=LocalAi::class.java.getDeclaredMethod("verify",java.io.File::class.java).apply {isAccessible=true}
        verify.invoke(ai,ai.file)
        context.getSharedPreferences("ai_pack",0).edit().putString("verified",LocalAi.HASH).commit()
        context.getSharedPreferences("settings",0).edit().putString("aiBackend","CPU").commit()
        try {
            val started=System.currentTimeMillis()
            val result=ai.infer(AiSkills.instruction,"APP FACTS: {\"today\":\"2026-10-02\",\"currency\":\"IDR\",\"accounts\":[{\"id\":\"gopay\",\"name\":\"GoPay\"}],\"categories\":[\"Food & Dining\"]}\nREQUEST: beli makan di Bu Pur, 25.500 pake Gopay")
            println("GEMMA_LOCAL_RESULT (${System.currentTimeMillis()-started}ms): $result")
            val p=AiSkills.decode(result);assertEquals("transaction",p.action)
            val entry=AiSkills.entry(p,listOf(Account(id="gopay",name="GoPay")),emptyList())
            assertEquals(2550000L,entry.amount);assertEquals("gopay",entry.account);assertEquals("Food & Dining",entry.category)
            val detailedRaw=ai.infer(AiSkills.instruction,"APP FACTS: {\"today\":\"2026-10-02\",\"currency\":\"IDR\",\"accounts\":[{\"id\":\"gpl\",\"name\":\"GoPayLater\",\"type\":\"Credit\",\"statementDay\":15,\"dueDay\":1}],\"categories\":[\"Food & Dining\"]}\nREQUEST: Pada 20 September 2026 aku beli McD 200.000 rupiah pakai GoPayLater, cicil 3 bulan dengan bunga flat bulanan 2%, cashback 45% belum diterima.")
            println("GEMMA_INSTALLMENT_RAW: $detailedRaw")
            val detailed=AiSkills.explicitTerms(AiSkills.decode(detailedRaw),"cicil 3 bulan dengan bunga flat bulanan 2%, cashback 45% belum diterima")
            assertEquals(3,detailed.months);assertEquals(0,java.math.BigDecimal(detailed.rate.replace(',','.')).compareTo(java.math.BigDecimal("2")));assertEquals("gpl",detailed.account);assertEquals(9000000L,AiSkills.reward(Money.parse(detailed.amount),detailed.cashbackPercent))
            println("GEMMA_INSTALLMENT_RESULT: $detailed")
            val receipt=java.io.File(context.getExternalFilesDir(null),"qa-receipt.png")
            if(receipt.exists()) {
                val image=ReceiptInput.imageBytes(context,android.net.Uri.fromFile(receipt))
                val scannedRaw=ai.infer(AiSkills.receiptInstruction,"APP FACTS: {\"today\":\"2026-10-02\",\"currency\":\"IDR\",\"accounts\":[],\"categories\":[\"Food & Dining\",\"Health\"]}\nREQUEST: Prepare a transaction draft. Unknown account stays empty. RECEIPT OCR: ${ReceiptInput.ocr(context,android.net.Uri.fromFile(receipt)).take(4000)}",image)
                println("GEMMA_RECEIPT_RAW: $scannedRaw")
                val scanned=AiSkills.receipt(AiSkills.decode(scannedRaw),ReceiptInput.ocr(context,android.net.Uri.fromFile(receipt)))
                println("GEMMA_RECEIPT_RESULT: $scanned");assertEquals(7680000L,Money.parse(scanned.amount));assertTrue(scanned.account.isBlank());assertEquals("transaction",scanned.action);assertTrue(scanned.merchant.contains("Alfamart",true))
            }
            listOf(Triple("qa-r01.heic",6200000L,"A&W"),Triple("qa-r02.heic",12800000L,"Wild"),Triple("qa-r03.heic",2850000L,"Terong")).forEach {(name,total,merchant)->
                val receiptFile=java.io.File(context.getExternalFilesDir(null),name)
                if(receiptFile.exists()) {
                    val uri=android.net.Uri.fromFile(receiptFile);val bytes=ReceiptInput.imageBytes(context,uri);val ocr=ReceiptInput.ocr(context,uri)
                    val raw=ai.infer(AiSkills.receiptInstruction,"APP FACTS: {\"today\":\"2026-10-02\",\"currency\":\"IDR\",\"accounts\":[],\"categories\":[\"Food & Dining\"]}\nREQUEST: Prepare an expense transaction draft. Unknown funding account stays empty. RECEIPT OCR: ${ocr.take(4000)}",bytes)
                    val p=AiSkills.receipt(AiSkills.decode(raw),ocr)
                    println("GEMMA_RECEIPT $name: $p");if(name=="qa-r03.heic"&&p.amount.isBlank()){assertTrue(p.reply.isNotBlank());println("GEMMA_FAINT_RECEIPT: manual clarification required; no amount invented")}else{assertEquals(total,Money.parse(p.amount));assertTrue(p.merchant.isNotBlank()||p.reply.isNotBlank());assertEquals("transaction",p.action)};assertTrue(p.account.isBlank())
                }
            }
            val audio=java.io.File(context.getExternalFilesDir(null),"qa-audio.wav")
            if(audio.exists()) {
                val transcript=ai.transcribe(audio.readBytes());println("GEMMA_TRANSCRIPT: $transcript")
                val spoken=AiSkills.decode(ai.infer(AiSkills.instruction,"APP FACTS: {\"today\":\"2026-10-02\",\"currency\":\"IDR\",\"accounts\":[{\"id\":\"gopay\",\"name\":\"GoPay\"}],\"categories\":[\"Food & Dining\"]}\nREQUEST: Prepare a transaction draft from this spoken request: $transcript"))
                println("GEMMA_AUDIO_RESULT: $spoken");assertEquals(2550000L,Money.parse(spoken.amount));assertEquals("Expense",spoken.type)
            }
        }finally {ai.release()}
    }
}
