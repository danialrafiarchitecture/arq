package com.ledgerai.personal

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.*
import org.junit.Test

class Release2BudgetPlanTest {
    @Test fun upcomingSurvivesDatabaseReopenAndMustBeReviewedAgainToFund() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName=="com.ledgerai.personal.benchmark")
        val name="release2-budget-${uid()}.db"
        System.loadLibrary("sqlcipher")
        fun open()=Room.databaseBuilder(context,LedgerDatabase::class.java,name).openHelperFactory(SupportOpenHelperFactory(Vault.key(context))).build()
        var db=open()
        try {
            val before=LocalDate.of(2026,11,19)
            val after=LocalDate.of(2026,12,1)
            val a=Category(name="Fixture food",key="fixture-food")
            val b=Category(name="Fixture pet",key="fixture-pet")
            val account=Account(id="fixture",name="Fixture wallet",opening=100_000)
            db.ledger().put(a)
            db.ledger().put(b)
            db.ledger().put(account)
            db.agentState().putSession(StoredChatSession("fixture-chat","Chat",0,0,"saved"))
            val plan=BudgetPlanProposal("2026-12",listOf(BudgetPlanLine(a.key,a.name,40_000,null),BudgetPlanLine(b.key,b.name,50_000,null)))
            val amounts=plan.lines.associate { it.key to it.amount }
            val service=BudgetPlanRepository(db)
            val draft=service.stage("future",plan,true,before)
            assertEquals(BudgetPlanState.DRAFT.name,draft.state)
            val approved=service.approve("future",draft.version,amounts,true,before)
            assertEquals(BudgetPlanState.APPROVED_UPCOMING.name,approved.state)
            assertTrue(db.ledger().currentBudgets().isEmpty())
            db.agentState().deleteSession("fixture-chat")
            db.close()
            db=open()
            assertEquals(approved,db.budgetPlans().get("future"))
            assertTrue(db.ledger().currentBudgets().isEmpty())
            db.ledger().put(account.copy(opening=20_000))
            val reopened=BudgetPlanRepository(db)
            val conflict=reopened.approve("future",approved.version,amounts,true,after)
            assertEquals(BudgetPlanState.CONFLICT.name,conflict.state)
            assertTrue(db.ledger().currentBudgets().isEmpty())
            db.ledger().put(account)
            val review=reopened.refresh("future",conflict.version)
            val funded=reopened.approve("future",review.version,amounts,true,after)
            assertEquals(BudgetPlanState.FUNDED.name,funded.state)
            assertEquals(2,db.ledger().currentBudgets().size)
            assertEquals(90_000L,db.ledger().currentBudgets().sumOf { it.amount })
            assertEquals(funded,reopened.approve("future",review.version,amounts,true,after))
            assertNotNull(db.agentState().commit("budget-plan:future"))
            val changed=amounts+(a.key to 1L)
            assertTrue(runCatching { reopened.approve("future",review.version,changed,true,after) }.isFailure)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun revisedDraftInvalidatesAnOldReviewAndNeverReopensAnApprovedPlan() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName=="com.ledgerai.personal.benchmark")
        val name="release2-revision-${uid()}.db"
        System.loadLibrary("sqlcipher")
        val db=Room.databaseBuilder(context,LedgerDatabase::class.java,name)
            .openHelperFactory(SupportOpenHelperFactory(Vault.key(context))).build()
        try {
            val day=LocalDate.of(2026,3,19)
            val a=Category(name="Fixture rent",key="fixture-rent")
            val b=Category(name="Fixture food",key="fixture-food")
            db.ledger().put(a)
            db.ledger().put(b)
            val reserve=Account(id="reserved",name="Protected",opening=1_000_000)
            db.ledger().put(reserve)
            val plan=BudgetPlanProposal("2026-04",listOf(BudgetPlanLine(a.key,a.name,80_000,null),BudgetPlanLine(b.key,b.name,40_000,null)))
            // rc1 older persisted JSON has no revision or evidence fields.
            val oldJson=com.google.gson.Gson().toJsonTree(plan).asJsonObject.apply { remove("revision");remove("evidence") }
            val old=com.google.gson.Gson().fromJson(oldJson,BudgetPlanProposal::class.java)
            assertEquals(0,old.revision)
            assertNull(old.evidence)
            val repository=BudgetPlanRepository(db)
            val staged=repository.stage("same",old,true,day)
            val revised=BudgetPlanningEngine.revise(old,mapOf(a.key to 90_000L))
            val current=repository.stage("same",revised,true,day)
            assertEquals(staged.version+1,current.version)
            assertEquals(40_000L,current.proposal().lines.single { it.key==b.key }.amount)
            val amounts=current.proposal().lines.associate { it.key to it.amount }
            assertTrue(runCatching { repository.approve("same",staged.version,amounts,true,day) }.isFailure)
            assertTrue(db.ledger().currentBudgets().isEmpty())
            val approved=repository.approve("same",current.version,amounts,true,day)
            assertEquals(BudgetPlanState.APPROVED_UPCOMING.name,approved.state)
            assertEquals(approved,repository.stage("same",revised.copy(revision=2),true,day))
            val conflict=repository.approve("same",approved.version,amounts,true,LocalDate.of(2026,4,1),reserveIds=setOf(reserve.id))
            assertEquals(BudgetPlanState.CONFLICT.name,conflict.state)
            assertTrue(db.ledger().currentBudgets().isEmpty())
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun exportedPdfHasPagesAndAnExplicitRedactedEdition() {
        val date=LocalDate.of(2026,11,19)
        val account=Account(id="pdf-fixture",name="Fixture")
        val data=FinancialSnapshot(listOf(account),listOf(Entry(account=account.id,type="Income",amount=1_234_500,category="Private report fixture",date=date.toString())),emptyList(),emptyList(),emptyList(),emptyList(),date)
        val report=FinancialReport.create(data,java.time.YearMonth.from(date))
        for (mode in ReportPrivacy.entries) {
            val bytes=ReportDocument.render(report,mode,"en")
            assertTrue(bytes.decodeToString(0,5).startsWith("%PDF-"))
            val context=InstrumentationRegistry.getInstrumentation().targetContext
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
            com.tom_roush.pdfbox.pdmodel.PDDocument.load(bytes).use { document ->
                val contents = com.tom_roush.pdfbox.text.PDFTextStripper().getText(document)
                assertTrue(contents.contains("Executive summary"))
                assertTrue(contents.contains("Findings and action plan"))
                assertEquals(mode == ReportPrivacy.FULL,contents.contains("Private report fixture"))
                assertEquals(mode == ReportPrivacy.FULL,contents.contains("12,345"))
            }
            val file=java.io.File.createTempFile("release2-report",".pdf",context.cacheDir)
            try {
                file.writeBytes(bytes)
                android.os.ParcelFileDescriptor.open(file,android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    android.graphics.pdf.PdfRenderer(fd).use { pdf ->
                        assertTrue(pdf.pageCount>=1)
                        pdf.openPage(0).use { page ->
                            assertEquals(595,page.width)
                            assertEquals(842,page.height)
                        }
                    }
                }
            } finally { file.delete() }
        }
    }
}
