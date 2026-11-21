package com.ledgerai.personal

import android.content.Context
import androidx.room.withTransaction
import com.google.gson.Gson

/** SQLCipher-backed session repository; old journal APIs remain as import adapters. */
class SqlChatSessions(private val context:Context,private val db:LedgerDatabase) {
    private val gson=Gson()
    private suspend fun initialize() {
        val dao=db.agentState()
        if(dao.metadata("chat_journal_import_v2")!=null)return
        ChatSessions.retain(ChatSessionStore.read(context)).forEach {write(it)}
        dao.metadata(AgentStateMeta("chat_journal_import_v2","done"))
    }
    private suspend fun write(session:ChatSession) {
        val dao=db.agentState()
        dao.putSession(StoredChatSession(session.id,session.title,session.createdAt,session.updatedAt,"saved"))
        dao.clearMessages(session.id)
        session.messages.takeLast(24).forEachIndexed {index,message->dao.putMessage(StoredChatMessage(message.id,session.id,index,gson.toJson(message)))}
    }
    suspend fun load():List<ChatSession> = db.withTransaction {
        initialize()
        db.agentState().sessions().map {row->ChatSession(row.id,row.title,row.createdAt,row.updatedAt,db.agentState().messages(row.id).map {gson.fromJson(it.payload,AiChatMessage::class.java)})}
    }
    suspend fun context(id:String):ActiveTaskContext? = db.agentState().task(id)?.let {row->
        if(row.version !in 1..3)return@let null
        val state=runCatching {gson.fromJson(row.payload,ActiveTaskContext::class.java)}.getOrNull()?.takeIf {it.schemaVersion in 1..3} ?: return@let null
        val committed=state.pendingRequestId?.let {db.agentState().commit(it)}
        if(committed==null)state else state.copy(pendingRequestId=null,lastSavedEntryId=if(committed.actionType=="transaction")committed.entityId else state.lastSavedEntryId)
    }
    suspend fun save(id:String,messages:List<AiChatMessage>,context:ActiveTaskContext?=null):List<ChatSession> = db.withTransaction {
        val current=load()
        val retained=ChatSessions.update(current,id,messages,maxOf(System.currentTimeMillis(),(current.maxOfOrNull {it.updatedAt}?:0)+1))
        retained.firstOrNull {it.id==id}?.let {write(it)}
        if(retained.any {it.id==id}) {
            context?.let {db.agentState().putTask(StoredTaskContext(id,gson.toJson(it),it.schemaVersion))}
            val proposals=messages.mapNotNull {it.proposal}.filter {it.requestId.isNotBlank()}
            proposals.forEach {proposal->
                val payload=gson.toJson(proposal)
                val draftKey="$id|${proposal.requestId}"
                val old=db.agentState().draft(draftKey)
                require(old==null||old.sessionId==id){"Draft belongs to a different conversation"}
                val version=if(old==null)1 else old.version+if(old.payload==payload)0 else 1
                val status=if(db.agentState().commit(proposal.requestId)!=null)"committed"else"pending"
                db.agentState().putDraft(StoredActionDraft(draftKey,id,version,payload,status))
            }
            val active=context?.pendingRequestId?:proposals.lastOrNull()?.requestId.orEmpty()
            db.agentState().supersedeDrafts(id,"$id|$active")
        }
        val ids=retained.map {it.id}.toSet()
        db.agentState().sessions().filterNot {it.id in ids}.forEach {PersonalMemory(db).removeSession(it.id);db.agentState().deleteSession(it.id)}
        load()
    }
    suspend fun delete(id:String):List<ChatSession> = delete(setOf(id))
    suspend fun delete(ids:Set<String>):List<ChatSession> = db.withTransaction {initialize();ids.forEach {PersonalMemory(db).removeSession(it);db.agentState().deleteSession(it)};load()}
}
