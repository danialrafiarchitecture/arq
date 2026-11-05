package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class ChatSessionsTest {
    private fun messages(n:Int)=listOf(AiChatMessage("You","message $n"))
    @Test fun keepsExactlyFiveNonemptySessionsAndDoesNotResurrectPrunedOnes() {
        var rows=emptyList<ChatSession>()
        repeat(8){rows=ChatSessions.update(rows,"s$it",messages(it),it.toLong())}
        assertEquals(listOf("s7","s6","s5","s4","s3"),rows.map {it.id})
        rows=ChatSessions.update(rows,"empty",emptyList(),100)
        assertEquals(5,rows.size)
        rows=ChatSessions.update(rows,"s4",messages(40),101)
        assertEquals("s4",rows.first().id);assertEquals(5,rows.size)
    }
    @Test fun resumingAndPruningPreservesDraftIdentityAndCreationTime() {
        val original=AiChatMessage("arq.","",proposal=AiProposal(action="transaction",requestId="stable-draft"))
        var rows=ChatSessions.update(emptyList(),"chat",listOf(original),1)
        rows=ChatSessions.update(rows,"chat",listOf(original,AiChatMessage("You","change amount")),20)
        assertEquals(1L,rows.single().createdAt)
        assertEquals(original.id,rows.single().messages.first().id)
        assertEquals("stable-draft",rows.single().messages.first().proposal?.requestId)
    }
}
