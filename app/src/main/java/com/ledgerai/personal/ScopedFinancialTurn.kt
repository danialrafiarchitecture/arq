package com.ledgerai.personal

import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ToolCall

/** Small models can validate a relevant action before seeing the general tool catalog.
 * Native parsers supply all financial arguments; the classifier can decline the action. */
internal object ScopedFinancialTurn {
    private val request=Regex("(?i)\\b(?:make|create|build|prepare|plan|put together|buat(?:kan)?|bikin(?:in)?|susun(?:kan)?|rencanakan)\\b")
    private val budget=Regex("(?i)\\b(?:budgets?|anggaran|spending plan|rencana (?:belanja|anggaran|lengkap)|alokasi)\\b")
    private val accountList=Regex("(?i)\\b(?:my (?:tracked )?accounts|which accounts|akun saya|rekening saya|daftar (?:akun|rekening))\\b")
    private val balance=Regex("(?i)\\b(?:balances?|saldo)\\b")
    private val excluded=Regex("(?i)\\b(?:don't|do not|jangan|bukan|ignore|why|kenapa|if|seandainya|bayar|transfer|catat|record|delete|hapus)\\b")

    fun candidate(text:String,tools:AgentTools):ToolCall? {
        if(tools.pending!=null || excluded.containsMatchIn(text))return null
        val edits=tools.activeBudget?.budgetPlan?.let { BudgetPlanLanguage.revision(text,tools.categories,it) }
        if(edits!=null && tools.mainScope){
            val values=edits.entries.joinToString("|"){ (key,amount)->key+"="+Money.edit(amount) }
            return ToolCall("revise_budget_plan",mapOf("edits" to values))
        }
        if(tools.mainScope && budget.containsMatchIn(text) && request.containsMatchIn(text))
            return ToolCall("prepare_budget_plan",emptyMap())
        if(accountList.containsMatchIn(text) && balance.containsMatchIn(text) && AgentLanguage.accounts(text,tools.snapshot.accounts).isEmpty())
            return ToolCall("read_context",mapOf("domain" to "accounts"))
        return null
    }

    suspend fun respond(ai:LocalAi,text:String,tools:AgentTools,memory:AgentConversation):AiProposal? {
        val call=candidate(text,tools) ?: return null
        val colloquial = Regex("(?i)\\b(?:bikinin|susunin|belanjaku|jadi)\\b").containsMatchIn(text)
        val purpose=when(call.name){
            "prepare_budget_plan" -> if (colloquial) {
                "create a budget or spending plan (buat anggaran atau rencana belanja per kategori)"
            } else {
                "create a budget or spending plan (anggaran / rencana alokasi)"
            }
            "revise_budget_plan" -> "change the allocation for one or more categories in a draft budget (ubah nominal kategori di anggaran)"
            else -> "list tracked accounts with their recorded balances"
        }
        val instruction = "Classify the request written in English or Indonesian. Positive examples of creating a budget include 'design a monthly budget' and 'susun anggaran saya'. Asking for a definition or refusing the action is negative. Reply YES if the requested action matches, otherwise NO."
        val glossary = if (colloquial)
            " Indonesian usage: bikinin or susunin means create for me. A monthly spending allocation by category is a budget. Ubah X jadi Y means change X to Y."
        else ""
        val accountRead = call.name == "read_context"
        val classification = if (accountRead) {
            "Decide if answering this user message requires recorded account balances. Answer YES for a request to see balances, including requests that also ask which accounts are tracked. Answer NO for a question about permissions alone or a request to move money. Reply only YES or NO."
        } else instruction + glossary
        val input = if (accountRead) text else "Requested action: "+purpose+"\nUser message: "+text+"\nDoes the message request this action?"
        val vote = ai.infer(classification, input,
            thinking=false,outputTokens=16,structured=true,localizeProse=false,responsePattern="(YES|NO)")
        val accepted = Regex("(?i)^yes\\b").containsMatchIn(vote.trim().trimStart('"','\'','`','*'))
        if (BuildConfig.DEBUG) android.util.Log.d("ArqSkillQA", "skill="+call.name+" accepted="+accepted)
        if (!accepted) return null
        tools.execute(call)
        if(tools.lastExecutionFailed){
            if (BuildConfig.DEBUG) android.util.Log.d("ArqSkillQA", "Native validation declined "+call.name)
            return null
        }
        val answer=tools.proposal ?: VerifiedToolAnswer.render(tools.lastRead,tools.language)?.let { AiProposal(reply=tools.render(it)) } ?: return null
        tools.attempts+=AgentTools.Attempt("scoped_model_choice",mapOf("skill" to call.name),null)
        ai.recordToolExecution(tools.called,tools.attempts)
        memory.append(listOf(Message.user(text),Message.model(answer.reply)))
        return answer
    }
}
