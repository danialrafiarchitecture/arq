package com.ledgerai.personal

/** A model may echo defaults. Unchanged draft fields are not edit operations. */
object DraftChanges {
    fun onlyChanged(args:Map<String,Any?>,p:AiProposal):MutableMap<String,Any?> {
        val previous=mapOf("amount" to p.amount,"source" to p.account,"destination" to p.destination,"type" to p.type,
            "fee" to p.fee,"category" to p.category,"date" to p.date,"months" to p.months.toString(),"rate" to p.rate,"interestMethod" to p.interestMethod)
        return args.filter { (key,value)->
            if(key !in previous||value==null||value.toString().isBlank())false
            else {
                val old=previous.getValue(key);val next=value.toString()
                val equal=when(key) {
                    "amount","fee"->runCatching {Money.parse(next)==Money.parse(old)}.getOrDefault(next==old)
                    "months","rate"->runCatching {next.toBigDecimal().compareTo(old.toBigDecimal())==0}.getOrDefault(next==old)
                    else->next==old
                }
                !equal
            }
        }.toMutableMap()
    }
}

