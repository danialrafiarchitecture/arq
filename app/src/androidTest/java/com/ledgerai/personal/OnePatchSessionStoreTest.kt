package com.ledgerai.personal

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class OnePatchSessionStoreTest {
    @Test fun encryptedRetentionLegacyImportAndDeleteRemainIndependentFromLedger() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.ledgerai.personal.benchmark",context.packageName)
        val legacy=File(context.noBackupFilesDir,"ai-chat.bin")
        val sessions=File(context.noBackupFilesDir,"ai-sessions-v2.bin")
        require(!legacy.exists()&&!sessions.exists()) {"Run only in a clean, isolated QA install"}
        try {
            AiChatJournal.save(context,listOf(AiChatMessage("You","legacy private chat")))
            assertEquals("legacy-journal",ChatSessionStore.read(context).single().id)
            repeat(7){i->ChatSessionStore.save(context,"s$i",listOf(AiChatMessage("You","private phrase $i",createdAt=i.toLong())));Thread.sleep(2)}
            val recovered=ChatSessionStore.read(context)
            assertEquals(5,recovered.size)
            assertFalse(recovered.any {it.id=="legacy-journal"||it.id=="s0"||it.id=="s1"})
            assertFalse(sessions.readBytes().toString(Charsets.UTF_8).contains("private phrase"))
            recovered.forEach {ChatSessionStore.delete(context,it.id)}
            assertTrue(ChatSessionStore.read(context).isEmpty())
            assertTrue(legacy.exists()) // Legacy API is preserved but never reimported over the v2 tombstone.
        } finally {legacy.delete();sessions.delete()}
    }
}
