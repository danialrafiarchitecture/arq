package com.ledgerai.personal

import androidx.room.withTransaction
import com.google.gson.Gson
import java.security.MessageDigest

/** Native review coordinator. Tools can prepare proposals but cannot obtain a database executor. */
object ReviewedMutation {
    suspend fun commit(db:LedgerDatabase,requestId:String,kind:String,entityId:String,payload:Any,write:suspend ()->Unit):Boolean = db.withTransaction {
        require(requestId.isNotBlank()&&entityId.isNotBlank())
        val hash=MessageDigest.getInstance("SHA-256").digest(Gson().toJson(listOf(kind,entityId,payload)).toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        db.agentState().commit(requestId)?.let {old->
            require(old.actionType==kind&&old.entityId==entityId&&old.payloadHash==hash){"This request was already saved with different details."}
            return@withTransaction false
        }
        write()
        db.agentState().insertCommit(FinancialCommit(requestId,kind,hash,entityId,System.currentTimeMillis()))
        true
    }
}

/** Manual forms have no AI row. An AI review must still belong to the active conversation
 * and must not have been superseded; completed identical requests remain idempotent.
 */
internal suspend fun LedgerViewModel.commitReviewedMutation(requestId:String,kind:String,entityId:String,payload:Any,write:suspend ()->Unit):Boolean {
    val session=activeChatSessionId
    if(aiUxV2)persistPendingReview()
    require(!aiUxV2||session==activeChatSessionId){"The conversation changed. Review it again."}
    return ReviewedMutation.commit(db,requestId,kind,entityId,payload) {
        require(!aiUxV2||session==activeChatSessionId){"The conversation changed. Review it again."}
        if(aiUxV2)db.agentState().draft("$session|$requestId")?.let {draft->
            require(draft.status=="pending"){"The draft changed. Review it again."}
        }
        write()
    }
}
