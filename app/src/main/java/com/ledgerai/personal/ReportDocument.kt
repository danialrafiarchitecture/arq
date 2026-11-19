package com.ledgerai.personal

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.util.Locale

enum class ReportPrivacy { FULL, REDACTED }

data class ReportSection(val title: String, val lines: List<String>)

/** Presentation contract is shared by native PDF generation and semantic tests. */
object ReportDocument {
    fun sections(report: FinancialReportSnapshot, privacy: ReportPrivacy, language: String): List<ReportSection> {
        val english = language == "en"
        fun say(id: String, en: String) = if (english) en else id
        val locale = if (english) Locale.US else Locale("id", "ID")
        fun money(amount: Long?) = if (amount == null) say("Belum tersedia","Unavailable") else
            "IDR " + NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits=2 }.format(amount.toBigDecimal().movePointLeft(2))
        fun pct(value: java.math.BigDecimal?) = value?.let {
            NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits=1 }.format(it) + "%"
        } ?: say("Belum tersedia","Unavailable")
        fun line(id: String, en: String, value: Long?) = "${say(id,en)}   ${money(value)}"
        val headings = listOf(
            say("Ringkasan eksekutif","Executive summary"), say("Rincian pemasukan","Income breakdown"),
            say("Pengeluaran dan varians anggaran","Spending and budget variance"),
            say("Likuiditas, alokasi, dan posisi aset","Liquidity, allocations and asset position"),
            say("Indikator kesehatan finansial","Financial health indicators"),
            say("Temuan dan rencana tindakan","Findings and action plan")
        )
        val period = "${report.month} · ${say("per","as of")} ${report.period.asOf} · ${report.period.zone}"
        val status = when {
            report.period.provisional -> say("Periode sementara; data tercatat hingga tanggal laporan.","Provisional period; recorded data through the report cutoff.")
            else -> say("Periode kalender historis. Catatan di luar arq. tidak tercakup.","Historical calendar period. Activity outside arq. is outside scope.")
        }
        if (privacy == ReportPrivacy.REDACTED) {
            return headings.zip(listOf(
                listOf(period,status,say("Versi tersamarkan. Nominal, nama, rasio dan hasil pribadi disembunyikan.","Redacted edition. Amounts, names, ratios and personal outcomes are withheld."),
                    say("Selisih Flow dihitung dari pemasukan tercatat dikurangi pengeluaran bersih.","Flow difference is recorded income less net spending.")),
                listOf(say("Pemasukan dibagi menurut kategori yang tercatat. Transfer antar rekening tidak dimasukkan.","Income is grouped by recorded category. Transfers between accounts are excluded.")),
                listOf(say("Refund mengurangi pengeluaran bersih. Varians anggaran membandingkan pengeluaran bruto dengan alokasi.","Refunds reduce net spending. Budget variance compares gross spending with assigned allocations.")),
                listOf(say("Arus kas berfokus pada aset likuid tercatat. Pembayaran pokok utang dan transfer lintas cakupan ditampilkan terpisah dari konsumsi.","Cash flow uses tracked liquid accounts. Principal payments and cross-scope transfers use separate classifications.")),
                listOf(say("Rasio surplus menggunakan arus kas aktual. Cakupan dana darurat membutuhkan cadangan dan dasar biaya yang ditentukan.","The surplus ratio uses actual cash movements. Emergency coverage requires a designated reserve and expense baseline.")),
                listOf(say("Tinjau anggaran, kewajiban dan tujuan dari menu terkait. Jalankan kembali ekspor lengkap jika angka pribadi dibutuhkan.","Use Budgets, Bills and Goals to review your next steps. Choose Full Report when personal figures are needed."))
            )).map { (title, lines) -> ReportSection(title, lines) }
        }
        val current = report.activity
        val previous = report.previous
        val position = report.position
        val summary = mutableListOf(period,status,say(
            "Cakupan: transaksi IDR tercatat, termasuk kategori yang tersedia. Draft deteksi dan tagihan belum dibayar dikeluarkan dari hasil aktual.",
            "Scope: recorded IDR transactions and available categories. Capture drafts and unpaid bills are excluded from actuals."
        ))
        if (report.coverage == FinancialCoverage.INCOMPLETE) summary += say("Cakupan rekening belum lengkap.","Account coverage is incomplete.")
        summary += listOf(
            line("Pemasukan tercatat","Recorded income",current.income),
            line("Pengeluaran bersih","Net spending",current.spending),
            line("Selisih Flow","Flow difference",current.difference),
            line("Selisih bulan kalender sebelumnya","Previous calendar month difference",previous.difference),
            line("Perubahan terhadap bulan sebelumnya","Change versus previous month",Math.subtractExact(current.difference,previous.difference))
        )
        val income = report.incomeByCategory.map { (name,amount) -> "$name   ${money(amount)}   ${pct(FinancialReport.ratio(amount,current.income))}" }
            .ifEmpty { listOf(say("Belum ada pemasukan tercatat untuk periode ini.","No income recorded for this period.")) } +
            say("Jenis tetap, variabel atau pasif memerlukan klasifikasi yang jelas. Target pemasukan tidak tercatat dalam anggaran kategori pengeluaran.",
                "Fixed, variable and passive groups require explicit classification. Expense category budgets supply no income targets.")
        val spending = listOf(say("Kategori   Bersih / Bruto / Alokasi / Varians bruto","Category   Net / Gross / Assigned / Gross variance")) +
            report.categories.map { item ->
                "${item.name}   ${money(item.net)} / ${money(item.gross)} / ${money(item.assigned)} / ${money(item.variance)}"
            } + say("Varians positif berarti pengeluaran bruto melebihi alokasi. Carry-over bukan target dasar.",
                "A positive variance means gross spending exceeded assigned funds. Carry-over is outside the base target.")
        val assets = mutableListOf(
            line("Aset tercatat akhir periode","Closing tracked assets",report.trackedAssets),
            line("Saldo likuid awal","Opening tracked liquid balance",position?.opening),
            line("Saldo likuid akhir","Closing tracked liquid balance",position?.closing),
            line("Pemasukan kas tercatat","Recorded cash income",position?.cash?.income),
            line("Pengeluaran kas operasional bersih","Net operating cash spending",position?.cash?.operatingSpending),
            line("Pembayaran pokok utang","Debt principal paid",position?.cash?.debtPrincipal),
            line("Surplus kas operasional setelah pembayaran pokok","Operating cash surplus after principal",position?.takeIf { it.coverage == FinancialCoverage.SUCCESS }?.cash?.surplus),
            line("Arus pembiayaan masuk","Financing inflows",position?.cash?.financingIn),
            line("Arus pembiayaan keluar","Financing outflows",position?.cash?.financingOut),
            line("Transfer lintas cakupan","Cross-scope transfers",position?.cash?.boundary),
            line("Penyesuaian saldo","Balance adjustments",position?.cash?.adjustments),
            line("Pergerakan neto ke tabungan yang tercatat","Recorded net movements into savings",report.verifiedSavingsMovement),
            line("Bunga tercatat sebagai pemasukan","Recorded interest included in income",report.recordedYield),
            say("Pergerakan tabungan berbeda dari surplus. Nilai aset tercatat berbeda dari kekayaan bersih. Nilai pasar yang belum tercatat tidak dihitung.",
                "Savings movements and surplus are separate. Tracked assets do not establish net worth. Untracked market valuations are unavailable.")
        )
        if (position?.coverage == FinancialCoverage.INCOMPLETE) assets += say(
            "Rekonsiliasi belum lengkap. Selisih gerakan kas ${money(position.unreconciled)}.",
            "Cash reconciliation is incomplete by ${money(position.unreconciled)}."
        )
        val measures = report.health
        val health = listOf(
            "${say("Surplus kas ÷ pemasukan kas","Cash surplus ÷ cash income")}   ${pct(report.ratioCashSurplus)}",
            "${say("Pokok dan biaya utang tercatat ÷ pemasukan kas","Recorded debt principal and charges ÷ cash income")}   ${pct(report.ratioDebtService)}",
            "${say("Biaya esensial Ã· pemasukan tercatat","Mapped essential costs Ã· recorded income")}   ${pct(measures.essentialBurden)}",
            "${say("Biaya diskresioner Ã· pemasukan tercatat","Mapped discretionary costs Ã· recorded income")}   ${pct(measures.discretionaryBurden)}",
            line("Cadangan darurat yang dipilih","Designated liquid reserve",measures.emergencyReserve),
            line("Dasar biaya esensial bulanan","Monthly essential expense basis",measures.emergencyCostBasis),
            "${say("Cadangan Ã· biaya esensial (bulan)","Reserve Ã· essential expense (months)")}   ${measures.emergencyMonths ?: "â€”"}",
            say("Dasar cadangan memakai bulan kalender sebelumnya jika periode laporan masih sementara.","Provisional periods use the previous calendar month for the reserve cost baseline."),
            "${say("Target pribadi surplus / batas utang / cadangan (bulan)","Personal targets for surplus / debt ceiling / reserve (months)")}   " +
                listOf(measures.preferences.cashSurplusTarget?.let { "$it%" },measures.preferences.debtServiceCeiling?.let { "$it%" },measures.preferences.emergencyTarget?.toString()).joinToString(" / ") { it ?: "â€”" }
        )
        val actions = buildList {
            val due = report.debtDue
            if (due.rows.any { it.status == "Active" }) add(line("Kewajiban periode yang belum dibayar","Recorded unpaid obligations in period",due.unpaid))
            if (due.coverage == FinancialCoverage.INCOMPLETE) add(say("Cakupan jadwal belum lengkap. Tinjau Tagihan dan Pinjaman.","Schedule coverage is incomplete. Review Bills and Loans."))
            val over = report.categories.filter { (it.variance ?: 0) > 0 }.maxByOrNull { it.variance ?: 0 }
            if (over != null) add(say("Tinjau ${over.name} di Anggaran. Varians bruto ${money(over.variance)}.",
                "Review ${over.name} in Budgets. Gross variance ${money(over.variance)}."))
            add(say("Tinjau alokasi bulan depan di Anggaran dan target cadangan di Tujuan. Perubahan memerlukan persetujuan.",
                "Review next-month allocations in Budgets and reserve targets in Goals. Changes require approval."))
        }
        return headings.zip(listOf(summary,income,spending,assets,health,actions)).map { (title, lines) -> ReportSection(title,lines) }
    }

    fun render(report: FinancialReportSnapshot, privacy: ReportPrivacy, language: String): ByteArray {
        val english = language == "en"
        val graph = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30,34,38)
            typeface = Typeface.create("sans-serif",Typeface.NORMAL)
        }
        val pages = mutableListOf<MutableList<ReportLine>>()
        var page = mutableListOf<ReportLine>().also { pages.add(it) }
        var available = 704f
        fun paginate() { page = mutableListOf<ReportLine>().also { pages.add(it) }; available = 704f }
        fun add(text: String,size: Float,bold: Boolean) {
            val height = size + 6f
            if (available < height) paginate()
            page.add(ReportLine(text,size,bold))
            available -= height
        }
        try {
            sections(report,privacy,language).forEachIndexed { index,section ->
                if (available < 62f) paginate()
                add("${index+1}. ${section.title}",14f,true)
                for (line in section.lines) {
                    val wrapped = wrap(line,paint,10.5f,511f)
                    for (part in wrapped) {
                        if (available < 16.5f) {
                            paginate()
                            add(section.title + if (english) " (continued)" else " (lanjutan)",12f,true)
                            if (index == 2 && privacy == ReportPrivacy.FULL) add(section.lines.first(),10.5f,true)
                        }
                        add(part,10.5f,false)
                    }
                }
                add("",8f,false)
            }
            pages.forEachIndexed { index,lines ->
                val pdfPage = graph.startPage(PdfDocument.PageInfo.Builder(595,842,index+1).create())
                val canvas = pdfPage.canvas
                fun draw(text: String,x: Float,y: Float,size: Float,bold: Boolean = false) {
                    paint.textSize = size
                    paint.typeface = Typeface.create("sans-serif",if(bold)Typeface.BOLD else Typeface.NORMAL)
                    canvas.drawText(text,x,y,paint)
                }
                draw(if(english) "arq. Financial report" else "arq. Laporan keuangan",42f,49f,19f,true)
                draw("${report.month}  |  " + if (privacy == ReportPrivacy.FULL) {
                    if(english) "Full report" else "Laporan lengkap"
                } else if(english) "Redacted report" else "Laporan tersamarkan",42f,70f,10f)
                canvas.drawLine(42f,79f,553f,79f,paint)
                var y = 98f
                for (line in lines) {
                    draw(line.text,42f,y,line.size,line.bold)
                    y += line.size+6f
                }
                draw("${index+1} / ${pages.size}",42f,815f,10f)
                graph.finishPage(pdfPage)
            }
            return ByteArrayOutputStream().use { stream -> graph.writeTo(stream); stream.toByteArray() }
        } finally {
            graph.close()
        }
    }

    private fun wrap(text: String, paint: Paint, size: Float, width: Float): List<String> {
        paint.textSize = size
        if (text.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var rest = text.replace(Regex("[\\r\\n\\t]"), " ").trim()
        while (rest.isNotEmpty()) {
            val count = paint.breakText(rest,true,width,null).coerceAtLeast(1)
            var end = if (count < rest.length) rest.lastIndexOf(' ',count).takeIf { it > 0 } ?: count else rest.length
            if (end < rest.length && Character.isHighSurrogate(rest[end-1])) end--
            if (end <= 0) end = Character.charCount(rest.codePointAt(0))
            lines.add(rest.substring(0,end).trim())
            rest = rest.substring(end).trimStart()
        }
        return lines.ifEmpty { listOf("") }
    }

    private data class ReportLine(val text: String,val size: Float,val bold: Boolean)
}
