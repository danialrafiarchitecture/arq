package com.ledgerai.personal

import com.google.ai.edge.litertlm.*
import com.google.gson.Gson

/** Model-first intent and skill selection for unfamiliar phrasing as well as ordinary requests. */
object ModelFirstTurn {
    suspend fun respond(ai:LocalAi,tools:AgentTools,text:String,state:String,memory:AgentConversation,contextTokens:Int=minOf(ai.model.context,8192)):AiProposal? {
        val instruction=AgentTools.compactInstruction+
            "\nClassify the latest request by MEANING, not its first verb or merchant familiarity. Recognize requests to record completed financial events even with unfamiliar wording. Never ask again for amount/account/date present in the message; today is the default date. Category can be inferred from purpose, not just merchant popularity."+
            "\nReturn exactly one JSON object {\"name\":\"function_name\",\"arguments\":{}} or {\"name\":\"answer\",\"reply\":\"...\"}. Available functions: "+tools.plannerDescription(true)+
            "\nAPP STATE: "+state
        val raw=ai.infer(instruction,text,replyLocale=memory.replyLanguage,initialMessages=memory.dialogue((contextTokens*2-instruction.length-text.length-1600).coerceIn(0,5000)),thinking=false,outputTokens=512)
        val obj=AgentPlanCodec.objectFrom(raw)?:return null
        val call=AgentPlanCodec.call(raw)
        if(call==null) {
            if(obj.get("name")?.asString!="answer")return null
            val reply=obj.get("reply")?.asString.orEmpty()
            // Money claims need ledger evidence, and an offer is not an executed action.
            if(reply.isBlank()||AgentLanguage.unexecutedOffer(reply)||Regex("(?i)sudah dicatat|berhasil dicatat|sudah tersimpan|aku catat ya|recorded successfully|I have saved").containsMatchIn(reply)||Regex("(?i)rp\\.?\\s*\\d|\\d+\\s*%").containsMatchIn(reply))return null
            memory.append(listOf(Message.user(text),Message.model(reply)))
            ai.recordToolExecution(emptyList())
            return AiProposal(reply=reply)
        }
        val result=tools.execute(call)
        if(tools.lastExecutionFailed)return null
        val turn=mutableListOf(Message.user(text),Message.model(Contents.of(""),listOf(call)),Message.tool(Contents.of(Content.ToolResponse(call.name,result))))
        if(call.name=="load_skill"){memory.append(turn);return null}
        val draft=tools.proposal
        if(draft!=null) {
            turn+=Message.model("Draft siap ditinjau, belum tersimpan.")
            memory.append(turn);ai.recordToolExecution(tools.called)
            return AiSkills.explicitTerms(draft,text)
        }
        if(tools.navigation.isNotBlank()) {
            turn+=Message.model("Membuka halaman yang diminta.")
            memory.append(turn);ai.recordToolExecution(tools.called)
            return AiProposal(action="navigate",targetId=tools.navigation,type=tools.navigationForm)
        }
        if(tools.lastRead.isEmpty())return null
        val narrationInput="PERTANYAAN ASLI: "+text+"\nFAKTA APLIKASI: "+Gson().toJson(tools.lastRead)
        val narrationHistory=(contextTokens*2-AgentTools.narrationInstruction.length-narrationInput.length-1600).coerceIn(0,3000)
        val reply=ai.infer(AgentTools.narrationInstruction,narrationInput,
            replyLocale=memory.replyLanguage,initialMessages=memory.dialogue(narrationHistory),thinking=false,outputTokens=512)
        val checked=runCatching {tools.render(reply)}.getOrNull()?:return null
        turn+=Message.model(checked);memory.append(turn);ai.recordToolExecution(tools.called)
        return AiProposal(reply=checked)
    }
}

