package com.ledgerai.personal

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class ActiveTaskContextTest {
    @Test fun restoredTaskRetainsReadWindowAndLatestLanguageWithoutModelThoughts() {
        val context=ActiveTaskContext(lastSavedEntryId="saved",replyLanguage="id",lastReadArguments=mapOf("scope" to "spending","period" to "this_week"),pendingRequestId="draft")
        val restored=Gson().fromJson(Gson().toJson(context),ActiveTaskContext::class.java)
        val memory=AgentConversation();memory.restore(restored)
        assertEquals("this_week",memory.lastReadArguments()?.get("period"));assertEquals("id",memory.replyLanguage)
        assertTrue(memory.history(10000).isEmpty())
        memory.clear();assertNull(memory.lastReadArguments());assertNull(memory.replyLanguage)
    }
    @Test fun unknownSpeechConfidenceStaysUnknownAndPartialNeverBecomesFinal() {
        assertNull(SpeechTranscript.result(" hello ",true,-1f).confidence)
        val partial=SpeechTranscript.result(" beli kopi ",false,.4f)
        assertFalse(partial.isFinal);assertEquals("beli kopi",partial.text);assertEquals(.4f,partial.confidence!!,0f)
    }
}
