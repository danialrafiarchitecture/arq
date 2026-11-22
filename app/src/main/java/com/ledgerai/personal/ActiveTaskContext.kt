package com.ledgerai.personal

/** Durable task state contains evidence and references, never hidden model reasoning. */
data class ActiveTaskContext(
    val schemaVersion:Int=1,
    val lastSavedEntryId:String="",
    val replyLanguage:String?=null,
    val lastReadArguments:Map<String,Any?>?=null,
    val pendingRequestId:String?=null,
    val financialReferent:FinancialReferent?=null,
    val budgetReviewId:String?=null,
    val screen:String?=null,
    val period:String?=null,
    val savingsQuestion:String?=null,
    val scenarioQuestion:String?=null,
    val activeTopic:String?=null,
    val activePeriod:String?=null,
    val lastDomains:List<String> = emptyList(),
    val sessionEpoch:Long = 0L
)
