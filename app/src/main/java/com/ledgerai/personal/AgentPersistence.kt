package com.ledgerai.personal

import androidx.room.*

@Entity(tableName="ai_sessions") data class StoredChatSession(@PrimaryKey val id:String,val title:String,val createdAt:Long,val updatedAt:Long,val status:String)
@Entity(tableName="ai_messages",foreignKeys=[ForeignKey(entity=StoredChatSession::class,parentColumns=["id"],childColumns=["sessionId"],onDelete=ForeignKey.CASCADE)],indices=[Index("sessionId")])
data class StoredChatMessage(@PrimaryKey val id:String,val sessionId:String,val position:Int,val payload:String)
@Entity(tableName="ai_drafts",foreignKeys=[ForeignKey(entity=StoredChatSession::class,parentColumns=["id"],childColumns=["sessionId"],onDelete=ForeignKey.CASCADE)],indices=[Index("sessionId")])
data class StoredActionDraft(@PrimaryKey val requestId:String,val sessionId:String,val version:Int,val payload:String,val status:String)
@Entity(tableName="ai_tasks",foreignKeys=[ForeignKey(entity=StoredChatSession::class,parentColumns=["id"],childColumns=["sessionId"],onDelete=ForeignKey.CASCADE)])
data class StoredTaskContext(@PrimaryKey val sessionId:String,val payload:String,val version:Int)
@Entity(tableName="ai_state_meta") data class AgentStateMeta(@PrimaryKey val key:String,val value:String)
@Entity(tableName="ai_commit_log") data class FinancialCommit(@PrimaryKey val requestId:String,val actionType:String,val payloadHash:String,val entityId:String,val committedAt:Long)
@Entity(tableName="merchant_aliases") data class MerchantAlias(@PrimaryKey val alias:String,val canonicalName:String,val categoryKey:String)
@Entity(tableName="balance_adjustments",foreignKeys=[ForeignKey(entity=Account::class,parentColumns=["id"],childColumns=["accountId"],onDelete=ForeignKey.RESTRICT)],indices=[Index("accountId")])
data class BalanceAdjustment(@PrimaryKey val id:String,val accountId:String,val entryId:String,val previousBalance:Long,val actualBalance:Long,val delta:Long,val reason:String,val createdAt:Long)

@Dao interface AgentStateDao {
    @Query("SELECT * FROM ai_sessions ORDER BY updatedAt DESC") suspend fun sessions():List<StoredChatSession>
    @Query("SELECT * FROM ai_messages WHERE sessionId=:id ORDER BY position") suspend fun messages(id:String):List<StoredChatMessage>
    @Upsert suspend fun putSession(row:StoredChatSession)
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun putMessage(row:StoredChatMessage)
    @Query("DELETE FROM ai_messages WHERE sessionId=:id") suspend fun clearMessages(id:String)
    @Query("DELETE FROM ai_sessions WHERE id=:id") suspend fun deleteSession(id:String)
    @Query("SELECT * FROM ai_tasks WHERE sessionId=:id") suspend fun task(id:String):StoredTaskContext?
    @Upsert suspend fun putTask(row:StoredTaskContext)
    @Query("SELECT * FROM ai_drafts WHERE requestId=:id") suspend fun draft(id:String):StoredActionDraft?
    @Upsert suspend fun putDraft(row:StoredActionDraft)
    @Query("UPDATE ai_drafts SET status='superseded' WHERE sessionId=:session AND status='pending' AND requestId!=:active") suspend fun supersedeDrafts(session:String,active:String)
    @Query("SELECT value FROM ai_state_meta WHERE `key`=:key") suspend fun metadata(key:String):String?
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun metadata(row:AgentStateMeta)
    @Query("SELECT * FROM ai_commit_log WHERE requestId=:id") suspend fun commit(id:String):FinancialCommit?
    @Insert suspend fun insertCommit(row:FinancialCommit)
    @Query("SELECT * FROM ai_commit_log") suspend fun commits():List<FinancialCommit>
    @Query("SELECT requestId FROM ai_commit_log") fun commitKeys():kotlinx.coroutines.flow.Flow<List<String>>
    @Query("SELECT requestId FROM ai_commit_log WHERE requestId IN (:requests)") suspend fun committedRequests(requests:List<String>):List<String>
    @Insert suspend fun insertAdjustment(row:BalanceAdjustment)
    @Upsert suspend fun putMerchant(row:MerchantAlias)
    @Query("SELECT * FROM merchant_aliases") suspend fun merchants():List<MerchantAlias>
    @Query("SELECT * FROM balance_adjustments ORDER BY createdAt DESC") suspend fun adjustments():List<BalanceAdjustment>
}
