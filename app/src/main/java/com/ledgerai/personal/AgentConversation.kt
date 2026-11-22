package com.ledgerai.personal



import android.content.SharedPreferences

import com.google.ai.edge.litertlm.*



/** Replay complete turns, including skill evidence. Never retain generated thought channels. */

class AgentConversation {

    var scenarioQuestion:String?=null
    var savingsQuestion:String?=null
    var budgetReviewId:String?=null
    var screen:String?=null
    var period:String?=null
    var activeTopic:String?=null
    var activePeriod:String?=null
    var lastDomains:List<String> = emptyList()
    var sessionEpoch:Long = 0L
    fun rememberTopic(topic:String?,periodValue:String?,domains:Collection<String>) {
        if (!topic.isNullOrBlank()) activeTopic = topic
        if (!periodValue.isNullOrBlank()) activePeriod = periodValue
        if (domains.isNotEmpty()) lastDomains = domains.distinct()
    }
    private val turns=mutableListOf<List<Message>>()
    private var restoredReadArguments:Map<String,Any?>?=null
    var financialReferent:FinancialReferent?=null
    fun rememberRead(arguments:Map<String,Any?>){restoredReadArguments=arguments}
    var replyLanguage:String?=null
        private set
    fun detectLanguage(text:String,fallback:String){replyLanguage=ConversationLanguage.detect(text,replyLanguage,fallback)}

    fun rememberBudgetQuestion(request: String, answer: AiProposal) {
        if (answer.asksScenarioChoice) scenarioQuestion = request.take(400)
        if (answer.asksSavingsChoice) savingsQuestion = request.take(400)
        if (answer.action == "budget_plan") {
            scenarioQuestion = null
            savingsQuestion = null
        }
    }

    fun discardDialogue(){turns.clear();scenarioQuestion=null;savingsQuestion=null}
    fun clear(){scenarioQuestion=null;savingsQuestion=null;budgetReviewId=null;screen=null;period=null;activeTopic=null;activePeriod=null;lastDomains=emptyList();sessionEpoch=0L;turns.clear();replyLanguage=null;restoredReadArguments=null;financialReferent=null}
    fun restore(context:ActiveTaskContext){scenarioQuestion=context.scenarioQuestion;savingsQuestion=context.savingsQuestion;budgetReviewId=context.budgetReviewId;screen=context.screen;period=context.period;activeTopic=context.activeTopic;activePeriod=context.activePeriod;lastDomains=context.lastDomains;sessionEpoch=context.sessionEpoch;replyLanguage=context.replyLanguage;restoredReadArguments=context.lastReadArguments;financialReferent=context.financialReferent}

    fun append(messages:List<Message>){

        if(messages.isEmpty())return

        turns+=messages.map {if(it.role==Role.MODEL)Message.model(it.contents,it.toolCalls)else it}

        while(turns.size>12)turns.removeAt(0)

    }

    fun history(characterBudget:Int):List<Message> {

        val selected=mutableListOf<List<Message>>();var size=0

        for(turn in turns.asReversed()) {

            val cost=turn.sumOf {it.toString().length+it.toolCalls.sumOf {call->call.name.length+call.arguments.toString().length}+32}

            if(size+cost>characterBudget)continue

            selected.add(0,turn);size+=cost

        }

        return selected.flatten()

    }

    /** Extraction has no tool definitions; preserve dialogue without replaying orphan tool calls. */

    fun dialogue(characterBudget:Int):List<Message> {
        // Budget the visible dialogue itself. A large receipt/tool result must not erase the
        // preceding human question and answer from intent extraction's context.
        val selected=mutableListOf<List<Message>>();var size=0
        for(turn in turns.asReversed()) {
            val visible=turn.filter {it.role!=Role.TOOL&&it.toolCalls.isEmpty()}
            val cost=visible.sumOf {it.toString().length+32}
            if(size+cost>characterBudget)continue
            selected.add(0,visible);size+=cost
        }
        return selected.flatten()
    }

    fun lastReadArguments():Map<String,Any?>?=turns.asReversed().flatMap {it.asReversed()}.flatMap {it.toolCalls.asReversed()}.firstOrNull {it.name in setOf("read_ledger","read_context")}?.arguments?:restoredReadArguments

    fun saved(entry:Entry,accounts:List<Account>){

        // This is an app event, not a user's financial claim. It replaces unsaved draft assumptions.

        append(listOf(Message.user("[APP EVENT] User confirmed saving transaction ${entry.id}."),Message.model("Tersimpan: ${entry.merchant}, ${entry.type}, ${Money.format(entry.amount)}, akun ${accounts.firstOrNull {it.id==entry.account}?.name.orEmpty()}, tanggal ${entry.date}.")))

    }

}



enum class AiReasoningProfile(val label:String,val budget:Int,val followupBudget:Int) {

    BALANCED("Seimbang",256,64), DEEP("Mendalam",768,192);

    companion object {fun from(value:String?)=entries.firstOrNull {it.name==value}?:BALANCED}

}



data class AiModelOptions(val tokens:Int=8192,val topK:Int=64,val topP:Double=.95,val temperature:Double=.7,val thinking:Boolean=true,val userInstruction:String="",val reasoningProfile:AiReasoningProfile=AiReasoningProfile.BALANCED) {

    fun sampler()=SamplerConfig(topK,topP,temperature)

    fun thinkingBudget(followup:Boolean=false)=if(!thinking)0 else if(followup)reasoningProfile.followupBudget else reasoningProfile.budget

    companion object {

        fun read(p:SharedPreferences)=AiModelOptions(

            tokens=p.getInt("aiTokens",8192).coerceIn(4096,16384),

            topK=p.getInt("aiTopK",64).coerceIn(1,100),

            topP=p.getFloat("aiTopP",.95f).toDouble().coerceIn(.05,1.0),

            temperature=p.getFloat("aiTemperature",.7f).toDouble().coerceIn(0.0,2.0),

            thinking=p.getBoolean("aiThinking",true),userInstruction=p.getString("aiUserInstruction","").orEmpty().take(1500),

            reasoningProfile=AiReasoningProfile.from(p.getString("aiReasoningProfile",null)))

    }

}
