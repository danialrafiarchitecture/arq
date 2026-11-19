package com.ledgerai.personal

enum class InputSource { TEXT, VOICE, PHOTO }
data class AgentInput(val sessionId:String,val inputId:String=uid(),val source:InputSource,val rawUserText:String,val processingText:String=rawUserText,val locale:String,val timestamp:Long=System.currentTimeMillis())
enum class AgentIntent { CREATE_EXPENSE,CREATE_INCOME,CREATE_TRANSFER,UPDATE_TRANSACTION,CREATE_BILL,SETTLE_BILL,CREATE_INSTALLMENT,QUERY_FINANCES,MANAGE_ACCOUNT,RECONCILE_BALANCE,GENERAL_CHAT,UNKNOWN }

sealed interface ActionProposalV2 {
    val requestId:String
    val reviewRequired:Boolean get()=true
    val schemaVersion:Int get()=2
    data class Transfer(override val requestId:String,val source:String?,val destination:String?,val amountMinor:Long?,val feeMinor:Long,val date:String?=null):ActionProposalV2
    data class Transaction(override val requestId:String,val type:String,val account:String?,val amountMinor:Long?,val merchant:String?,val category:String?,val paymentCount:Int?,val interestMethod:String?,val categoryKey:String?=null,val date:String?=null,val monthlyRate:String?=null,val cashbackPercent:String?=null,val splits:List<AiSplit> = emptyList()):ActionProposalV2
    data class NewBill(override val requestId:String,val name:String?,val account:String?,val amountMinor:Long?,val due:String?,val recurrence:String,val recurrenceDay:Int?):ActionProposalV2
    data class BillPayment(override val requestId:String,val billId:String,val account:String?,val date:String?):ActionProposalV2
    data class Edit(override val requestId:String,val kind:ChangeKind,val targetId:String,val fields:ChangeFields):ActionProposalV2
    data class BudgetPlan(override val requestId:String,val proposal:BudgetPlanProposal):ActionProposalV2
    data class DeleteTransaction(override val requestId:String,val targetId:String):ActionProposalV2
    /** Kept for callers decoding older, unrelated proposal types. Native edit tools use Edit. */
    data class ExistingChange(override val requestId:String,val action:String,val targetId:String):ActionProposalV2
}

enum class ChangeKind { TRANSACTION, BILL, LOAN, BUDGET, GOAL, RULE }
/** Null means retain the original value / ask in review; zero is an explicit value. */
data class ChangeFields(val amountMinor:Long?,val source:String?,val destination:String?,val type:String?,val feeMinor:Long?,val category:String?,val categoryKey:String?,val date:String?,val effectiveFrom:String?,val paymentCount:Int?,val monthlyRate:String?,val interestMethod:String?,val merchant:String?)

/** Existing tool names and V1 wire objects remain supported; unknown values stay null. */
object ProposalCompatibilityAdapter {
    private val transactionTypes=setOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Borrow","Repay","Lend","Collect")
    private fun amount(raw:String,allowZero:Boolean=false):Long?=raw.takeIf {it.isNotBlank()}?.let {Money.parse(it).also {value->require(value in (if(allowZero)0L else 1L)..Money.MAX)}}
    private fun date(raw:String):String?=raw.takeIf {it.isNotBlank()}?.also {java.time.LocalDate.parse(it)}
    private fun rate(raw:String):String?=raw.takeIf {it.isNotBlank()}?.also {CreditEngine.rate(it)}
    private fun method(raw:String):String?=raw.takeIf {it.isNotBlank()&&it!="Unspecified"}?.also {require(it in CreditEngine.methods)}
    private fun count(value:Int):Int? {require(value in 0..120);return value.takeIf {it>0}}
    fun adapt(p:AiProposal):ActionProposalV2 {
        fun <T> changed(key:String,value:T?):T?=value.takeIf {p.changedFields?.contains(key)!=false}
        return when(p.action) {
            "transaction"->{require(p.type in transactionTypes);date(p.date);count(p.months);rate(p.rate);rate(p.cashbackPercent);method(p.interestMethod);if(p.type in SavingsTransfers.movementTypes) {
                val fee=Money.parse(p.fee.ifBlank {"0"});require(fee in 0..Money.MAX)
                if(p.account.isNotBlank()&&p.destination.isNotBlank())require(p.account!=p.destination){"Choose different accounts"}
                val value=amount(p.amount);require(value==null||value<=Money.MAX-fee)
                ActionProposalV2.Transfer(p.requestId,p.account.ifBlank {null},p.destination.ifBlank {null},value,fee,date(p.date))
            } else {require(amount(p.fee,true).let {it==null||it==0L});ActionProposalV2.Transaction(p.requestId,p.type,p.account.ifBlank {null},amount(p.amount),p.merchant.ifBlank {null},p.category.ifBlank {null},count(p.months),method(p.interestMethod),p.category.takeIf {it.isNotBlank()}?.let(CategoryKey::resolve),date(p.date),rate(p.rate),rate(p.cashbackPercent),p.splits.toList())}}
            "bill_new"->{require(p.type in listOf("Once","Weekly","Monthly","Yearly"));require(p.recurrenceDay==null||p.recurrenceDay in 1..31);ActionProposalV2.NewBill(p.requestId,p.merchant.ifBlank {null},p.account.ifBlank {null},amount(p.amount),date(p.date),p.type,p.recurrenceDay)}
            "bill_settle"->{require(p.targetId.isNotBlank());ActionProposalV2.BillPayment(p.requestId,p.targetId,p.account.ifBlank {null},date(p.date))}
            "budget_plan"->{require(p.requestId.isNotBlank());ActionProposalV2.BudgetPlan(p.requestId,requireNotNull(p.budgetPlan))}
            "transaction_delete"->{require(p.targetId.isNotBlank());ActionProposalV2.DeleteTransaction(p.requestId,p.targetId)}
            "transaction_edit","bill_edit","loan_edit","budget","goal","rule"->{
                val kind=when(p.action){"transaction_edit"->ChangeKind.TRANSACTION;"bill_edit"->ChangeKind.BILL;"loan_edit"->ChangeKind.LOAN;"budget"->ChangeKind.BUDGET;"goal"->ChangeKind.GOAL;else->ChangeKind.RULE}
                if(kind in setOf(ChangeKind.TRANSACTION,ChangeKind.BILL,ChangeKind.LOAN))require(p.targetId.isNotBlank())
                if(kind==ChangeKind.TRANSACTION) {require(p.type in transactionTypes);if(p.account.isNotBlank()&&p.destination.isNotBlank()&&p.type in SavingsTransfers.movementTypes)require(p.account!=p.destination)}
                val value=amount(p.amount,kind==ChangeKind.BUDGET);val fee=amount(p.fee,true)
                if(kind==ChangeKind.TRANSACTION&&p.type in SavingsTransfers.movementTypes)require(value==null||value<=Money.MAX-(fee?:0))
                if(kind==ChangeKind.TRANSACTION&&p.type !in SavingsTransfers.movementTypes)require(fee==null||fee==0L)
                ActionProposalV2.Edit(p.requestId,kind,p.targetId,ChangeFields(changed("amount",value),changed("source",p.account.ifBlank {null}),changed("destination",p.destination.ifBlank {null}),changed("type",p.type.takeIf {kind==ChangeKind.TRANSACTION}),changed("fee",fee),changed("category",p.category.ifBlank {null}),changed("category",p.category.takeIf {it.isNotBlank()}?.let(CategoryKey::resolve)),changed("date",date(p.date)),changed("effectiveFrom",date(p.effectiveFrom)),changed("months",count(p.months)),changed("rate",rate(p.rate)),changed("interestMethod",method(p.interestMethod)),changed("merchant",p.merchant.ifBlank {null})))
            }
            else->ActionProposalV2.ExistingChange(p.requestId,p.action,p.targetId)
        }
    }
}
