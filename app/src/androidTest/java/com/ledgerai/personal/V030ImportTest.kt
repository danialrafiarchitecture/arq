package com.ledgerai.personal

import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.pdmodel.*
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.*
import java.util.zip.*
import org.junit.Assert.*
import org.junit.Test

class V030ImportTest {
    @Test fun realExcelAndPdfReadersPreserveAmountsAndCleanTemporaryFiles() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val directory=File(context.cacheDir,"receipts").apply {mkdirs()}
        val excel=File(directory,"qa-import.xlsx");val pdf=File(directory,"qa-import.pdf")
        try {
            ZipOutputStream(excel.outputStream()).use {zip->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                zip.write("""<worksheet><sheetData><row><c r="A1" t="inlineStr"><is><t>date</t></is></c><c r="B1" t="inlineStr"><is><t>amount</t></is></c></row><row><c r="A2" t="inlineStr"><is><t>2026-10-02</t></is></c><c r="B2"><v>25500.56</v></c></row></sheetData></worksheet>""".toByteArray());zip.closeEntry()
            }
            val uri=FileProvider.getUriForFile(context,"com.ledgerai.personal.files",excel)
            val table=LocalDocuments.read(context,uri).tables.single()
            assertEquals(listOf("date","amount"),table.first());assertEquals(2550056L,Money.parse(table[1][1]))
            PDDocument().use {doc->val page=PDPage();doc.addPage(page);PDPageContentStream(doc,page).use {out->out.beginText();out.setFont(PDType1Font.HELVETICA,12f);out.newLineAtOffset(30f,700f);out.showText("Alfamart Total 76800 IDR");out.endText()};doc.save(pdf)}
            val pdfUri=FileProvider.getUriForFile(context,"com.ledgerai.personal.files",pdf)
            assertTrue(LocalDocuments.read(context,pdfUri).text.contains("76800"))
            kotlinx.coroutines.runBlocking {assertTrue(LocalDocuments.scannedPdf(context,pdfUri).single().contains("76800"))}
            assertTrue(context.cacheDir.listFiles().orEmpty().none {it.name.startsWith("statement-")})
            TemporaryMedia.deleteCapture(context,uri);assertFalse(excel.exists())
        }finally {excel.delete();pdf.delete()}
    }
}
