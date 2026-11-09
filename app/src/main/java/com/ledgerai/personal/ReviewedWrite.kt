package com.ledgerai.personal

import com.google.gson.Gson
import java.security.MessageDigest

/** This capability is issued by review UI, never decoded from model JSON. */
class ReviewedWrite private constructor(val requestId:String,val payloadHash:String,val draftKey:String?=null,val draftPayload:String?=null,val expectedEntry:Entry?=null) {
    fun verify(entry:Entry,installment:InstallmentDraft?,reward:Long,rememberCategory:Boolean) {
        require(payloadHash==fingerprint(entry,installment,reward,rememberCategory)){"The draft changed. Review it again."}
    }
    fun matches(commit:FinancialCommit) {require(commit.actionType=="transaction"&&commit.payloadHash==payloadHash){"This request was already saved with different details."}}
    fun verifyDraft(row:StoredActionDraft?) {
        if(draftKey!=null)require(row!=null&&row.requestId==draftKey&&row.version>0&&row.status=="pending"&&row.payload==draftPayload){"The draft changed. Review it again."}
    }
    companion object {
        fun fingerprint(entry:Entry,installment:InstallmentDraft?,reward:Long,rememberCategory:Boolean):String {
            val schedule=installment?.let {listOf(it.months,it.interest,it.firstDue.toString(),it.source,it.method,it.rate)}
            val payload=Gson().toJson(listOf(entry.copy(created=0),schedule,reward,rememberCategory))
            return MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        }
        fun confirm(requestId:String,entry:Entry,installment:InstallmentDraft?,reward:Long,rememberCategory:Boolean,session:String?=null,proposal:AiProposal?=null,expectedEntry:Entry?=null):ReviewedWrite {
            require(requestId.isNotBlank())
            require(proposal==null||proposal.requestId==requestId)
            require(expectedEntry==null||expectedEntry.id==entry.id)
            return ReviewedWrite(requestId,fingerprint(entry,installment,reward,rememberCategory),if(session!=null&&proposal!=null)"$session|$requestId"else null,proposal?.let {Gson().toJson(it)},expectedEntry)
        }
    }
}
