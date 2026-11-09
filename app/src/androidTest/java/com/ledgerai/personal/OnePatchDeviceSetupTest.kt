package com.ledgerai.personal

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Explicit, isolated device QA setup. Never touches the primary package or downloads assets. */
class OnePatchDeviceSetupTest {
    @Test fun verifyCopiedQualityModelAndConfigureIsolatedQa() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val pack=AiModels.quality
        val file=File(context.getExternalFilesDir(null),"models/${pack.filename}")
        assertEquals("QA model path=${file.absolutePath}; exists=${file.exists()}; readable=${file.canRead()}",pack.size,file.length())
        val digest=MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use {stream->
            val buffer=ByteArray(1024*1024)
            while(true){val count=stream.read(buffer);if(count<0)break;digest.update(buffer,0,count)}
        }
        assertEquals(pack.hash,digest.digest().joinToString(""){"%02x".format(it)})
        context.getSharedPreferences("ai_pack",0).edit().putString("verified-quality",pack.hash).commit()
        context.getSharedPreferences("settings",0).edit()
            .putString("aiModel","quality").putString("aiBackend","GPU").putInt("aiTokens",8192)
            .putBoolean("aiThinking",true).putString("aiReasoningProfile","BALANCED")
            .putBoolean("arqAgentV2Enabled",true).putBoolean("aiAutomaticInsights",false)
            .putBoolean("lock",false).putString("language","id").commit()
        assertTrue(LocalAi(context).installed())
    }
}
