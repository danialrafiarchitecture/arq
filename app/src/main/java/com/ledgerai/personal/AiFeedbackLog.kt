package com.ledgerai.personal

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.Writer
import java.security.MessageDigest

/** Segmented encrypted log: voting rewrites ONE response, not a whole conversation archive. */
object AiFeedbackLog {
    const val MAX_RECORDS=1000
    const val MAX_BYTES=16L*1024*1024
    private const val MAX_RECORD_BYTES=1_000_000
    private val gson=Gson()
    private fun folder(context:Context)=File(context.noBackupFilesDir,"ai-feedback").apply {mkdirs()}
    private fun files(context:Context)=folder(context).listFiles()?.filter {it.isFile&&it.name.endsWith(".bin")}?.sortedBy {it.lastModified()}.orEmpty()
    private fun file(context:Context,id:String):File {
        val name=MessageDigest.getInstance("SHA-256").digest(id.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
        return File(folder(context),"$name.bin")
    }
    private fun read(file:File):AiFeedbackRecord=gson.fromJson(String(AiChatJournal.readEncrypted(file,MAX_RECORD_BYTES),Charsets.UTF_8),AiFeedbackRecord::class.java)
    private fun ratingsFile(context:Context)=File(folder(context),"ratings.index")
    private fun cutoffFile(context:Context)=File(folder(context),"cleared.index")
    private fun cutoff(context:Context):Long=if(!cutoffFile(context).exists())0 else String(AiChatJournal.readEncrypted(cutoffFile(context),100),Charsets.UTF_8).toLong()
    private fun ratings(context:Context):Map<String,Int> = if(!ratingsFile(context).exists())emptyMap()else gson.fromJson(String(AiChatJournal.readEncrypted(ratingsFile(context),150_000),Charsets.UTF_8),object:TypeToken<Map<String,Int>>(){}.type)
    private fun write(context:Context,record:AiFeedbackRecord) {
        val target=file(context,record.id);val bytes=AiFeedbackFormat.jsonLine(record).toByteArray(Charsets.UTF_8)
        require(bytes.size<MAX_RECORD_BYTES-64){"Log jawaban terlalu besar"}
        AiChatJournal.writeEncrypted(target,bytes);target.setLastModified(record.createdAt)
    }
    @Synchronized internal fun prune(context:Context,maxRecords:Int=MAX_RECORDS,maxBytes:Long=MAX_BYTES) {
        require(maxRecords in 1..MAX_RECORDS&&maxBytes in 1..MAX_BYTES)
        val rows=files(context).toMutableList();var bytes=rows.sumOf {it.length()}
        while(rows.size>maxRecords||bytes>maxBytes){val oldest=rows.removeAt(0);bytes-=oldest.length();check(oldest.delete()){"Log lama tidak bisa dibersihkan"}}
        val kept=rows.map {it.name.removeSuffix(".bin")}.toSet()
        val votes=ratings(context).filterKeys {file(context,it).name.removeSuffix(".bin") in kept}
        AiChatJournal.writeEncrypted(ratingsFile(context),gson.toJson(votes).toByteArray(Charsets.UTF_8))
    }
    @Synchronized fun capture(context:Context,record:AiFeedbackRecord):Boolean {
        if(record.createdAt<=cutoff(context))return false // A cleared chat history must never backfill erased logs.
        if(file(context,record.id).exists())return false // Preserve the original output, even after draft correction/cancellation.
        write(context,record);prune(context);return true
    }
    @Synchronized fun rate(context:Context,fallback:AiFeedbackRecord,value:Int):AiFeedbackSummary {
        val target=file(context,fallback.id);val original=if(target.exists())read(target)else fallback
        val updated=original.rated(value,System.currentTimeMillis());write(context,updated)
        val votes=ratings(context).toMutableMap();if(updated.rating==0)votes.remove(updated.id)else votes[updated.id]=updated.rating
        AiChatJournal.writeEncrypted(ratingsFile(context),gson.toJson(votes).toByteArray(Charsets.UTF_8));prune(context)
        return summary(context)
    }
    @Synchronized fun annotate(context:Context,fallback:AiFeedbackRecord,note:String,expected:String):AiFeedbackSummary {
        val target=file(context,fallback.id);val original=if(target.exists())read(target)else fallback
        write(context,original.annotated(note,expected,System.currentTimeMillis()));prune(context);return summary(context)
    }
    @Synchronized fun summary(context:Context)=AiFeedbackSummary(files(context).size,files(context).sumOf {it.length()},ratings(context))
    @Synchronized fun record(context:Context,id:String):AiFeedbackRecord?=file(context,id).takeIf {it.exists()}?.let(::read)
    @Synchronized fun export(context:Context,writer:Writer):Int {
        var count=0
        for(target in files(context)){val record=read(target);writer.write(AiFeedbackFormat.jsonLine(record));writer.write("\n");count++}
        writer.flush();return count
    }
    @Synchronized fun clear(context:Context) {
        val lastRecord=files(context).maxOfOrNull {it.lastModified()}?:0L
        AiChatJournal.writeEncrypted(cutoffFile(context),maxOf(System.currentTimeMillis(),lastRecord).toString().toByteArray(Charsets.UTF_8))
        folder(context).listFiles()?.filter {it.isFile&&it.name!="cleared.index"}?.forEach {check(it.delete()){"Log tidak bisa dihapus"}}
    }
}
