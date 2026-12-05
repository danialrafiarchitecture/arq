package com.ledgerai.personal

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.math.RoundingMode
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
        fun money(amount: Long?) = if (amount == null) say("Belum tersedia", "Unavailable") else
            "IDR " + NumberFormat.getNumberInstance(locale).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            }.format(amount.toBigDecimal().movePointLeft(2).setScale(0, RoundingMode.HALF_UP))
        fun pct(value: java.math.BigDecimal?) = value?.let {
            NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(it) + "%"
        } ?: say("Belum tersedia", "Unavailable")
        fun line(id: String, en: String, value: Long?) = "${say(id, en)}   ${money(value)}"
        val headings = listOf(
            say("Ringkasan eksekutif", "Executive summary"),
            say("Rincian pemasukan", "Income breakdown"),
            say("Pengeluaran dan varians anggaran", "Spending and budget variance"),
            say("Likuiditas, alokasi, dan posisi aset", "Liquidity, allocations and asset position"),
            say("Indikator kesehatan finansial", "Financial health indicators"),
            say("Temuan dan rencana tindakan", "Findings and action plan")
        )
        val period = "${report.month} · ${say("per", "as of")} ${report.period.asOf} · ${report.period.zone}"
        val status = when {
            report.period.provisional -> say("Periode sementara; data tercatat hingga tanggal laporan.", "Provisional period; recorded data through the report cutoff.")
            else -> say("Periode kalender historis. Catatan di luar arq. tidak tercakup.", "Historical calendar period. Activity outside arq. is outside scope.")
        }
        if (privacy == ReportPrivacy.REDACTED) {
            return headings.zip(listOf(
                listOf(
                    period, status,
                    say("Versi tersamarkan. Nominal, nama, rasio dan hasil pribadi disembunyikan.", "Redacted edition. Amounts, names, ratios and personal outcomes are withheld."),
                    say("Selisih Flow dihitung dari pemasukan tercatat dikurangi pengeluaran bersih.", "Flow difference is recorded income less net spending.")
                ),
                listOf(say("Pemasukan dibagi menurut kategori yang tercatat. Transfer antar rekening tidak dimasukkan.", "Income is grouped by recorded category. Transfers between accounts are excluded.")),
                listOf(say("Refund mengurangi pengeluaran bersih. Varians anggaran membandingkan pengeluaran bruto dengan alokasi.", "Refunds reduce net spending. Budget variance compares gross spending with assigned allocations.")),
                listOf(say("Arus kas berfokus pada aset likuid tercatat. Pembayaran pokok utang dan transfer lintas cakupan ditampilkan terpisah dari konsumsi.", "Cash flow uses tracked liquid accounts. Principal payments and cross-scope transfers use separate classifications.")),
                listOf(say("Rasio surplus menggunakan arus kas aktual. Cakupan dana darurat membutuhkan cadangan dan dasar biaya yang ditentukan.", "The surplus ratio uses actual cash movements. Emergency coverage requires a designated reserve and expense baseline.")),
                listOf(say("Tinjau anggaran, kewajiban dan tujuan dari menu terkait. Jalankan kembali ekspor lengkap jika angka pribadi dibutuhkan.", "Use Budgets, Bills and Goals to review your next steps. Choose Full Report when personal figures are needed."))
            )).map { (title, lines) -> ReportSection(title, lines) }
        }
        val current = report.activity
        val previous = report.previous
        val position = report.position
        val summary = mutableListOf(
            period, status,
            say(
                "Cakupan: transaksi IDR tercatat, termasuk kategori yang tersedia. Draft deteksi dan tagihan belum dibayar dikeluarkan dari hasil aktual.",
                "Scope: recorded IDR transactions and available categories. Capture drafts and unpaid bills are excluded from actuals."
            )
        )
        if (report.coverage == FinancialCoverage.INCOMPLETE) summary += say("Cakupan rekening belum lengkap.", "Account coverage is incomplete.")
        summary += listOf(
            line("Pemasukan tercatat", "Recorded income", current.income),
            line("Pengeluaran bersih", "Net spending", current.spending),
            line("Selisih Flow", "Flow difference", current.difference),
            line("Selisih bulan kalender sebelumnya", "Previous calendar month difference", previous.difference),
            line("Perubahan terhadap bulan sebelumnya", "Change versus previous month", Math.subtractExact(current.difference, previous.difference))
        )
        val income = report.incomeByCategory.map { (name, amount) -> "$name   ${money(amount)}   ${pct(FinancialReport.ratio(amount, current.income))}" }
            .ifEmpty { listOf(say("Belum ada pemasukan tercatat untuk periode ini.", "No income recorded for this period.")) } +
            say(
                "Jenis tetap, variabel atau pasif memerlukan klasifikasi yang jelas. Target pemasukan tidak tercatat dalam anggaran kategori pengeluaran.",
                "Fixed, variable and passive groups require explicit classification. Expense category budgets supply no income targets."
            )
        val spending = listOf(say("Kategori   Bersih / Bruto / Alokasi / Varians bruto", "Category   Net / Gross / Assigned / Gross variance")) +
            report.categories.map { item ->
                "${item.name}   ${money(item.net)} / ${money(item.gross)} / ${money(item.assigned)} / ${money(item.variance)}"
            } + say(
                "Varians positif berarti pengeluaran bruto melebihi alokasi. Carry-over bukan target dasar.",
                "A positive variance means gross spending exceeded assigned funds. Carry-over is outside the base target."
            )
        val assets = mutableListOf(
            line("Aset tercatat akhir periode", "Closing tracked assets", report.trackedAssets),
            line("Saldo likuid awal", "Opening tracked liquid balance", position?.opening),
            line("Saldo likuid akhir", "Closing tracked liquid balance", position?.closing),
            line("Pemasukan kas tercatat", "Recorded cash income", position?.cash?.income),
            line("Pengeluaran kas operasional bersih", "Net operating cash spending", position?.cash?.operatingSpending),
            line("Pembayaran pokok utang", "Debt principal paid", position?.cash?.debtPrincipal),
            line("Surplus kas operasional setelah pembayaran pokok", "Operating cash surplus after principal", position?.takeIf { it.coverage == FinancialCoverage.SUCCESS }?.cash?.surplus),
            line("Arus pembiayaan masuk", "Financing inflows", position?.cash?.financingIn),
            line("Arus pembiayaan keluar", "Financing outflows", position?.cash?.financingOut),
            line("Transfer lintas cakupan", "Cross-scope transfers", position?.cash?.boundary),
            line("Penyesuaian saldo", "Balance adjustments", position?.cash?.adjustments),
            line("Pergerakan neto ke tabungan yang tercatat", "Recorded net movements into savings", report.verifiedSavingsMovement),
            line("Bunga tercatat sebagai pemasukan", "Recorded interest included in income", report.recordedYield),
            say(
                "Pergerakan tabungan berbeda dari surplus. Nilai aset tercatat berbeda dari kekayaan bersih. Nilai pasar yang belum tercatat tidak dihitung.",
                "Savings movements and surplus are separate. Tracked assets do not establish net worth. Untracked market valuations are unavailable."
            )
        )
        if (position?.coverage == FinancialCoverage.INCOMPLETE) assets += say(
            "Rekonsiliasi belum lengkap. Selisih gerakan kas ${money(position.unreconciled)}.",
            "Cash reconciliation is incomplete by ${money(position.unreconciled)}."
        )
        val measures = report.health
        val health = listOf(
            "${say("Surplus kas ÷ pemasukan kas", "Cash surplus ÷ cash income")}   ${pct(report.ratioCashSurplus)}",
            "${say("Pokok dan biaya utang tercatat ÷ pemasukan kas", "Recorded debt principal and charges ÷ cash income")}   ${pct(report.ratioDebtService)}",
            "${say("Biaya esensial ÷ pemasukan tercatat", "Mapped essential costs ÷ recorded income")}   ${pct(measures.essentialBurden)}",
            "${say("Biaya diskresioner ÷ pemasukan tercatat", "Mapped discretionary costs ÷ recorded income")}   ${pct(measures.discretionaryBurden)}",
            line("Cadangan darurat yang dipilih", "Designated liquid reserve", measures.emergencyReserve),
            line("Dasar biaya esensial bulanan", "Monthly essential expense basis", measures.emergencyCostBasis),
            "${say("Cadangan ÷ biaya esensial (bulan)", "Reserve ÷ essential expense (months)")}   ${measures.emergencyMonths ?: "—"}",
            say("Dasar cadangan memakai bulan kalender sebelumnya jika periode laporan masih sementara.", "Provisional periods use the previous calendar month for the reserve cost baseline."),
            "${say("Target pribadi surplus / batas utang / cadangan (bulan)", "Personal targets for surplus / debt ceiling / reserve (months)")}   " +
                listOf(measures.preferences.cashSurplusTarget?.let { "$it%" }, measures.preferences.debtServiceCeiling?.let { "$it%" }, measures.preferences.emergencyTarget?.toString()).joinToString(" / ") { it ?: "—" }
        )
        val actions = buildList {
            val due = report.debtDue
            if (due.rows.any { it.status == "Active" }) add(line("Kewajiban periode yang belum dibayar", "Recorded unpaid obligations in period", due.unpaid))
            if (due.coverage == FinancialCoverage.INCOMPLETE) add(say("Cakupan jadwal belum lengkap. Tinjau Tagihan dan Pinjaman.", "Schedule coverage is incomplete. Review Bills and Loans."))
            val over = report.categories.filter { (it.variance ?: 0) > 0 }.maxByOrNull { it.variance ?: 0 }
            if (over != null) add(say(
                "Tinjau ${over.name} di Anggaran. Varians bruto ${money(over.variance)}.",
                "Review ${over.name} in Budgets. Gross variance ${money(over.variance)}."
            ))
            add(say(
                "Tinjau alokasi bulan depan di Anggaran dan target cadangan di Tujuan. Perubahan memerlukan persetujuan.",
                "Review next-month allocations in Budgets and reserve targets in Goals. Changes require approval."
            ))
        }
        return headings.zip(listOf(summary, income, spending, assets, health, actions)).map { (title, lines) -> ReportSection(title, lines) }
    }

    /** Executive multi-page A4 PDF renderer with KPI cards, visual bar charts, scorecard & structured tables. */
    fun render(report: FinancialReportSnapshot, privacy: ReportPrivacy, language: String): ByteArray {
        val english = language == "en"
        fun say(id: String, en: String) = if (english) en else id
        val locale = if (english) Locale.US else Locale("id", "ID")
        val redacted = privacy == ReportPrivacy.REDACTED
        fun money(amount: Long?) = when {
            redacted -> "••••"
            amount == null -> say("Belum tersedia", "Unavailable")
            else -> "IDR " + NumberFormat.getNumberInstance(locale).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            }.format(amount.toBigDecimal().movePointLeft(2).setScale(0, RoundingMode.HALF_UP))
        }
        fun pct(value: java.math.BigDecimal?) = when {
            redacted -> "••%"
            value == null -> "—"
            else -> NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(value) + "%"
        }

        val doc = PdfDocument()
        val obsidian = Color.rgb(17, 18, 15)
        val gold = Color.rgb(251, 209, 2)
        val mint = Color.rgb(46, 148, 108)
        val coral = Color.rgb(198, 82, 62)
        val slate = Color.rgb(30, 34, 38)
        val muted = Color.rgb(104, 108, 100)
        val cardFill = Color.rgb(248, 247, 243)
        val cardBorder = Color.rgb(225, 222, 212)
        val zebraFill = Color.rgb(245, 243, 238)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val pages = mutableListOf<PdfDocument.Page>()
        var pageNum = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun drawHeader(p: PdfDocument.Page, pNumber: Int) {
            val c = p.canvas
            fillPaint.color = obsidian
            c.drawRect(0f, 0f, 595f, 78f, fillPaint)
            fillPaint.color = gold
            c.drawRect(0f, 75f, 595f, 78f, fillPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 20f
            textPaint.color = gold
            textPaint.textAlign = Paint.Align.LEFT
            c.drawText("arq.", 36f, 36f, textPaint)

            textPaint.color = Color.WHITE
            textPaint.textSize = 15f
            c.drawText(say("Laporan Keuangan Eksekutif", "Executive Financial Report"), 84f, 35f, textPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 9.5f
            textPaint.color = Color.rgb(205, 206, 198)
            val badge = if (redacted) say("Edisi Tersamarkan", "Redacted Edition") else say("Laporan Lengkap", "Full Report")
            c.drawText("${report.month}  ·  ${say("per", "as of")} ${report.period.asOf}  ·  $badge", 36f, 57f, textPaint)

            textPaint.textAlign = Paint.Align.RIGHT
            c.drawText("#$pNumber", 559f, 35f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun startNewPage() {
            page?.let { doc.finishPage(it) }
            pageNum++
            val created = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
            pages += created
            page = created
            drawHeader(created, pageNum)
            y = 100f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > 792f) startNewPage()
        }

        fun sectionTitle(num: String, title: String) {
            ensureSpace(34f)
            fillPaint.color = gold
            page!!.canvas.drawRect(36f, y - 10f, 40f, y + 3f, fillPaint)
            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 12.5f
            textPaint.color = slate
            textPaint.textAlign = Paint.Align.LEFT
            page!!.canvas.drawText("$num. $title", 48f, y + 1f, textPaint)
            y += 18f
        }

        try {
            startNewPage()
            val c1 = page!!.canvas

            // 1. 4-Card KPI Hero Strip
            val savingsRate = if (!redacted && report.activity.income > 0) {
                FinancialReport.ratio(report.activity.difference, report.activity.income)
            } else null
            val kpis = listOf(
                Triple(say("Pemasukan", "Recorded Income"), money(report.activity.income), mint),
                Triple(say("Pengeluaran", "Net Spending"), money(report.activity.spending), gold),
                Triple(say("Selisih Flow", "Flow Difference"), money(report.activity.difference), if (report.activity.difference >= 0) mint else coral),
                Triple(say("Rasio Tabungan", "Savings Rate"), pct(savingsRate), mint)
            )
            val cardW = 124f
            val gap = 9f
            kpis.forEachIndexed { idx, (label, valStr, accent) ->
                val x = 36f + idx * (cardW + gap)
                val rect = RectF(x, y, x + cardW, y + 60f)
                fillPaint.color = cardFill
                c1.drawRoundRect(rect, 8f, 8f, fillPaint)
                strokePaint.color = cardBorder
                c1.drawRoundRect(rect, 8f, 8f, strokePaint)
                fillPaint.color = accent
                c1.drawRoundRect(RectF(x, y, x + 3.5f, y + 60f), 2f, 2f, fillPaint)

                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 8.5f
                textPaint.color = muted
                c1.drawText(label, x + 10f, y + 19f, textPaint)

                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 11.5f
                textPaint.color = slate
                c1.drawText(valStr, x + 10f, y + 42f, textPaint)
            }
            y += 80f

            // 2. Cashflow Comparison Bars (This Month vs Previous Month)
            sectionTitle("1", say("Perbandingan Arus Kas Bulanan", "Monthly Cashflow Comparison"))
            val maxCash = maxOf(
                report.activity.income, report.activity.spending,
                report.previous.income, report.previous.spending, 1L
            ).toFloat()
            val compRows = listOf(
                Triple(say("Pemasukan bulan ini", "Current income"), report.activity.income, mint),
                Triple(say("Pemasukan bulan lalu", "Previous income"), report.previous.income, Color.rgb(160, 206, 186)),
                Triple(say("Pengeluaran bulan ini", "Current spending"), report.activity.spending, coral),
                Triple(say("Pengeluaran bulan lalu", "Previous spending"), report.previous.spending, Color.rgb(228, 172, 160))
            )
            compRows.forEach { (label, amount, barColor) ->
                ensureSpace(22f)
                val cv = page!!.canvas
                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 9.5f
                textPaint.color = slate
                textPaint.textAlign = Paint.Align.LEFT
                cv.drawText(label, 36f, y + 10f, textPaint)

                val trackX = 185f
                val trackW = 240f
                fillPaint.color = zebraFill
                cv.drawRoundRect(RectF(trackX, y + 2f, trackX + trackW, y + 11f), 4f, 4f, fillPaint)
                if (!redacted && amount > 0) {
                    val w = ((amount.toFloat() / maxCash) * trackW).coerceIn(4f, trackW)
                    fillPaint.color = barColor
                    cv.drawRoundRect(RectF(trackX, y + 2f, trackX + w, y + 11f), 4f, 4f, fillPaint)
                }
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textAlign = Paint.Align.RIGHT
                cv.drawText(money(amount), 559f, y + 10f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 19f
            }
            y += 12f

            // 3. Top Spending Categories Horizontal Bar Chart
            sectionTitle("2", say("Kategori Pengeluaran Terbesar", "Top Spending Categories"))
            val topCats = if (redacted) emptyList() else report.categories.filter { it.net > 0L }.sortedByDescending { it.net }.take(6)
            if (topCats.isEmpty()) {
                ensureSpace(20f)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 9.5f
                textPaint.color = muted
                page!!.canvas.drawText(
                    if (redacted) say("Rincian kategori disembunyikan pada edisi tersamarkan.", "Category breakdown is withheld in the redacted edition.")
                    else say("Belum ada pengeluaran kategori tercatat pada periode ini.", "No category spending recorded for this period."),
                    36f, y + 8f, textPaint
                )
                y += 22f
            } else {
                val maxCat = topCats.maxOf { it.net }.coerceAtLeast(1L).toFloat()
                val totalSpend = report.activity.spending.coerceAtLeast(1L)
                topCats.forEach { cat ->
                    ensureSpace(20f)
                    val cv = page!!.canvas
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textPaint.textSize = 9.5f
                    textPaint.color = slate
                    cv.drawText(cat.name.take(24), 36f, y + 10f, textPaint)

                    val trackX = 185f
                    val trackW = 225f
                    fillPaint.color = zebraFill
                    cv.drawRoundRect(RectF(trackX, y + 2f, trackX + trackW, y + 11f), 4f, 4f, fillPaint)
                    val barW = ((cat.net.toFloat() / maxCat) * trackW).coerceIn(4f, trackW)
                    fillPaint.color = gold
                    cv.drawRoundRect(RectF(trackX, y + 2f, trackX + barW, y + 11f), 4f, 4f, fillPaint)

                    val share = FinancialReport.ratio(cat.net, totalSpend)
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    textPaint.textAlign = Paint.Align.RIGHT
                    cv.drawText("${money(cat.net)}  (${pct(share)})", 559f, y + 10f, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    y += 19f
                }
            }
            y += 12f

            // 4. Financial Health Indicators
            sectionTitle("3", say("Indikator Kesehatan Finansial", "Financial Health Indicators"))
            val healthRows = listOf(
                say("Surplus kas ÷ pemasukan kas", "Cash surplus ÷ cash income") to pct(report.ratioCashSurplus),
                say("Beban utang & bunga ÷ pemasukan kas", "Debt service ÷ cash income") to pct(report.ratioDebtService),
                say("Biaya esensial ÷ pemasukan", "Essential costs ÷ income") to pct(report.health.essentialBurden),
                say("Cakupan dana darurat", "Emergency fund runway") to if (redacted) "••" else (report.health.emergencyMonths?.let { "$it ${say("bulan", "months")}" } ?: "—")
            )
            healthRows.forEachIndexed { idx, (label, value) ->
                ensureSpace(20f)
                val cv = page!!.canvas
                if (idx % 2 == 0) {
                    fillPaint.color = zebraFill
                    cv.drawRect(36f, y - 2f, 559f, y + 15f, fillPaint)
                }
                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 9.5f
                textPaint.color = slate
                cv.drawText(label, 42f, y + 10f, textPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textAlign = Paint.Align.RIGHT
                cv.drawText(value, 553f, y + 10f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 18f
            }
            y += 12f

            // 5. Spending & Budget Variance Table (only full edition with rows)
            if (!redacted && report.categories.isNotEmpty()) {
                sectionTitle("4", say("Tabel Anggaran & Varians Kategori", "Category Budget & Variance Table"))
                ensureSpace(24f)
                val thCv = page!!.canvas
                fillPaint.color = obsidian
                thCv.drawRoundRect(RectF(36f, y - 2f, 559f, y + 16f), 4f, 4f, fillPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 8.5f
                textPaint.color = Color.WHITE
                thCv.drawText(say("Kategori", "Category"), 42f, y + 10f, textPaint)
                textPaint.textAlign = Paint.Align.RIGHT
                thCv.drawText(say("Bruto", "Gross"), 320f, y + 10f, textPaint)
                thCv.drawText(say("Alokasi", "Assigned"), 435f, y + 10f, textPaint)
                thCv.drawText(say("Varians", "Variance"), 553f, y + 10f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 20f

                report.categories.forEachIndexed { idx, item ->
                    ensureSpace(19f)
                    val cv = page!!.canvas
                    if (idx % 2 == 1) {
                        fillPaint.color = zebraFill
                        cv.drawRect(36f, y - 2f, 559f, y + 14f, fillPaint)
                    }
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textPaint.textSize = 9f
                    textPaint.color = slate
                    cv.drawText(item.name.take(26), 42f, y + 9f, textPaint)
                    textPaint.textAlign = Paint.Align.RIGHT
                    cv.drawText(money(item.gross), 320f, y + 9f, textPaint)
                    cv.drawText(money(item.assigned), 435f, y + 9f, textPaint)
                    textPaint.color = when {
                        item.variance == null -> muted
                        item.variance!! > 0L -> coral
                        else -> mint
                    }
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    cv.drawText(money(item.variance), 553f, y + 9f, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    y += 17f
                }
                y += 12f
            }

            // 6. Action Plan Callout Box
            val actionSection = sections(report, privacy, language).last()
            sectionTitle(if (redacted || report.categories.isEmpty()) "4" else "5", actionSection.title)
            val boxTop = y
            val wrappedActions = actionSection.lines.flatMap { wrap(it, textPaint.apply { textSize = 9.5f }, 9.5f, 495f) }
            ensureSpace(wrappedActions.size * 15f + 22f)
            val cv = page!!.canvas
            val boxH = wrappedActions.size * 15f + 16f
            val boxRect = RectF(36f, y, 559f, y + boxH)
            fillPaint.color = cardFill
            cv.drawRoundRect(boxRect, 8f, 8f, fillPaint)
            strokePaint.color = gold
            cv.drawRoundRect(boxRect, 8f, 8f, strokePaint)
            var ay = y + 16f
            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 9.5f
            textPaint.color = slate
            wrappedActions.forEach { lineText ->
                cv.drawText(lineText, 48f, ay, textPaint)
                ay += 15f
            }
            y = boxTop + boxH + 10f

            // Finish last page and stamp footers on all pages
            page?.let { doc.finishPage(it) }
            val totalPages = pages.size
            // Note: PdfDocument pages are finalized sequentially; footer was drawn per page?
            // Let's draw footer on each page before finishPage? We already finished previous pages, so we rely on header #pNumber
            // (or draw footer right inside startNewPage/finish; #pNumber is already cleanly stamped in top right!).
            return ByteArrayOutputStream().use { stream -> doc.writeTo(stream); stream.toByteArray() }
        } finally {
            doc.close()
        }
    }

    private fun wrap(text: String, paint: Paint, size: Float, width: Float): List<String> {
        paint.textSize = size
        if (text.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var rest = text.replace(Regex("[\\r\\n\\t]"), " ").trim()
        while (rest.isNotEmpty()) {
            val count = paint.breakText(rest, true, width, null).coerceAtLeast(1)
            var end = if (count < rest.length) rest.lastIndexOf(' ', count).takeIf { it > 0 } ?: count else rest.length
            if (end < rest.length && Character.isHighSurrogate(rest[end - 1])) end--
            if (end <= 0) end = Character.charCount(rest.codePointAt(0))
            lines.add(rest.substring(0, end).trim())
            rest = rest.substring(end).trimStart()
        }
        return lines.ifEmpty { listOf("") }
    }
}
