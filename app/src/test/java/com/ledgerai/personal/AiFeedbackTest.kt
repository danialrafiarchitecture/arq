package com.ledgerai.personal

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class AiFeedbackTest {
    private val draft=AiProposal(action="transaction",merchant="Warung",amount="32900",account="wallet",requestId="draft")
    private val messages=listOf(AiChatMessage("You","beli makan 32.9rb gopay",id="u",createdAt=100),AiChatMessage("arq.","Cek draftnya",proposal=draft,id="a",createdAt=101,trace=AiFeedbackTrace(model="quality",skills=listOf("prepare_transaction"))))
    @Test fun capturesOriginalDraftAndMatchingConversationTurn() {
        val rows=messages+AiChatMessage("You","ubah jadi 35rb",id="u2",createdAt=102)+AiChatMessage("arq.","Sudah diubah",proposal=draft.copy(amount="35000"),id="a2",createdAt=103)
        val r=AiFeedbackRecord.capture(rows,3)
        assertEquals("ubah jadi 35rb",r.input);assertEquals("a2",r.id);assertEquals("35000",r.draft!!.amount)
        assertEquals(draft,r.context[1].draft);assertEquals(3,r.context.size)
        assertEquals(listOf("prepare_transaction"),AiFeedbackRecord.capture(rows,1).trace!!.skills)
    }
    @Test fun votesAreExclusiveAndCanBeClearedWithoutLosingCorrection() {
        val r=AiFeedbackRecord.capture(messages,1).annotated(" nominal salah ","35.000",110)
        val up=r.rated(1,111);val down=up.rated(-1,112);val cleared=down.rated(-1,113)
        assertEquals(1,up.rating);assertEquals(-1,down.rating);assertEquals(0,cleared.rating)
        assertEquals("nominal salah",cleared.note);assertEquals("35.000",cleared.expectedAnswer);assertEquals(113,cleared.updatedAt)
        assertThrows(IllegalArgumentException::class.java){r.rated(2,120)}
    }
    @Test fun jsonlRemainsOneLineWithMultilineIndonesianAndDraft() {
        val r=AiFeedbackRecord.capture(messages,1).copy(response="Baris satu\nBaris dua: \"rupiah\"",note="kurang tepat\nperbaiki")
        val json=AiFeedbackFormat.jsonLine(r)
        assertFalse(json.contains('\n'));assertEquals(r,Gson().fromJson(json,AiFeedbackRecord::class.java))
    }
    @Test fun partialExamplesAreMarkedForDatasetCuration() {
        val rows=(0..13).map {AiChatMessage("You","x".repeat(9000))}+AiChatMessage("arq.","y".repeat(13000))
        val r=AiFeedbackRecord.capture(rows,14)
        assertTrue(r.textTruncated);assertTrue(r.contextTruncated);assertEquals(12,r.context.size);assertEquals(8000,r.input.length);assertEquals(12000,r.response.length)
        assertFalse(AiFeedbackRecord.capture(messages,1).textTruncated)
    }
    @Test fun annotationsDoNotRewriteTheOriginalModelResponse() {
        val r=AiFeedbackRecord.capture(messages,1);val corrected=r.annotated("x".repeat(2500),"y".repeat(4500),200)
        assertEquals(2000,corrected.note.length);assertEquals(4000,corrected.expectedAnswer.length);assertEquals(r.response,corrected.response);assertEquals(r.draft,corrected.draft)
        assertThrows(IllegalArgumentException::class.java){AiFeedbackRecord.capture(messages,0)}
    }
}
