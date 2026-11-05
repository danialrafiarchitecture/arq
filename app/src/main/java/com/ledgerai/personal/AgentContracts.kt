package com.ledgerai.personal

enum class InputSource { TEXT, VOICE, PHOTO }
data class AgentInput(val sessionId:String,val inputId:String=uid(),val source:InputSource,val rawUserText:String,val processingText:String=rawUserText,val locale:String,val timestamp:Long=System.currentTimeMillis())
enum class AgentIntent { CREATE_EXPENSE,CREATE_INCOME,CREATE_TRANSFER,UPDATE_TRANSACTION,CREATE_BILL,SETTLE_BILL,CREATE_INSTALLMENT,QUERY_FINANCES,MANAGE_ACCOUNT,RECONCILE_BALANCE,GENERAL_CHAT,UNKNOWN }

sealed interface ActionProposalV2 {
    val requestId:String
    val reviewRequired:Boolean get()=true
    val schemaVersion:Int get()=2
    data class Transfer(override val requestId:String,val source:String?,val destination:String?,val amountMinor:Long?,val feeMinor:Long):ActionProposalV2
    data class Transaction(override val requestId:String,val type:String,val account:String?,val amountMinor:Long?,val merchant:String?,val category:String?,val paymentCount:Int?,val interestMethod:String?,val categoryKey:String?=null):ActionProposalV2
    data class NewBill(override val requestId:String,val name:String?,val account:String?,val amountMinor:Long?,val due:String?,val recurrence:String,val recurrenceDay:Int?):ActionProposalV2
    data class BillPayment(override val requestId:String,val billId:String,val account:String?,val date:String?):ActionProposalV2
    data class ExistingChange(override val requestId:String,val action:String,val targetId:String):ActionProposalV2
}

/** Existing tool names and V1 wire objects remain supported; unknown values stay null. */
object ProposalCompatibilityAdapter {
    private fun amount(raw:String):Long?=raw.takeIf {it.isNotBlank()}?.let {Money.parse(it).also {value->require(value>0)}}
    fun adapt(p:AiProposal):ActionProposalV2 {
        return when(p.action) {
            "transaction"->if(p.type in SavingsTransfers.movementTypes) {
                val fee=Money.parse(p.fee.ifBlank {"0"});require(fee in 0..Money.MAX)
                if(p.account.isNotBlank()&&p.destination.isNotBlank())require(p.account!=p.destination){"Choose different accounts"}
                val value=amount(p.amount);require(value==null||value<=Money.MAX-fee)
                ActionProposalV2.Transfer(p.requestId,p.account.ifBlank {null},p.destination.ifBlank {null},value,fee)
            } else ActionProposalV2.Transaction(p.requestId,p.type,p.account.ifBlank {null},amount(p.amount),p.merchant.ifBlank {null},p.category.ifBlank {null},p.months.takeIf {it>0},p.interestMethod.takeIf {it in CreditEngine.methods},p.category.takeIf {it.isNotBlank()}?.let(CategoryKey::resolve))
            "bill_new"->ActionProposalV2.NewBill(p.requestId,p.merchant.ifBlank {null},p.account.ifBlank {null},amount(p.amount),p.date.ifBlank {null},p.type,p.recurrenceDay)
            "bill_settle"->ActionProposalV2.BillPayment(p.requestId,p.targetId,p.account.ifBlank {null},p.date.ifBlank {null})
            else->ActionProposalV2.ExistingChange(p.requestId,p.action,p.targetId)
        }
    }
}
