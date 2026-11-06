package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class AgentGoalTest {
    @Test fun unknownOrAmbiguousRoutingKeepsCompatibilityRatherThanExecutingAnything() {
        assertEquals("answer",AgentGoal.decode("answer"))
        assertEquals("review",AgentGoal.decode("\"review\""))
        assertEquals("navigate",AgentGoal.decode("""{"goal":"navigate"}"""))
        assertEquals("ledger",AgentGoal.decode("ledger"));assertEquals("compose",AgentGoal.decode("compose"))
        assertEquals("revise",AgentGoal.decode("revise"))
        assertEquals("capture",AgentGoal.decode("capture"))
        assertNull(AgentGoal.decode("answer or review"));assertNull(AgentGoal.decode("run_sql"))
        val tools=AgentTools(FinancialSnapshot(emptyList(),emptyList(),emptyList(),emptyList(),emptyList(),emptyList()),java.time.YearMonth.now(),emptyList(),emptyList())
        val queries=tools.plannerDescription(true,goal="answer")
        assertTrue(queries.contains("read_ledger"));assertTrue(queries.contains("calculate_money"));assertFalse(queries.contains("\"name\":\"prepare_bill\""))
        assertTrue(tools.plannerDescription(true,goal="review").contains("prepare_bill"))
        val capture=tools.plannerDescription(true,goal="capture")
        assertTrue(capture.contains("prepare_transaction"));assertFalse(capture.contains("\"name\":\"prepare_bill\""))
        assertTrue(tools.plannerDescription(true,goal="navigate").contains("open_page"))
    }
}
