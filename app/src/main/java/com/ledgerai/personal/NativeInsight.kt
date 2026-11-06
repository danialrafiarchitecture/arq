package com.ledgerai.personal

import java.time.YearMonth

/** Specific, computed interpretation while the model is unavailable; never labelled AI output. */
object NativeInsight {
    fun goalAction(s:FinancialSnapshot,goal:Goal,language:String):String {
        val linked=s.accounts.firstOrNull {it.id==goal.account&&it.type=="Savings"}
        return if(linked==null) {
            if(language=="en")"Link this goal to a savings account so future contributions can update progress."
            else "Hubungkan tujuan ini ke rekening tabungan agar kontribusi berikutnya dapat memperbarui progres."
        } else if(language=="en")"Transfer into ${linked.name} and allocate it to this goal to update progress."
        else "Transfer ke ${linked.name} dan alokasikan ke tujuan ini untuk memperbarui progres."
    }
    fun summary(s:FinancialSnapshot,page:String,m:YearMonth,language:String):String {
        val id=language!="en"
        fun say(a:String,b:String)=if(id)a else b
        fun money(v:Long)=Money.format(v)
        fun category(name:String)=if(id)UiCopy.text(name)else name
        val rows=FinancialAgent.rows(s,m)
        val expenses=rows.filter {it.type=="Expense"}
        val income=rows.filter {it.type=="Income"}.sumOf {it.amount}
        val spent=Finance.total(rows,"Expense",m)
        when(page) {
            "Transactions"->{
                val largest=expenses.maxByOrNull {it.amount}?:return say("Belum ada pengeluaran periode ini untuk dibandingkan. Transaksi antar-rekening tidak dihitung sebagai belanja.","There are no expenses this period to compare. Transfers between your accounts are not spending.")
                val duplicates=expenses.groupBy {Triple(Taxonomy.normalized(it.merchant),it.date,it.amount)}.values.firstOrNull {it.size>1}
                if(duplicates!=null) {
                    val e=duplicates.first()
                    return say("Ada ${duplicates.size} catatan ${e.merchant} sebesar ${money(e.amount)} pada ${e.date}. Periksa apakah ini pembayaran terpisah atau pencatatan ganda sebelum mengubahnya.","There are ${duplicates.size} entries for ${e.merchant} at ${money(e.amount)} on ${e.date}. Check whether they are separate payments or duplicate records before changing them.")
                }
                val budget=Finance.budgetMonths(s.budgets,s.entries,m).firstOrNull {Taxonomy.canonical(it.category)==Taxonomy.canonical(largest.category)}
                val finding=say("${largest.merchant.ifBlank {category(largest.category)}} adalah pengeluaran terbesar periode ini, ${money(largest.amount)}.","${largest.merchant.ifBlank {category(largest.category)}} is this period's largest expense at ${money(largest.amount)}.")
                return finding+" "+when {
                    budget!=null&&budget.spent>budget.available->say("Kategori ${category(budget.category)} sudah melampaui alokasi ${money(budget.spent-budget.available)}; sesuaikan belanja berikutnya atau pindahkan alokasi.","${category(budget.category)} is ${money(budget.spent-budget.available)} over its allocation; adjust upcoming spending or move an allocation.")
                    budget==null->say("Kategori ${category(largest.category)} belum punya batas anggaran periode ini; tetapkan alokasi agar dampak transaksi berikutnya lebih mudah dikontrol.","${category(largest.category)} has no budget allocation this period; set one to keep the next transaction's impact visible.")
                    else->say("Sisa anggaran ${category(budget.category)} ${money(budget.remaining)}. Pakai batas ini untuk menilai belanja berikutnya.","${category(budget.category)} has ${money(budget.remaining)} left in its budget. Use that limit when considering the next purchase.")
                }
            }
            "Monthly Budgets"->{
                val b=Finance.budgetMonths(s.budgets,s.entries,m).minByOrNull {it.remaining}
                    ?:return say("Belum ada alokasi periode ini, jadi belanja belum bisa dibandingkan dengan batas kategori. Mulai dari kategori pengeluaran terbesar.","There are no allocations this period, so spending cannot be compared with category limits yet. Start with the largest spending category.")
                val room=Finance.budgetMonths(s.budgets,s.entries,m).filter {it.category!=b.category&&it.remaining>0}.sumOf {it.remaining}
                return if(b.remaining<0)say("${category(b.category)} melampaui anggaran ${money(-b.remaining)}. Kurangi belanja berikutnya di kategori ini. ${if(room>0)"Ada sisa alokasi kategori lain ${money(room)} yang dapat ditinjau untuk dipindahkan."else"Belum ada sisa alokasi kategori lain yang tercatat untuk dipindahkan."}","${category(b.category)} is ${money(-b.remaining)} over budget. Reduce upcoming spending here. ${if(room>0)"Other categories have ${money(room)} in remaining allocations to review before moving funds."else"No remaining allocation in another category is recorded to move."}")else say("Ruang anggaran paling kecil ada di ${category(b.category)}, tersisa ${money(b.remaining)}. Prioritaskan kebutuhan yang masih harus dibayar dari batas ini.","${category(b.category)} has the least budget room at ${money(b.remaining)} remaining. Prioritize outstanding needs within this limit.")
            }
            "Bills"->{
                val active=s.bills.filter {it.status=="Active"}.sortedBy {it.due}
                val bill=active.firstOrNull()?:return say("Tidak ada tagihan aktif tercatat. Cek apakah langganan atau kewajiban rutin periode ini sudah dimasukkan sebelum menyusun sisa anggaran.","There are no active bills recorded. Check that this period's subscriptions and commitments are included before planning the remaining budget.")
                return if(bill.due<s.today.toString())say("${bill.name} sebesar ${money(bill.amount)} sudah melewati jatuh tempo ${bill.due}. Pastikan status pembayarannya dahulu agar tidak terlewat atau tercatat dua kali.","${bill.name} at ${money(bill.amount)} is past its ${bill.due} due date. Verify its payment status first to avoid missing it or recording it twice.")else say("${bill.name} jatuh tempo paling dekat, ${bill.due}, sebesar ${money(bill.amount)}. Cadangkan nominal ini sebelum menambah belanja fleksibel.","${bill.name} is due next on ${bill.due}, at ${money(bill.amount)}. Reserve this amount before adding flexible spending.")
            }
            "Loans"->{
                val next=s.bills.filter {it.status=="Active"&&it.installmentId.isNotBlank()}.minByOrNull {it.due}
                    ?:return say("Tidak ada pembayaran cicilan aktif tercatat. Utang tanpa rencana cicilan tetap perlu ditinjau di daftar pinjaman.","There are no active installment payments recorded. Debts without an installment plan still need reviewing in Loans.")
                val plan=s.plans.firstOrNull {it.id==next.installmentId}
                val paid=s.bills.count {it.installmentId==next.installmentId&&it.status=="Paid"}
                val total=plan?.months?:s.bills.count {it.installmentId==next.installmentId&&it.status in setOf("Active","Paid")}
                return say("${plan?.name?:next.name} sudah dibayar $paid dari $total cicilan; berikutnya ${money(next.amount)} pada ${next.due}. Sisihkan pembayaran berikutnya sebelum mengambil cicilan baru.","${plan?.name?:next.name} has $paid of $total payments recorded; the next is ${money(next.amount)} on ${next.due}. Set aside the next payment before adding installments.")
            }
            "Goals"->{
                val goal=s.goals.filter {Finance.goalSaved(it,s.entries,s.goals,s.today)<it.target}.minByOrNull {it.due}
                    ?:return say("Tidak ada target tabungan yang masih belum terpenuhi. Tentukan tujuan berikutnya setelah menyisihkan kebutuhan rutin.","There are no recorded savings goals left unfinished. Choose the next goal after setting aside routine needs.")
                val saved=Finance.goalSaved(goal,s.entries,s.goals,s.today)
                val action=goalAction(s,goal,language)
                return say("Target terdekat ${goal.name} masih kurang ${money((goal.target-saved).coerceAtLeast(0))} untuk tenggat ${goal.due}.","The nearest goal, ${goal.name}, needs ${money((goal.target-saved).coerceAtLeast(0))} more by ${goal.due}.")+" "+action
            }
            "Income"->{
                val events=rows.filter {it.type=="Income"}
                val top=events.groupBy {it.category}.maxByOrNull {it.value.sumOf {e->e.amount}}
                    ?:return say("Belum ada pemasukan tercatat periode ini. Catat penerimaan aktual sebelum menetapkan anggaran dari pendapatan yang belum pasti.","There is no income recorded this period. Record actual receipts before budgeting against uncertain income.")
                val commitments=s.bills.filter {it.status=="Active"&&it.due.startsWith(m.toString())}.sumOf {it.amount}
                val action=if(commitments>0)say("Cadangkan ${money(commitments)} untuk tagihan periode ini dari uang yang sudah diterima.","Reserve ${money(commitments)} for this period’s recorded bills from money already received.")else say("Pastikan kewajiban rutin sudah dicatat sebelum menetapkan alokasi berikutnya.","Make sure routine commitments are recorded before choosing the next allocation.")
                return say("Sumber pemasukan terbesar yang tercatat adalah ${category(top.key)}, ${money(top.value.sumOf {it.amount})}. ${if(events.size<2)"Baru ada satu penerimaan, jadi kestabilan pemasukan belum bisa dinilai."else"Gunakan penerimaan yang sudah masuk untuk mendanai kebutuhan rutin sebelum mengalokasikan sisanya."}","The largest recorded income source is ${category(top.key)}, at ${money(top.value.sumOf {it.amount})}. ${if(events.size<2)"There is only one receipt, so income stability cannot be established yet."else"Fund routine needs from received income before allocating the remainder."}")+" "+action
            }
            "Accounts"->{
                val cash=s.accounts.filter {it.included&&it.type !in setOf("Credit","Investment")}.sumOf {Finance.balance(it,s.entries,s.today)}
                val due=s.bills.filter {it.status=="Active"&&it.due<=s.today.plusDays(7).toString()}.sumOf {it.amount}
                return say("Saldo likuid tercatat ${money(cash)}, dengan tagihan ${money(due)} yang sudah jatuh tempo atau perlu dibayar dalam tujuh hari. Cadangkan kewajiban itu; saldo rekening belum berarti dana bebas dibelanjakan.","Recorded liquid balances total ${money(cash)}, with ${money(due)} in bills overdue or due within seven days. Reserve those commitments; an account balance is not automatically free to spend.")
            }
        }
        if(page in setOf("Overview","Home")) {
            val unpaid=s.bills.filter {it.status=="Active"&&it.due.startsWith(m.toString())}.sumOf {it.amount}
            return say("Arus kas tercatat ${if(income>=spent)"positif"else"negatif"} ${money(kotlin.math.abs(income-spent))}; tagihan periode ini yang belum dibayar ${money(unpaid)}. ${if(income<spent)"Tinjau belanja fleksibel sebelum menambah komitmen baru."else"Sisihkan kewajiban tersebut sebelum menentukan alokasi tabungan atau belanja berikutnya."}","Recorded cash flow is ${if(income>=spent)"positive"else"negative"} by ${money(kotlin.math.abs(income-spent))}; unpaid bills this period total ${money(unpaid)}. ${if(income<spent)"Review flexible spending before adding commitments."else"Set aside those commitments before choosing the next savings or spending allocation."}")
        }
        val top=Finance.categoryTotals(rows,m,false).filterValues {it>0}.maxByOrNull {it.value}
            ?:return say("Belum ada pengeluaran bersih periode ini untuk dibandingkan. Mulai analisis setelah ada belanja yang tercatat.","There is no net spending this period to compare. Analysis can begin once purchases are recorded.")
        return say("${category(top.key)} menyerap pengeluaran bersih terbesar, ${money(top.value)}. Bedakan kebutuhan wajib dan belanja fleksibel di kategori ini sebelum memutuskan penghematan.","${category(top.key)} accounts for the largest net spending at ${money(top.value)}. Separate essential and flexible purchases in this category before choosing cuts.")
    }
}
