package com.ledgerai.personal

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class Rc4FlowPolishTest {
    @Test fun chartScaleProducesFourDistinctTicksAcrossMagnitudes() {
        val cases = listOf(
            emptyList(),
            listOf(0L),
            listOf(0L, 50_000_00L),          // Rp 500rb -> Rp k
            listOf(0L, 100_000_000L),        // Rp 1jt -> Rp k
            listOf(0L, 150_000_000L),        // Rp 1.5jt -> Rp M
            listOf(-100_000_000L, 500_000_000L), // -1M .. +5M
            listOf(0L, 2_500_000_000L)       // Rp 25M
        )
        for (values in cases) {
            val scale = V6ChartScale.compute(values)
            assertEquals(4, scale.ticks.size)
            assertEquals(4, scale.labels.size)
            assertEquals("Ticks must be strictly distinct for $values", 4, scale.labels.distinct().size)
            val minVal = (values.minOrNull() ?: 0L).toDouble()
            val maxVal = (values.maxOrNull() ?: 0L).toDouble()
            assertTrue("Minimum ${scale.minimum} <= $minVal", scale.minimum <= minVal + 1e-6)
            assertTrue("Maximum ${scale.maximum} >= $maxVal", scale.maximum >= maxVal - 1e-6)
        }
    }

    @Test fun reportSectionsContainZeroMojibakeInBothLanguagesAndPrivacyModes() {
        val date = LocalDate.of(2026, 11, 21)
        val account = Account(id = "cash", name = "Cash")
        val entries = listOf(
            Entry(account = account.id, type = "Income", amount = 500_000_00L, date = date.toString()),
            Entry(account = account.id, type = "Expense", amount = 120_000_00L, category = "Groceries", date = date.toString())
        )
        val snapshot = FinancialSnapshot(listOf(account), entries, emptyList(), emptyList(), emptyList(), emptyList(), date)
        val report = FinancialReport.create(snapshot, YearMonth.from(date))
        val badTokens = listOf("â€", "Ã·", "Ã©", "Â·")
        for (lang in listOf("en", "id")) {
            for (privacy in ReportPrivacy.entries) {
                val text = ReportDocument.sections(report, privacy, lang).joinToString("\n") { it.title + "\n" + it.lines.joinToString("\n") }
                for (bad in badTokens) {
                    assertFalse("Unexpected mojibake '$bad' in $lang/$privacy", text.contains(bad))
                }
                if (privacy == ReportPrivacy.FULL) {
                    assertTrue(text.contains("÷"))
                    assertTrue(text.contains("—"))
                }
            }
        }
    }
}
