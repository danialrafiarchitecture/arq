package com.ledgerai.personal

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

enum class ReportPrivacy { FULL, REDACTED }

data class ReportSection(val title: String, val lines: List<String>)

/** Presentation contract is shared by native PDF generation and semantic tests. */
object ReportDocument {
    private data class GaugeSpec(
        val title: String,
        val valueText: String,
        val progress: Float,
        val badgeText: String,
        val badgeColor: Int,
        val footnote: String,
        val secondaryProgress: Float = 0f
    )
    fun sections(report: FinancialReportSnapshot, privacy: ReportPrivacy, language: String): List<ReportSection> {
        val english = language == "en"
        fun say(id: String, en: String) = if (english) en else id
        val locale = if (english) Locale.US else Locale("id", "ID")
        fun money(amount: Long?) = if (amount == null) say("Belum tersedia", "Unavailable") else
            "IDR " + NumberFormat.getNumberInstance(locale).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 0
            }.format(amount.toBigDecimal().movePointLeft(2).setScale(0, RoundingMode.HALF_UP))
        fun pct(value: BigDecimal?) = value?.let {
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

    /** Executive 4+ page A4 PDF renderer with KPI cards, visual charts, health gauges & bilingual elaborations. */
    fun render(report: FinancialReportSnapshot, privacy: ReportPrivacy, language: String): ByteArray {
        val english = language == "en"
        fun say(id: String, en: String) = if (english) en else id
        val locale = if (english) Locale.US else Locale("id", "ID")
        val redacted = privacy == ReportPrivacy.REDACTED

        fun money(amount: Long?): String = when {
            redacted -> "••••"
            amount == null -> say("Belum tersedia", "Unavailable")
            else -> {
                val sign = if (amount < 0L) "-" else ""
                val formatted = NumberFormat.getNumberInstance(locale).apply {
                    minimumFractionDigits = 0
                    maximumFractionDigits = 0
                }.format(abs(amount).toBigDecimal().movePointLeft(2).setScale(0, RoundingMode.HALF_UP))
                "${sign}IDR $formatted"
            }
        }

        fun signedMoney(amount: Long?): String = when {
            redacted -> "••••"
            amount == null -> say("Belum tersedia", "Unavailable")
            amount > 0L -> "+${money(amount)}"
            else -> money(amount)
        }

        fun pct(value: BigDecimal?): String = when {
            redacted -> "••%"
            value == null -> "—"
            else -> NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(value) + "%"
        }

        val doc = PdfDocument()
        val obsidian = Color.rgb(17, 18, 15)
        val gold = Color.rgb(251, 209, 2)
        val goldSoft = Color.rgb(232, 202, 75)
        val mint = Color.rgb(46, 148, 108)
        val mintSoft = Color.rgb(160, 206, 186)
        val coral = Color.rgb(198, 82, 62)
        val coralSoft = Color.rgb(228, 172, 160)
        val blueAccent = Color.rgb(88, 146, 214)
        val slate = Color.rgb(30, 34, 38)
        val muted = Color.rgb(104, 108, 100)
        val cardFill = Color.rgb(248, 247, 243)
        val cardBorder = Color.rgb(225, 222, 212)
        val zebraFill = Color.rgb(244, 242, 236)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val current = report.activity
        val previous = report.previous
        val savingsRate = if (!redacted && current.income > 0L) FinancialReport.ratio(current.difference, current.income) else null
        val spendToIncome = if (!redacted && current.income > 0L) FinancialReport.ratio(current.spending, current.income) else null
        val diffDelta = Math.subtractExact(current.difference, previous.difference)

        // Pre-build narrative & callout paragraphs so page count is deterministic before rendering page 1
        val narrativeParagraphs: List<String> = if (redacted) {
            listOf(
                say(
                    "Edisi Tersamarkan: seluruh nominal pribadi, nama kategori, nama rekening, dan rasio keuangan disembunyikan. Dokumen ini mempertahankan struktur metodologi lengkap untuk audit format.",
                    "Redacted Edition: all personal amounts, category names, account names, and personal financial ratios are withheld. This edition preserves the full methodological structure."
                ),
                say(
                    "Periode laporan: ${report.month} (per ${report.period.asOf}, zona waktu ${report.period.zone}). " +
                        if (report.period.provisional) "Status periode sementara mencatat transaksi aktual hingga tanggal laporan, tidak termasuk draf dan tagihan belum dibayar."
                        else "Status periode historis merangkum satu bulan kalender penuh dalam cakupan buku kas arq.",
                    "Report period: ${report.month} (as of ${report.period.asOf}, timezone ${report.period.zone}). " +
                        if (report.period.provisional) "Provisional cutoff captures recorded activity through the report date, excluding unconfirmed drafts and unpaid bills."
                        else "Historical period summarizes the complete calendar month within arq.'s local ledger scope."
                ),
                say(
                    "Selisih Flow dihitung dari pemasukan tercatat dikurangi pengeluaran bersih (pengeluaran bruto setelah dikurangi pengembalian dana/refund), sedangkan pergerakan kas riil diuji terpisah pada bagian Likuiditas.",
                    "Flow difference equals recorded income minus net spending (gross spending net of refunds), while actual liquid cash movement is reconciled separately in the Liquidity section."
                )
            )
        } else {
            val cutoffNote = if (report.period.provisional) {
                say(
                    "Periode sementara (${report.month} per ${report.period.asOf}): data hanya mencakup transaksi aktual IDR hingga tanggal laporan. Tagihan belum dibayar dan draf deteksi dikecualikan.",
                    "Provisional period (${report.month} as of ${report.period.asOf}): figures include recorded IDR activity through the cutoff date. Unpaid bills and capture drafts are excluded."
                )
            } else {
                say(
                    "Periode kalender historis (${report.month} · ${report.period.zone}): data merangkum satu bulan penuh di dalam buku kas arq. Aktivitas di luar aplikasi tidak termasuk.",
                    "Historical calendar period (${report.month} · ${report.period.zone}): figures cover the full calendar month inside arq. External activity outside the ledger is out of scope."
                )
            }
            val flowHealthLine = when {
                current.income > 0L -> {
                    val outcomeWord = if (current.difference >= 0L) say("surplus Flow", "a Flow surplus") else say("defisit Flow", "a Flow deficit")
                    val ratioText = pct(spendToIncome)
                    val srText = pct(savingsRate)
                    say(
                        "Pemasukan tercatat sebesar ${money(current.income)} berbanding pengeluaran bersih ${money(current.spending)} ($ratioText dari pemasukan), menghasilkan $outcomeWord sebesar ${money(current.difference)} dengan rasio tabungan $srText.",
                        "Recorded income of ${money(current.income)} against net spending of ${money(current.spending)} ($ratioText of income) resulted in $outcomeWord of ${money(current.difference)} and a $srText savings rate."
                    )
                }
                current.spending > 0L -> say(
                    "Belum ada pemasukan tercatat pada periode ini, sedangkan pengeluaran bersih mencapai ${money(current.spending)} sehingga selisih Flow berada di ${money(current.difference)}.",
                    "No income was recorded in this window while net spending reached ${money(current.spending)}, leaving Flow difference at ${money(current.difference)}."
                )
                else -> say(
                    "Belum ada arus pemasukan maupun pengeluaran tercatat pada jendela laporan ini.",
                    "No recorded income or spending activity appears in this reporting window."
                )
            }
            val momLine = when {
                previous.income == 0L && previous.spending == 0L -> say(
                    "Perbandingan bulan sebelumnya (${report.month.minusMonths(1)}) belum memiliki catatan arus kas sebagai pembanding.",
                    "The previous month (${report.month.minusMonths(1)}) has no recorded activity for month-over-month comparison."
                )
                diffDelta >= 0L -> say(
                    "Dibandingkan ${report.month.minusMonths(1)} (selisih ${money(previous.difference)}), posisi arus kas membaik sebesar ${signedMoney(diffDelta)}.",
                    "Compared with ${report.month.minusMonths(1)} (difference ${money(previous.difference)}), net cashflow improved by ${signedMoney(diffDelta)}."
                )
                else -> say(
                    "Dibandingkan ${report.month.minusMonths(1)} (selisih ${money(previous.difference)}), selisih arus kas menyempit sebesar ${money(abs(diffDelta))}.",
                    "Compared with ${report.month.minusMonths(1)} (difference ${money(previous.difference)}), net cashflow tightened by ${money(abs(diffDelta))}."
                )
            }
            val coverageNote = if (report.coverage == FinancialCoverage.INCOMPLETE) {
                listOf(say("Catatan cakupan: sebagian rekening belum lengkap, sehingga posisi aset dapat bersifat parsial.", "Coverage note: account coverage is incomplete, so asset totals may be partial."))
            } else emptyList()
            listOf(cutoffNote, flowHealthLine, momLine) + coverageNote
        }

        val topSpendingCats = if (redacted) emptyList() else report.categories.filter { it.net > 0L }.sortedByDescending { it.net }.take(6)

        val disciplineLines: List<String> = if (redacted) {
            listOf(
                say(
                    "Metodologi Disiplin Anggaran: varians dihitung dari pengeluaran bruto dikurangi alokasi anggaran dasar (tidak termasuk carry-over). Pengembalian dana (refund) mengurangi pengeluaran bersih tetapi tidak menambah target bruto.",
                    "Budget Discipline Methodology: variance compares gross category spending against assigned base targets (excluding carry-over). Refunds reduce net spending without inflating assigned budget caps."
                )
            )
        } else {
            val budgeted = report.categories.filter { (it.assigned ?: 0L) > 0L }
            val withinCount = budgeted.count { (it.variance ?: 0L) <= 0L }
            val overrunCats = budgeted.filter { (it.variance ?: 0L) > 0L }
            val biggestOverrun = overrunCats.maxByOrNull { it.variance ?: 0L }
            val refundImpact = report.categories.sumOf { (it.gross - it.net).coerceAtLeast(0L) }
            val part1 = if (budgeted.isEmpty()) {
                say(
                    "Belum ada alokasi anggaran kategori yang ditetapkan untuk periode ${report.month}. Tetapkan target di menu Anggaran untuk memantau varians bruto.",
                    "No category budget allocations were configured for ${report.month}. Set monthly targets in Budgets to track gross spending variance."
                )
            } else {
                say(
                    "Dari ${budgeted.size} kategori beranggaran, $withinCount kategori tetap berada di dalam batas alokasi dan ${overrunCats.size} kategori melampaui target.",
                    "Out of ${budgeted.size} budgeted categories, $withinCount stayed within assigned limits and ${overrunCats.size} exceeded target."
                )
            }
            val part2 = if (biggestOverrun != null) {
                say(
                    "Pelampauan terbesar terjadi pada ${biggestOverrun.name} sebesar ${money(biggestOverrun.variance)} (bruto ${money(biggestOverrun.gross)} vs alokasi ${money(biggestOverrun.assigned)}).",
                    "The largest overrun occurred in ${biggestOverrun.name} at ${money(biggestOverrun.variance)} (gross ${money(biggestOverrun.gross)} vs assigned ${money(biggestOverrun.assigned)})."
                )
            } else if (budgeted.isNotEmpty()) {
                say(
                    "Tidak ada kategori yang mengalami pelampauan anggaran pada periode ini.",
                    "Zero categories exceeded their assigned budget during this period."
                )
            } else ""
            val part3 = if (refundImpact > 0L) {
                say(
                    "Dampak refund tercatat menurunkan pengeluaran bruto sebesar ${money(refundImpact)} menuju angka pengeluaran bersih.",
                    "Recorded refunds lowered gross category spending by ${money(refundImpact)} to reach net spending."
                )
            } else {
                say(
                    "Tidak ada pengembalian dana (refund) signifikan yang mengurangi pengeluaran bruto periode ini.",
                    "No material refunds offset gross category spending in this period."
                )
            }
            listOf(part1, part2, part3).filter { it.isNotBlank() }
        }

        val liquidityNarrative: List<String> = if (redacted) {
            listOf(
                say(
                    "Elaborasi Posisi Likuiditas: selisih antara Flow Difference (berbasis konsumsi) dan perubahan saldo likuid mencerminkan pembayaran pokok utang, penggunaan kredit/PayLater yang belum dilunasi, arus pembiayaan, serta transfer ke rekening tabungan atau investasi.",
                    "Liquidity Position Elaboration: the gap between consumption-based Flow Difference and liquid balance movement reflects debt principal repayments, unsettled credit/PayLater charges, financing flows, and transfers into savings or investment accounts."
                ),
                say(
                    "Saldo aset tercatat tidak otomatis sama dengan kekayaan bersih karena valuasi pasar di luar buku kas tidak dihitung.",
                    "Tracked asset balances do not establish total net worth because untracked external market valuations remain outside scope."
                )
            )
        } else {
            val pos = report.position
            if (pos == null) {
                listOf(
                    say(
                        "Posisi likuiditas terperinci belum tersedia karena belum ada rekening likuid aktif yang tercakup atau tanggal laporan mendahului awal periode.",
                        "Detailed liquid cash movement is unavailable because no included liquid accounts cover this period or the report date precedes the period start."
                    )
                )
            } else {
                val liquidChange = Math.subtractExact(pos.closing, pos.opening)
                val gap = Math.subtractExact(liquidChange, current.difference)
                val line1 = say(
                    "Saldo likuid bergerak dari ${money(pos.opening)} menjadi ${money(pos.closing)} (perubahan bersih ${signedMoney(liquidChange)}), sedangkan selisih Flow berbasis konsumsi tercatat ${money(current.difference)}.",
                    "Liquid balances moved from ${money(pos.opening)} to ${money(pos.closing)} (net change ${signedMoney(liquidChange)}), compared with a consumption-based Flow difference of ${money(current.difference)}."
                )
                val line2 = say(
                    "Selisih ${signedMoney(gap)} antara pergerakan kas riil dan Flow berasal dari pembayaran pokok utang (${money(pos.cash.debtPrincipal)}), arus pembiayaan bersih, transfer lintas cakupan (${money(pos.cash.boundary)}), dan jeda penyelesaian tagihan kredit/PayLater.",
                    "The ${signedMoney(gap)} divergence between actual cash movement and Flow stems from debt principal repayments (${money(pos.cash.debtPrincipal)}), net financing flows, cross-scope transfers (${money(pos.cash.boundary)}), and unsettled credit/PayLater timing."
                )
                val line3 = say(
                    "Surplus kas operasional setelah pokok tercatat ${money(pos.takeIf { it.coverage == FinancialCoverage.SUCCESS }?.cash?.surplus)} dengan pergerakan neto ke tabungan sebesar ${money(report.verifiedSavingsMovement)}. Perubahan tabungan tidak menambah atau mengurangi surplus operasional.",
                    "Operating cash surplus after principal stands at ${money(pos.takeIf { it.coverage == FinancialCoverage.SUCCESS }?.cash?.surplus)} with verified net savings movement of ${money(report.verifiedSavingsMovement)}. Savings transfers remain separate from operating surplus."
                )
                listOf(line1, line2, line3)
            }
        }

        val actionItems: List<String> = if (redacted) {
            listOf(
                say("1. Anggaran: tinjau alokasi kategori bulan depan pada menu Anggaran dan periksa kategori dengan varians bruto tertinggi sebelum menyetujui rencana baru.", "1. Budgets: review next-month category allocations in Budgets and inspect categories with positive gross variance before approving revisions."),
                say("2. Tagihan: pastikan seluruh kewajiban jatuh tempo tercatat dan berstatus lunas di menu Tagihan agar proyeksi arus kas tetap akurat.", "2. Bills: verify upcoming due items and settlement statuses in Bills so forward cashflow projections stay accurate."),
                say("3. Utang: pantau rasio cicilan terhadap pemasukan kas pada menu Pinjaman serta percepat pelunasan pokok bila beban melewati batas pribadi.", "3. Debt: monitor debt service burden relative to cash income in Loans and prioritize principal reduction when above target ceiling."),
                say("4. Dana Darurat & Tujuan: tinjau rekening cadangan likuid dan target bulan ketahanan di menu Tujuan. Gunakan Laporan Lengkap saat angka pribadi dibutuhkan.", "4. Emergency & Goals: audit designated liquid reserve accounts and runway targets in Goals. Re-export Full Report when personal figures are required.")
            )
        } else {
            val over = report.categories.filter { (it.variance ?: 0L) > 0L }.maxByOrNull { it.variance ?: 0L }
            val step1 = if (over != null) {
                say(
                    "1. Anggaran: evaluasi ${over.name} yang mencatat varians bruto ${money(over.variance)} di atas alokasi. Sesuaikan batas bulan depan di menu Anggaran (perubahan memerlukan persetujuan).",
                    "1. Budgets: review ${over.name}, which exceeded its allocation by ${money(over.variance)} gross. Rebalance next-month limits in Budgets (changes require approval)."
                )
            } else {
                say(
                    "1. Anggaran: disiplin belanja terjaga tanpa pelampauan target bruto. Tinjau kembali alokasi bulan depan di menu Anggaran untuk menyalurkan sisa ruang ke tabungan.",
                    "1. Budgets: spending discipline held with zero gross overruns. Review next-month allocations in Budgets to redirect headroom into savings."
                )
            }
            val due = report.debtDue
            val activeDueCount = due.rows.count { it.status == "Active" }
            val step2 = when {
                activeDueCount > 0 -> say(
                    "2. Tagihan: terdapat $activeDueCount kewajiban aktif belum dibayar senilai ${money(due.unpaid)} dalam periode ini. Jadwalkan penyelesaian di menu Tagihan.",
                    "2. Bills: $activeDueCount active unpaid obligations totaling ${money(due.unpaid)} remain in this period. Schedule settlement in Bills."
                )
                due.coverage == FinancialCoverage.INCOMPLETE -> say(
                    "2. Tagihan: cakupan jadwal tagihan belum lengkap. Verifikasi entri berulang di menu Tagihan dan Pinjaman.",
                    "2. Bills: obligation schedule coverage is incomplete. Verify recurring entries in Bills and Loans."
                )
                else -> say(
                    "2. Tagihan: tidak ada tagihan aktif tertunggak pada periode ini. Pertahankan pemantauan jatuh tempo di menu Tagihan.",
                    "2. Bills: no active unpaid bills remain for this period. Continue tracking upcoming schedules in Bills."
                )
            }
            val debtCeiling = report.health.preferences.debtServiceCeiling?.toBigDecimal() ?: BigDecimal("30")
            val step3 = when {
                report.ratioDebtService == null -> say(
                    "3. Utang: rasio beban utang belum tersedia karena rekonsiliasi kas tidak lengkap atau belum ada pemasukan kas.",
                    "3. Debt: debt service ratio is unavailable due to incomplete cash reconciliation or zero recorded cash income."
                )
                report.ratioDebtService > debtCeiling -> say(
                    "3. Utang: beban cicilan (${pct(report.ratioDebtService)}) melampaui batas ${debtCeiling.toPlainString()}%. Prioritaskan pelunasan pokok dan tahan komitmen kredit baru di Pinjaman.",
                    "3. Debt: debt service (${pct(report.ratioDebtService)}) exceeds the ${debtCeiling.toPlainString()}% ceiling. Prioritize principal paydown and pause new credit commitments in Loans."
                )
                else -> say(
                    "3. Utang: beban cicilan berada di ${pct(report.ratioDebtService)} (di bawah batas ${debtCeiling.toPlainString()}%). Pertahankan jadwal pelunasan di menu Pinjaman.",
                    "3. Debt: debt service stands at ${pct(report.ratioDebtService)} (within the ${debtCeiling.toPlainString()}% ceiling). Maintain scheduled repayments in Loans."
                )
            }
            val emergencyTarget = report.health.preferences.emergencyTarget ?: 6
            val step4 = when {
                report.health.emergencyMonths == null -> say(
                    "4. Dana Darurat & Tujuan: tetapkan rekening cadangan likuid dan kategori biaya esensial di asumsi laporan agar ketahanan dana darurat (target $emergencyTarget bulan) dapat dihitung.",
                    "4. Emergency & Goals: designate liquid reserve accounts and essential categories in report assumptions so emergency runway (target $emergencyTarget months) can be tracked."
                )
                report.health.emergencyMonths < BigDecimal(emergencyTarget) -> say(
                    "4. Dana Darurat & Tujuan: cadangan saat ini mencakup ${report.health.emergencyMonths} bulan dari target $emergencyTarget bulan. Arahkan surplus kas ke rekening cadangan di menu Tujuan.",
                    "4. Emergency & Goals: current reserve covers ${report.health.emergencyMonths} months versus the $emergencyTarget-month target. Route cash surplus toward reserve goals in Goals."
                )
                else -> say(
                    "4. Dana Darurat & Tujuan: cadangan mencapai ${report.health.emergencyMonths} bulan dan memenuhi target $emergencyTarget bulan. Pertahankan penyangga likuid dan tinjau tujuan jangka panjang di Tujuan.",
                    "4. Emergency & Goals: reserve reaches ${report.health.emergencyMonths} months, meeting the $emergencyTarget-month target. Preserve the liquid buffer and review long-term Goals."
                )
            }
            listOf(step1, step2, step3, step4)
        }

        // Pre-wrap text blocks so we know exact page count (4 base pages + any table overflow pages)
        textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        val narrativeWrapped = narrativeParagraphs.flatMap { wrap(it, textPaint, 9.2f, 495f) }
        val disciplineWrapped = disciplineLines.flatMap { wrap(it, textPaint, 9.0f, 495f) }
        val liquidityWrapped = liquidityNarrative.flatMap { wrap(it, textPaint, 9.0f, 495f) }
        val actionWrapped = actionItems.map { wrap(it, textPaint, 9.1f, 488f) }

        // Compute exact page count (4 base pages + any table overflow pages) using identical layout math
        val discBoxHSim = disciplineWrapped.size * 13.5f + 28f
        val topCatsHSim = if (redacted || topSpendingCats.isEmpty()) 34f else topSpendingCats.size * 22f + 6f
        var simY = 100f + 20f + 16f + topCatsHSim + discBoxHSim + 16f + 14f + 21f
        var extraTablePages = 0
        if (!redacted && report.categories.isNotEmpty()) {
            repeat(report.categories.size) {
                if (simY + 17f > 788f) {
                    extraTablePages++
                    simY = 100f + 14f + 21f
                }
                simY += 17f
            }
        }
        val totalPages = 4 + extraTablePages

        var pageNum = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun drawFooter(p: PdfDocument.Page, pNumber: Int) {
            val c = p.canvas
            strokePaint.color = cardBorder
            strokePaint.strokeWidth = 0.7f
            c.drawLine(36f, 800f, 559f, 800f, strokePaint)
            strokePaint.strokeWidth = 0.8f

            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 8f
            textPaint.color = muted
            textPaint.textAlign = Paint.Align.LEFT
            c.drawText(say("Dibuat offline oleh arq. · Buku kas lokal privat", "Generated offline by arq. · Private local ledger"), 36f, 818f, textPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.color = slate
            textPaint.textAlign = Paint.Align.RIGHT
            c.drawText(say("Halaman $pNumber / $totalPages", "Page $pNumber / $totalPages"), 559f, 818f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun drawHeader(p: PdfDocument.Page, pNumber: Int, headerTag: String) {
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
            textPaint.textSize = 14.5f
            c.drawText(say("Laporan Keuangan Eksekutif", "Executive Financial Report"), 84f, 35f, textPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 9f
            textPaint.color = Color.rgb(205, 206, 198)
            val badge = if (redacted) say("Edisi Tersamarkan", "Redacted Edition") else say("Laporan Lengkap", "Full Report")
            val subtitle = fitText("${report.month}  ·  ${say("per", "as of")} ${report.period.asOf}  ·  ${report.period.zone}  ·  $badge", textPaint, 390f)
            c.drawText(subtitle, 36f, 57f, textPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 8.5f
            textPaint.color = goldSoft
            textPaint.textAlign = Paint.Align.RIGHT
            c.drawText("$headerTag  ·  #$pNumber", 559f, 35f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun finishCurrentPage() {
            page?.let {
                drawFooter(it, pageNum)
                doc.finishPage(it)
                page = null
            }
        }

        fun startPage(headerTag: String) {
            finishCurrentPage()
            pageNum++
            val created = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
            page = created
            drawHeader(created, pageNum, headerTag)
            y = 100f
        }

        fun sectionTitle(num: String, title: String) {
            val c = page!!.canvas
            fillPaint.color = gold
            c.drawRect(36f, y - 10f, 40f, y + 3f, fillPaint)
            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 12.5f
            textPaint.color = slate
            textPaint.textAlign = Paint.Align.LEFT
            c.drawText("$num. $title", 48f, y + 1f, textPaint)
            y += 20f
        }

        try {
            // =========================================================================
            // PAGE 1 — EXECUTIVE SUMMARY & CASHFLOW PULSE
            // =========================================================================
            startPage(say("01 / Ringkasan", "01 / Summary"))
            val c1 = page!!.canvas
            sectionTitle("1", say("Ringkasan eksekutif", "Executive summary"))

            // 4 KPI Hero Cards with MoM comparison subtitle
            val bandLabel = when {
                redacted -> say("Tersamarkan", "Redacted")
                savingsRate == null -> say("Belum tersedia", "Unavailable")
                savingsRate >= BigDecimal("20") -> say("Sehat", "Healthy")
                savingsRate >= BigDecimal("10") -> say("Moderat", "Moderate")
                savingsRate >= BigDecimal.ZERO -> say("Ketat", "Tight")
                else -> say("Defisit", "Deficit")
            }
            val srAccent = when {
                redacted || savingsRate == null -> muted
                savingsRate >= BigDecimal("20") -> mint
                savingsRate >= BigDecimal("10") -> gold
                else -> coral
            }
            val kpis = listOf(
                Triple(say("Pemasukan tercatat", "Recorded income"), money(current.income), Triple(mint, say("bln lalu", "prev") + " " + money(previous.income), slate)),
                Triple(say("Pengeluaran bersih", "Net spending"), money(current.spending), Triple(gold, say("bln lalu", "prev") + " " + money(previous.spending), slate)),
                Triple(say("Selisih Flow", "Flow difference"), money(current.difference), Triple(if (current.difference >= 0L) mint else coral, "MoM " + signedMoney(diffDelta), if (diffDelta >= 0L) mint else coral)),
                Triple(say("Rasio tabungan", "Savings rate"), pct(savingsRate), Triple(srAccent, say("Status: ", "Status: ") + bandLabel, srAccent))
            )
            val cardW = 124f
            val gap = 9f
            kpis.forEachIndexed { idx, (label, valStr, meta) ->
                val (accent, subStr, subColor) = meta
                val x = 36f + idx * (cardW + gap)
                val rect = RectF(x, y, x + cardW, y + 70f)
                fillPaint.color = cardFill
                c1.drawRoundRect(rect, 8f, 8f, fillPaint)
                strokePaint.color = cardBorder
                c1.drawRoundRect(rect, 8f, 8f, strokePaint)
                fillPaint.color = accent
                c1.drawRoundRect(RectF(x, y, x + 3.5f, y + 70f), 2f, 2f, fillPaint)

                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 8f
                textPaint.color = muted
                c1.drawText(fitText(label, textPaint, cardW - 14f), x + 10f, y + 17f, textPaint)

                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 11f
                textPaint.color = slate
                c1.drawText(fitText(valStr, textPaint, cardW - 14f), x + 10f, y + 38f, textPaint)

                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 7.5f
                textPaint.color = if (redacted) muted else subColor
                c1.drawText(fitText(subStr, textPaint, cardW - 14f), x + 10f, y + 57f, textPaint)
            }
            y += 88f

            // Executive Narrative Elaboration Box
            val narrBoxH = narrativeWrapped.size * 14f + 34f
            val narrRect = RectF(36f, y, 559f, y + narrBoxH)
            fillPaint.color = cardFill
            c1.drawRoundRect(narrRect, 8f, 8f, fillPaint)
            strokePaint.color = gold
            c1.drawRoundRect(narrRect, 8f, 8f, strokePaint)
            fillPaint.color = obsidian
            c1.drawRoundRect(RectF(36f, y, 40f, y + narrBoxH), 2f, 2f, fillPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 9.5f
            textPaint.color = slate
            c1.drawText(say("Elaborasi Ringkasan Eksekutif", "Executive Narrative Elaboration"), 48f, y + 17f, textPaint)

            var ny = y + 33f
            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 9.2f
            textPaint.color = slate
            narrativeWrapped.forEach { lineText ->
                c1.drawText(lineText, 48f, ny, textPaint)
                ny += 14f
            }
            y += narrBoxH + 22f

            // Monthly Cashflow Comparison Chart (Current vs Previous Income, Spending, Net Difference)
            fillPaint.color = gold
            c1.drawRect(36f, y - 9f, 40f, y + 3f, fillPaint)
            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 11.5f
            textPaint.color = slate
            c1.drawText(say("Perbandingan Arus Kas Bulanan (Bulan Ini vs Bulan Lalu)", "Monthly Cashflow Comparison (Current vs Previous)"), 48f, y + 1f, textPaint)
            y += 20f

            val maxCash = maxOf(
                current.income, current.spending, abs(current.difference),
                previous.income, previous.spending, abs(previous.difference), 1L
            ).toFloat()
            val compRows = listOf(
                Triple(say("Pemasukan bulan ini", "Current income"), current.income, mint),
                Triple(say("Pemasukan bulan lalu", "Previous income"), previous.income, mintSoft),
                Triple(say("Pengeluaran bulan ini", "Current spending"), current.spending, coral),
                Triple(say("Pengeluaran bulan lalu", "Previous spending"), previous.spending, coralSoft),
                Triple(say("Selisih neto bulan ini", "Current net difference"), current.difference, if (current.difference >= 0L) mint else coral),
                Triple(say("Selisih neto bulan lalu", "Previous net difference"), previous.difference, if (previous.difference >= 0L) mintSoft else coralSoft)
            )
            compRows.forEach { (label, amount, barColor) ->
                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 9.2f
                textPaint.color = slate
                c1.drawText(label, 36f, y + 10f, textPaint)

                val trackX = 188f
                val trackW = 242f
                fillPaint.color = zebraFill
                c1.drawRoundRect(RectF(trackX, y + 2f, trackX + trackW, y + 12f), 4f, 4f, fillPaint)
                if (!redacted && amount != 0L) {
                    val w = ((abs(amount).toFloat() / maxCash) * trackW).coerceIn(5f, trackW)
                    fillPaint.color = barColor
                    c1.drawRoundRect(RectF(trackX, y + 2f, trackX + w, y + 12f), 4f, 4f, fillPaint)
                }
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 9.2f
                textPaint.color = if (!redacted && amount < 0L) coral else slate
                textPaint.textAlign = Paint.Align.RIGHT
                c1.drawText(money(amount), 559f, y + 10f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 22f
            }

            // =========================================================================
            // PAGE 2 — SPENDING MIX, BUDGET DISCIPLINE & VARIANCE ANALYSIS
            // =========================================================================
            startPage(say("02 / Pengeluaran", "02 / Spending"))
            val c2 = page!!.canvas
            sectionTitle("2", say("Pengeluaran dan varians anggaran", "Spending and budget variance"))

            // Top Spending Categories Chart
            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 10.5f
            textPaint.color = slate
            c2.drawText(say("Kategori Pengeluaran Terbesar (% Pengeluaran & % Pemasukan)", "Top Spending Categories (% of Spending & % of Income)"), 36f, y + 2f, textPaint)
            y += 16f

            if (redacted || topSpendingCats.isEmpty()) {
                fillPaint.color = cardFill
                c2.drawRoundRect(RectF(36f, y, 559f, y + 26f), 6f, 6f, fillPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 9f
                textPaint.color = muted
                c2.drawText(
                    if (redacted) say("Nama kategori dan distribusi proporsional disembunyikan pada edisi tersamarkan.", "Category names and proportional shares are withheld in the redacted edition.")
                    else say("Belum ada pengeluaran kategori tercatat pada periode ini.", "No category spending recorded for this period."),
                    46f, y + 16f, textPaint
                )
                y += 34f
            } else {
                val maxCat = topSpendingCats.maxOf { it.net }.coerceAtLeast(1L).toFloat()
                val totalSpend = current.spending.coerceAtLeast(1L)
                topSpendingCats.forEach { cat ->
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textPaint.textSize = 9f
                    textPaint.color = slate
                    c2.drawText(fitText(cat.name, textPaint, 132f), 36f, y + 10f, textPaint)

                    val trackX = 175f
                    val trackW = 190f
                    fillPaint.color = zebraFill
                    c2.drawRoundRect(RectF(trackX, y + 2f, trackX + trackW, y + 11f), 4f, 4f, fillPaint)
                    val barW = ((cat.net.toFloat() / maxCat) * trackW).coerceIn(4f, trackW)
                    fillPaint.color = gold
                    c2.drawRoundRect(RectF(trackX, y + 2f, trackX + barW, y + 11f), 4f, 4f, fillPaint)

                    val shareSpend = FinancialReport.ratio(cat.net, totalSpend)
                    val shareInc = if (current.income > 0L) FinancialReport.ratio(cat.net, current.income) else null
                    val rightLabel = if (shareInc != null) "${money(cat.net)}  (${pct(shareSpend)} · ${pct(shareInc)} inc)"
                    else "${money(cat.net)}  (${pct(shareSpend)})"
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    textPaint.textSize = 8.5f
                    textPaint.color = slate
                    textPaint.textAlign = Paint.Align.RIGHT
                    c2.drawText(rightLabel, 559f, y + 10f, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    y += 22f
                }
                y += 6f
            }

            // Budget Discipline Analysis Callout
            val discBoxH = disciplineWrapped.size * 13.5f + 28f
            val discRect = RectF(36f, y, 559f, y + discBoxH)
            fillPaint.color = cardFill
            c2.drawRoundRect(discRect, 8f, 8f, fillPaint)
            strokePaint.color = cardBorder
            c2.drawRoundRect(discRect, 8f, 8f, strokePaint)
            fillPaint.color = mint
            c2.drawRoundRect(RectF(36f, y, 39.5f, y + discBoxH), 2f, 2f, fillPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 9.5f
            textPaint.color = slate
            c2.drawText(say("Elaborasi Disiplin Anggaran", "Budget Discipline Analysis"), 48f, y + 16f, textPaint)
            var dy = y + 30f
            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 9f
            textPaint.color = slate
            disciplineWrapped.forEach { lineText ->
                c2.drawText(lineText, 48f, dy, textPaint)
                dy += 13.5f
            }
            y += discBoxH + 16f

            // Spending & Budget Variance Table
            fun drawVarianceTableHeader(cv: android.graphics.Canvas, yPos: Float): Float {
                fillPaint.color = obsidian
                cv.drawRoundRect(RectF(36f, yPos, 559f, yPos + 18f), 4f, 4f, fillPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 8.3f
                textPaint.color = Color.WHITE
                cv.drawText(say("Kategori", "Category"), 42f, yPos + 12f, textPaint)
                textPaint.textAlign = Paint.Align.RIGHT
                cv.drawText(say("Bersih", "Net"), 270f, yPos + 12f, textPaint)
                cv.drawText(say("Bruto", "Gross"), 365f, yPos + 12f, textPaint)
                cv.drawText(say("Alokasi", "Assigned"), 460f, yPos + 12f, textPaint)
                cv.drawText(say("Varians", "Variance"), 553f, yPos + 12f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                return yPos + 21f
            }

            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 10.5f
            textPaint.color = slate
            c2.drawText(say("Tabel Pengeluaran & Varians Anggaran", "Spending & Budget Variance Table"), 36f, y + 2f, textPaint)
            y += 14f
            y = drawVarianceTableHeader(c2, y)

            if (redacted || report.categories.isEmpty()) {
                val cv = page!!.canvas
                fillPaint.color = zebraFill
                cv.drawRect(36f, y - 2f, 559f, y + 15f, fillPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 8.8f
                textPaint.color = muted
                cv.drawText(if (redacted) "••••" else say("Belum ada kategori pengeluaran", "No spending categories"), 42f, y + 10f, textPaint)
                textPaint.textAlign = Paint.Align.RIGHT
                val cellText = if (redacted) "••••" else "—"
                cv.drawText(cellText, 270f, y + 10f, textPaint)
                cv.drawText(cellText, 365f, y + 10f, textPaint)
                cv.drawText(cellText, 460f, y + 10f, textPaint)
                cv.drawText(cellText, 553f, y + 10f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
            } else {
                report.categories.forEachIndexed { idx, item ->
                    if (y + 17f > 788f) {
                        startPage(say("02 / Pengeluaran (lanjutan)", "02 / Spending (cont.)"))
                        textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                        textPaint.textSize = 10.5f
                        textPaint.color = slate
                        page!!.canvas.drawText(say("Tabel Pengeluaran & Varians Anggaran (lanjutan)", "Spending & Budget Variance Table (continued)"), 36f, y + 2f, textPaint)
                        y += 14f
                        y = drawVarianceTableHeader(page!!.canvas, y)
                    }
                    val cv = page!!.canvas
                    if (idx % 2 == 1) {
                        fillPaint.color = zebraFill
                        cv.drawRect(36f, y - 2f, 559f, y + 14f, fillPaint)
                    }
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textPaint.textSize = 8.8f
                    textPaint.color = slate
                    cv.drawText(fitText(item.name, textPaint, 138f), 42f, y + 9f, textPaint)
                    textPaint.textAlign = Paint.Align.RIGHT
                    cv.drawText(money(item.net), 270f, y + 9f, textPaint)
                    cv.drawText(money(item.gross), 365f, y + 9f, textPaint)
                    cv.drawText(if (item.assigned == null) "—" else money(item.assigned), 460f, y + 9f, textPaint)
                    textPaint.color = when {
                        item.variance == null -> muted
                        item.variance!! > 0L -> coral
                        else -> mint
                    }
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    cv.drawText(if (item.variance == null) "—" else signedMoney(item.variance), 553f, y + 9f, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    y += 17f
                }
            }

            // =========================================================================
            // PAGE 3 — INCOME BREAKDOWN, LIQUIDITY & CASH POSITION ELABORATION
            // =========================================================================
            startPage(say("03 / Likuiditas", "03 / Liquidity"))
            val c3 = page!!.canvas
            sectionTitle("3", say("Rincian pemasukan", "Income breakdown"))

            val incomeEntries = if (redacted) emptyList() else report.incomeByCategory.toList().sortedByDescending { it.second }
            if (redacted || incomeEntries.isEmpty()) {
                fillPaint.color = cardFill
                c3.drawRoundRect(RectF(36f, y, 559f, y + 36f), 6f, 6f, fillPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 9f
                textPaint.color = muted
                c3.drawText(
                    if (redacted) say("Sumber pemasukan & nominal disembunyikan pada edisi tersamarkan. Transfer antar rekening tetap dikecualikan.", "Income sources and figures are withheld in the redacted edition. Inter-account transfers remain excluded.")
                    else say("Belum ada pemasukan tercatat pada periode ini. Transfer antar rekening tidak dihitung sebagai pemasukan.", "No recorded income for this period. Transfers between accounts are excluded."),
                    46f, y + 21f, textPaint
                )
                y += 48f
            } else {
                val topIncome = incomeEntries.take(6)
                val maxInc = topIncome.maxOf { it.second }.coerceAtLeast(1L).toFloat()
                topIncome.forEach { (sourceName, amt) ->
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textPaint.textSize = 9f
                    textPaint.color = slate
                    c3.drawText(fitText(sourceName, textPaint, 138f), 36f, y + 10f, textPaint)

                    val trackX = 182f
                    val trackW = 212f
                    fillPaint.color = zebraFill
                    c3.drawRoundRect(RectF(trackX, y + 2f, trackX + trackW, y + 11f), 4f, 4f, fillPaint)
                    if (amt > 0L) {
                        val barW = ((amt.toFloat() / maxInc) * trackW).coerceIn(4f, trackW)
                        fillPaint.color = mint
                        c3.drawRoundRect(RectF(trackX, y + 2f, trackX + barW, y + 11f), 4f, 4f, fillPaint)
                    }
                    val share = FinancialReport.ratio(amt, current.income)
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    textPaint.textSize = 8.8f
                    textPaint.color = slate
                    textPaint.textAlign = Paint.Align.RIGHT
                    c3.drawText("${money(amt)}  (${pct(share)})", 559f, y + 10f, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    y += 20f
                }
                if (incomeEntries.size > 6) {
                    val restSum = incomeEntries.drop(6).sumOf { it.second }
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textPaint.textSize = 8.5f
                    textPaint.color = muted
                    c3.drawText(say("+ ${incomeEntries.size - 6} sumber lainnya: ${money(restSum)}", "+ ${incomeEntries.size - 6} additional sources: ${money(restSum)}"), 36f, y + 8f, textPaint)
                    y += 16f
                }
                y += 10f
            }

            // Liquidity & Cash Movement Statement (2-Column Cards)
            sectionTitle("4", say("Likuiditas, alokasi, dan posisi aset", "Liquidity, allocations and asset position"))

            val pos = report.position
            val leftItems = listOf(
                say("Aset tercatat akhir periode", "Closing tracked assets") to money(report.trackedAssets),
                say("Saldo likuid awal", "Opening liquid balance") to money(pos?.opening),
                say("Saldo likuid akhir", "Closing liquid balance") to money(pos?.closing),
                say("Pemasukan kas tercatat", "Recorded cash income") to money(pos?.cash?.income),
                say("Pengeluaran kas operasional", "Net operating cash spending") to money(pos?.cash?.operatingSpending),
                say("Pembayaran pokok utang", "Debt principal paid") to money(pos?.cash?.debtPrincipal)
            )
            val rightItems = listOf(
                say("Surplus kas operasional", "Operating cash surplus") to money(pos?.takeIf { it.coverage == FinancialCoverage.SUCCESS }?.cash?.surplus),
                say("Arus pembiayaan masuk", "Financing inflows") to money(pos?.cash?.financingIn),
                say("Arus pembiayaan keluar", "Financing outflows") to money(pos?.cash?.financingOut),
                say("Transfer lintas cakupan", "Cross-scope transfers") to money(pos?.cash?.boundary),
                say("Penyesuaian saldo", "Balance adjustments") to money(pos?.cash?.adjustments),
                say("Pergerakan neto tabungan", "Verified net savings movement") to money(report.verifiedSavingsMovement),
                say("Bunga tercatat di pemasukan", "Recorded interest yield") to money(report.recordedYield)
            )

            val colW = 256f
            val colGap = 11f
            val stmtH = maxOf(leftItems.size, rightItems.size) * 21f + 34f
            listOf(
                Triple(36f, say("Saldo & Arus Kas Operasional", "Balances & Operating Cash"), leftItems),
                Triple(36f + colW + colGap, say("Surplus, Pembiayaan & Tabungan", "Surplus, Financing & Savings"), rightItems)
            ).forEach { (cx, colTitle, rows) ->
                val rect = RectF(cx, y, cx + colW, y + stmtH)
                fillPaint.color = cardFill
                c3.drawRoundRect(rect, 8f, 8f, fillPaint)
                strokePaint.color = cardBorder
                c3.drawRoundRect(rect, 8f, 8f, strokePaint)

                fillPaint.color = obsidian
                c3.drawRoundRect(RectF(cx, y, cx + colW, y + 22f), 6f, 6f, fillPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 8.5f
                textPaint.color = gold
                c3.drawText(colTitle, cx + 10f, y + 14f, textPaint)

                var ry = y + 36f
                rows.forEachIndexed { idx, (lbl, valTxt) ->
                    if (idx % 2 == 1) {
                        fillPaint.color = zebraFill
                        c3.drawRect(cx + 4f, ry - 10f, cx + colW - 4f, ry + 7f, fillPaint)
                    }
                    textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    textPaint.textSize = 8.2f
                    textPaint.color = muted
                    c3.drawText(fitText(lbl, textPaint, 140f), cx + 10f, ry, textPaint)

                    textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    textPaint.textSize = 8.3f
                    textPaint.color = slate
                    textPaint.textAlign = Paint.Align.RIGHT
                    c3.drawText(fitText(valTxt, textPaint, 95f), cx + colW - 10f, ry, textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                    ry += 21f
                }
            }
            y += stmtH + 12f

            if (!redacted && pos?.coverage == FinancialCoverage.INCOMPLETE) {
                fillPaint.color = Color.rgb(252, 239, 236)
                c3.drawRoundRect(RectF(36f, y, 559f, y + 22f), 6f, 6f, fillPaint)
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 8.5f
                textPaint.color = coral
                c3.drawText(
                    say("Catatan rekonsiliasi: selisih pergerakan kas sebesar ${money(pos.unreconciled)} belum terjelaskan.", "Reconciliation notice: cash movement has an unreconciled gap of ${money(pos.unreconciled)}."),
                    46f, y + 14f, textPaint
                )
                y += 30f
            }

            // Liquidity Position Elaboration Box
            val liqBoxH = liquidityWrapped.size * 13.5f + 28f
            val liqRect = RectF(36f, y, 559f, y + liqBoxH)
            fillPaint.color = cardFill
            c3.drawRoundRect(liqRect, 8f, 8f, fillPaint)
            strokePaint.color = gold
            c3.drawRoundRect(liqRect, 8f, 8f, strokePaint)
            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 9.5f
            textPaint.color = slate
            c3.drawText(say("Elaborasi Posisi Likuiditas & Runway Aktual", "Liquidity Position & Cash Runway Elaboration"), 48f, y + 16f, textPaint)
            var ly = y + 30f
            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 9f
            textPaint.color = slate
            liquidityWrapped.forEach { lineText ->
                c3.drawText(lineText, 48f, ly, textPaint)
                ly += 13.5f
            }

            // =========================================================================
            // PAGE 4 — FINANCIAL HEALTH SCORECARD, OBLIGATIONS & ACTION PLAN
            // =========================================================================
            startPage(say("04 / Kesehatan & Rencana", "04 / Health & Plan"))
            val c4 = page!!.canvas
            sectionTitle("5", say("Indikator kesehatan finansial", "Financial health indicators"))

            val prefs = report.health.preferences
            val surplusTarget = prefs.cashSurplusTarget?.toBigDecimal() ?: BigDecimal("20")
            val debtCeiling = prefs.debtServiceCeiling?.toBigDecimal() ?: BigDecimal("30")
            val emergencyTarget = prefs.emergencyTarget ?: 6

            val surplusStatus = when {
                redacted -> say("Tersamarkan", "Redacted") to muted
                report.ratioCashSurplus == null -> say("Belum diatur", "Unconfigured") to muted
                report.ratioCashSurplus >= surplusTarget -> say("Sehat", "Healthy") to mint
                else -> say("Pantau", "Watch") to coral
            }
            val debtStatus = when {
                redacted -> say("Tersamarkan", "Redacted") to muted
                report.ratioDebtService == null -> say("Belum diatur", "Unconfigured") to muted
                report.ratioDebtService <= debtCeiling -> say("Sehat", "Healthy") to mint
                else -> say("Pantau", "Watch") to coral
            }
            val costSum = if (!redacted && (report.health.essentialBurden != null || report.health.discretionaryBurden != null)) {
                (report.health.essentialBurden ?: BigDecimal.ZERO) + (report.health.discretionaryBurden ?: BigDecimal.ZERO)
            } else null
            val costStatus = when {
                redacted -> say("Tersamarkan", "Redacted") to muted
                costSum == null -> say("Belum diatur", "Unconfigured") to muted
                costSum <= BigDecimal("80") -> say("Sehat", "Healthy") to mint
                else -> say("Pantau", "Watch") to coral
            }
            val emergencyStatus = when {
                redacted -> say("Tersamarkan", "Redacted") to muted
                report.health.emergencyMonths == null -> say("Belum diatur", "Unconfigured") to muted
                report.health.emergencyMonths >= BigDecimal(emergencyTarget) -> say("Sehat", "Healthy") to mint
                else -> say("Pantau", "Watch") to coral
            }

            val gauges = listOf(
                GaugeSpec(
                    title = say("Rasio Surplus Kas", "Cash Surplus Ratio"),
                    valueText = pct(report.ratioCashSurplus),
                    progress = if (redacted || report.ratioCashSurplus == null) 0f else (report.ratioCashSurplus.toFloat() / 40f).coerceIn(0f, 1f),
                    badgeText = surplusStatus.first,
                    badgeColor = surplusStatus.second,
                    footnote = if (redacted) say("Target pribadi disembunyikan", "Personal target withheld")
                    else say("Target: >= ${surplusTarget.toPlainString()}% pemasukan kas", "Target: >= ${surplusTarget.toPlainString()}% of cash income")
                ),
                GaugeSpec(
                    title = say("Beban Cicilan & Utang", "Debt Service Burden"),
                    valueText = pct(report.ratioDebtService),
                    progress = if (redacted || report.ratioDebtService == null) 0f else (report.ratioDebtService.toFloat() / 50f).coerceIn(0f, 1f),
                    badgeText = debtStatus.first,
                    badgeColor = debtStatus.second,
                    footnote = if (redacted) say("Batas pribadi disembunyikan", "Personal ceiling withheld")
                    else say("Batas sehat: <= ${debtCeiling.toPlainString()}% pemasukan kas", "Healthy ceiling: <= ${debtCeiling.toPlainString()}% of cash income")
                ),
                GaugeSpec(
                    title = say("Biaya Esensial vs Diskresioner", "Essential vs Discretionary Share"),
                    valueText = if (redacted) "••% / ••%" else "${pct(report.health.essentialBurden)} / ${pct(report.health.discretionaryBurden)}",
                    progress = if (redacted || report.health.essentialBurden == null) 0f else (report.health.essentialBurden.toFloat() / 100f).coerceIn(0f, 1f),
                    secondaryProgress = if (redacted || report.health.discretionaryBurden == null) 0f else (report.health.discretionaryBurden.toFloat() / 100f).coerceIn(0f, 1f),
                    badgeText = costStatus.first,
                    badgeColor = costStatus.second,
                    footnote = if (redacted) say("Pemetaan kategori disembunyikan", "Category mapping withheld")
                    else say("Acuan ideal: esensial <= 50%, diskresioner <= 30%", "Guideline: essential <= 50%, discretionary <= 30%")
                ),
                GaugeSpec(
                    title = say("Ketahanan Dana Darurat", "Emergency Fund Runway"),
                    valueText = if (redacted) "••" else report.health.emergencyMonths?.let { "$it ${say("bln", "mo")}" } ?: "—",
                    progress = if (redacted || report.health.emergencyMonths == null) 0f else (report.health.emergencyMonths.toFloat() / emergencyTarget.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
                    badgeText = emergencyStatus.first,
                    badgeColor = emergencyStatus.second,
                    footnote = if (redacted) say("Cadangan & dasar biaya disembunyikan", "Reserve & cost basis withheld")
                    else say("Cadangan ${money(report.health.emergencyReserve)} · target $emergencyTarget bln", "Reserve ${money(report.health.emergencyReserve)} · target $emergencyTarget mo")
                )
            )

            val gW = 256f
            val gH = 78f
            val gGap = 11f
            gauges.forEachIndexed { idx, g ->
                val col = idx % 2
                val row = idx / 2
                val gx = 36f + col * (gW + gGap)
                val gy = y + row * (gH + 10f)
                val rect = RectF(gx, gy, gx + gW, gy + gH)
                fillPaint.color = cardFill
                c4.drawRoundRect(rect, 8f, 8f, fillPaint)
                strokePaint.color = cardBorder
                c4.drawRoundRect(rect, 8f, 8f, strokePaint)

                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 9f
                textPaint.color = slate
                c4.drawText(fitText(g.title, textPaint, 160f), gx + 12f, gy + 18f, textPaint)

                // Status badge pill
                textPaint.textSize = 7.5f
                val badgeW = textPaint.measureText(g.badgeText) + 14f
                val badgeRect = RectF(gx + gW - 10f - badgeW, gy + 8f, gx + gW - 10f, gy + 22f)
                fillPaint.color = Color.argb(36, Color.red(g.badgeColor), Color.green(g.badgeColor), Color.blue(g.badgeColor))
                c4.drawRoundRect(badgeRect, 7f, 7f, fillPaint)
                textPaint.color = g.badgeColor
                textPaint.textAlign = Paint.Align.CENTER
                c4.drawText(g.badgeText, badgeRect.centerX(), gy + 17.5f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT

                // Primary value
                textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textPaint.textSize = 12.5f
                textPaint.color = slate
                c4.drawText(g.valueText, gx + 12f, gy + 38f, textPaint)

                // Progress track
                val barX = gx + 12f
                val barY = gy + 47f
                val barTotalW = gW - 24f
                fillPaint.color = zebraFill
                c4.drawRoundRect(RectF(barX, barY, barX + barTotalW, barY + 7f), 3.5f, 3.5f, fillPaint)
                if (g.progress > 0f) {
                    val primaryW = (g.progress * barTotalW).coerceIn(4f, barTotalW)
                    fillPaint.color = g.badgeColor
                    c4.drawRoundRect(RectF(barX, barY, barX + primaryW, barY + 7f), 3.5f, 3.5f, fillPaint)
                    if (g.secondaryProgress > 0f) {
                        val rem = (barTotalW - primaryW).coerceAtLeast(0f)
                        val secW = (g.secondaryProgress * barTotalW).coerceAtMost(rem)
                        if (secW > 2f) {
                            fillPaint.color = blueAccent
                            c4.drawRoundRect(RectF(barX + primaryW + 1.5f, barY, barX + primaryW + secW, barY + 7f), 3.5f, 3.5f, fillPaint)
                        }
                    }
                }

                textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                textPaint.textSize = 7.8f
                textPaint.color = muted
                c4.drawText(fitText(g.footnote, textPaint, gW - 24f), gx + 12f, gy + 69f, textPaint)
            }
            y += 2 * (gH + 10f) + 6f

            // Unpaid Period Obligations Summary
            val due = report.debtDue
            val activeDue = due.rows.filter { it.status == "Active" }
            val obBoxH = 44f
            val obRect = RectF(36f, y, 559f, y + obBoxH)
            fillPaint.color = cardFill
            c4.drawRoundRect(obRect, 8f, 8f, fillPaint)
            strokePaint.color = cardBorder
            c4.drawRoundRect(obRect, 8f, 8f, strokePaint)
            fillPaint.color = if (!redacted && activeDue.isNotEmpty()) coral else mint
            c4.drawRoundRect(RectF(36f, y, 39.5f, y + obBoxH), 2f, 2f, fillPaint)

            textPaint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textPaint.textSize = 9.2f
            textPaint.color = slate
            c4.drawText(say("Ringkasan Kewajiban Periode Berjalan", "Unpaid Period Obligations Summary"), 48f, y + 16f, textPaint)
            textPaint.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textPaint.textSize = 8.8f
            textPaint.color = muted
            val obLine = when {
                redacted -> say(
                    "Nominal kewajiban belum dibayar dan status tagihan per jadwal disembunyikan pada edisi tersamarkan.",
                    "Unpaid obligation amounts and active schedule counts are withheld in the redacted edition."
                )
                activeDue.isNotEmpty() -> say(
                    "${activeDue.size} kewajiban aktif belum dibayar tercatat dengan total ${money(due.unpaid)}.",
                    "${activeDue.size} active unpaid obligations recorded totaling ${money(due.unpaid)}."
                )
                due.coverage == FinancialCoverage.INCOMPLETE -> say(
                    "Cakupan jadwal tagihan/pinjaman belum lengkap. Tinjau menu Tagihan dan Pinjaman.",
                    "Schedule coverage is incomplete. Review Bills and Loans."
                )
                else -> say(
                    "Tidak ada kewajiban aktif belum dibayar tercatat pada jendela periode ini.",
                    "No active unpaid obligations recorded in this period window."
                )
            }
            c4.drawText(fitText(obLine, textPaint, 498f), 48f, y + 32f, textPaint)
            y += obBoxH + 18f

            // Findings & Action Plan (exact title preserved for Release2BudgetPlanTest!)
            sectionTitle("6", say("Temuan dan rencana tindakan", "Findings and action plan"))

            val totalActionLines = actionWrapped.sumOf { it.size }
            val actionBoxH = totalActionLines * 14f + actionWrapped.size * 5f + 22f
            val actionRect = RectF(36f, y, 559f, y + actionBoxH)
            fillPaint.color = cardFill
            c4.drawRoundRect(actionRect, 8f, 8f, fillPaint)
            strokePaint.color = gold
            c4.drawRoundRect(actionRect, 8f, 8f, strokePaint)

            var ay = y + 18f
            actionWrapped.forEach { blockLines ->
                blockLines.forEachIndexed { lineIdx, lineText ->
                    textPaint.typeface = Typeface.create("sans-serif", if (lineIdx == 0) Typeface.BOLD else Typeface.NORMAL)
                    textPaint.textSize = 9.1f
                    textPaint.color = slate
                    c4.drawText(lineText, 48f, ay, textPaint)
                    ay += 14f
                }
                ay += 5f
            }

            finishCurrentPage()
            return ByteArrayOutputStream().use { stream -> doc.writeTo(stream); stream.toByteArray() }
        } finally {
            doc.close()
        }
    }

    private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        val clean = text.replace(Regex("[\\r\\n\\t]"), " ").trim()
        if (clean.isEmpty() || paint.measureText(clean) <= maxWidth) return clean
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        val count = paint.breakText(clean, true, (maxWidth - ellW).coerceAtLeast(1f), null)
        return if (count <= 0) ellipsis else clean.substring(0, count).trimEnd() + ellipsis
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
