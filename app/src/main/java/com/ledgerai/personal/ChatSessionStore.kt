package com.ledgerai.personal

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

/** Independent encrypted chat storage. Pruning never touches financial tables. */
object ChatSessionStore {
    private fun file(context:Context)=File(context.noBackupFilesDir,"ai-sessions-v2.bin")
    @Synchronized fun clear(context:Context) {
        AiChatJournal.save(context,emptyList())
        AiChatJournal.writeEncrypted(file(context),"[]".toByteArray(Charsets.UTF_8))
    }
    @Synchronized fun read(context:Context):List<ChatSession> {
        val target=file(context)
        if(!target.exists()) {
            val legacy=AiChatJournal.read(context)
            return if(legacy.isEmpty())emptyList()else listOf(ChatSession(id="legacy-journal",title=legacy.firstOrNull {it.role=="You"}?.text?.take(70).orEmpty(),createdAt=legacy.first().createdAt,updatedAt=legacy.last().createdAt,messages=legacy))
        }
        val bytes=AiChatJournal.readEncrypted(target,6_000_000)
        return ChatSessions.retain(Gson().fromJson(String(bytes,Charsets.UTF_8),object:TypeToken<List<ChatSession>>(){}.type))
    }
    @Synchronized fun save(context:Context,id:String,messages:List<AiChatMessage>):List<ChatSession> {
        val rows=ChatSessions.update(read(context),id,messages,System.currentTimeMillis())
        AiChatJournal.writeEncrypted(file(context),Gson().toJson(rows).toByteArray(Charsets.UTF_8))
        return rows
    }
    @Synchronized fun delete(context:Context,id:String):List<ChatSession> {
        val rows=read(context).filterNot {it.id==id}
        AiChatJournal.writeEncrypted(file(context),Gson().toJson(rows).toByteArray(Charsets.UTF_8))
        return rows
    }
}
