package com.ledgerai.personal

data class ChatSession(val id:String=uid(),val title:String="",val createdAt:Long=System.currentTimeMillis(),val updatedAt:Long=createdAt,val messages:List<AiChatMessage> = emptyList())

object ChatSessions {
    const val LIMIT=5
    fun retain(rows:List<ChatSession>):List<ChatSession> = rows.filter {it.messages.isNotEmpty()}.groupBy {it.id}.values.map {versions->versions.maxBy {it.updatedAt}}.sortedByDescending {it.updatedAt}.take(LIMIT)
    fun update(rows:List<ChatSession>,id:String,messages:List<AiChatMessage>,now:Long):List<ChatSession> {
        val old=rows.firstOrNull {it.id==id}
        val title=messages.firstOrNull {it.role=="You"}?.text?.replace('\n',' ')?.take(70).orEmpty()
        return retain(rows.filterNot {it.id==id}+ChatSession(id,title,old?.createdAt?:now,now,messages.takeLast(24)))
    }
}
