package com.ledgerai.personal

/** Only decoding-grammar failures may relax the syntax schema; never retries cancelled work. */
object ConstraintFailure {
    fun recoverable(error:Throwable):Boolean {
        val seen=java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable,Boolean>())
        var current:Throwable?=error
        var grammarFailure=false
        while(current!=null&&seen.add(current)) {
            if(current is java.util.concurrent.CancellationException)return false
            val text=current.message.orEmpty()
            grammarFailure=grammarFailure||text.contains("ParserTooComplex")||text.contains("doesn't satisfy the grammar")
            current=current.cause
        }
        return grammarFailure
    }
}
