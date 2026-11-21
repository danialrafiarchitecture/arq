package com.ledgerai.personal

import com.google.gson.Gson
import com.google.ai.edge.litertlm.Role

/** Evaluation metadata only: no raw thought channels, image or audio bytes. */
data class AiFeedbackTrace(
    val appVersion:String="",val promptVersion:String="arq-agent-v0306",val model:String="",val backend:String="",
    val page:String="",val inputKind:String="text",val event:String="response",val contextTokens:Int=0,
    val thinkingRequested:Boolean=false,val reasoningProfile:String="",val temperature:Double=0.0,
    val userInstruction:String="",val timings:List<LocalAi.Timing> = emptyList(),val skills:List<String> = emptyList(),
    val toolEvidence:List<String> = emptyList(),val toolAttempts:List<AgentTools.Attempt> = emptyList()
) {
    companion object {
        fun capture(vm:LedgerViewModel,page:String,inputKind:String="text",event:String="response"):AiFeedbackTrace {
            val options=AiModelOptions.read(vm.prefs);val timings=if(event=="input")emptyList()else vm.ai.requestTimings()
            return AiFeedbackTrace(BuildConfig.VERSION_NAME,model=vm.ai.model.id,backend=if(event=="input")vm.prefs.getString("aiBackend","GPU").orEmpty()else timings.lastOrNull()?.backend?:"native",page=page,inputKind=inputKind,event=event,
                contextTokens=minOf(options.tokens,vm.ai.model.context),thinkingRequested=options.thinking,reasoningProfile=options.reasoningProfile.name,
                temperature=options.temperature,userInstruction=options.userInstruction,timings=timings,skills=if(event=="input")emptyList()else vm.ai.lastToolNames,
                toolEvidence=if(event=="response")vm.aiConversation.history(8000).filter {it.role==Role.TOOL}.takeLast(2).map {it.toString().take(4000)}else emptyList(),
                toolAttempts=if(event=="response")vm.ai.lastToolAttempts.takeLast(12)else emptyList())
        }
    }
}

data class AiFeedbackContext(val role:String,val text:String,val draft:AiProposal?=null)
data class AiFeedbackRecord(
    val schemaVersion:Int=1,val id:String,val createdAt:Long,val updatedAt:Long,
    val input:String,val response:String,val draft:AiProposal?,val context:List<AiFeedbackContext>,val trace:AiFeedbackTrace?,
    val rating:Int=0,val note:String="",val expectedAnswer:String="",val viewPage:String="",val entryId:String="",
    val textTruncated:Boolean=false,val contextTruncated:Boolean=false
) {
    fun rated(value:Int,time:Long):AiFeedbackRecord {
        require(value in -1..1)
        return copy(rating=if(rating==value)0 else value,updatedAt=time)
    }
    fun annotated(note:String,expected:String,time:Long)=copy(note=note.trim().take(2000),expectedAnswer=expected.trim().take(4000),updatedAt=time)
    companion object {
        fun capture(messages:List<AiChatMessage>,index:Int):AiFeedbackRecord {
            require(index in messages.indices&&messages[index].role=="arq.")
            val message=messages[index];val previous=messages.take(index).takeLastWhile { !it.personalized }
            val input=previous.lastOrNull {it.role=="You"}?.text.orEmpty().take(8000)
            return AiFeedbackRecord(id=message.id,createdAt=message.createdAt,updatedAt=message.createdAt,input=input,response=message.text.take(12000),draft=message.proposal,
                context=previous.takeLast(12).map {AiFeedbackContext(it.role,it.text.take(2000),it.proposal)},trace=message.trace?:previous.lastOrNull {it.role=="You"}?.trace?.copy(event="app_event",timings=emptyList(),skills=emptyList(),toolEvidence=emptyList()),viewPage=message.viewPage,entryId=message.entryId,
                textTruncated=message.text.length>12000||(previous.lastOrNull {it.role=="You"}?.text?.length?:0)>8000,
                contextTruncated=previous.size>12||previous.takeLast(12).any {it.text.length>2000})
        }
    }
}

data class AiFeedbackSummary(val count:Int=0,val bytes:Long=0,val ratings:Map<String,Int> = emptyMap())

/** Export is an evaluation dataset, not an automatically approved training dataset. */
object AiFeedbackFormat {
    fun jsonLine(record:AiFeedbackRecord):String=Gson().toJson(record)
}
