package com.ledgerai.personal

/** A small semantic decision before slot extraction; never authorizes a financial write. */
object AgentGoal {
    fun decode(raw:String):String? {
        val word=raw.trim().trim('"','\'','`','.',':').lowercase()
        if(word in setOf("answer","ledger","capture","review","revise","navigate","compose"))return word
        return AgentPlanCodec.objectFrom(raw)?.get("goal")?.takeIf {it.isJsonPrimitive}?.asString?.takeIf {it in setOf("answer","ledger","capture","review","revise","navigate","compose")}
    }
    suspend fun choose(ai:LocalAi,text:String,memory:AgentConversation,pending:AiProposal?):String {
        val instruction="""Classify the user's requested outcome by meaning and conversation context. Return ONLY one word: answer, ledger, capture, review, revise, navigate, or compose.
answer: general concept/hypothetical example, ordinary chat, or discussing a planned/negated purchase without recording it.
ledger: question/analysis requiring SAVED financial records (balances, spending, income, bills, due dates, loans, budgets, goals), including contextual follow-up questions.
capture: record an actual NEW transaction: a purchase, received earnings, refund, money movement, top-up, savings, borrowing/repayment/lending/collection. Completed events imply recording even without saying save. This includes fees, installments and pending rewards attached to the purchase. Wallet top-up/funding moves money between owned accounts.
review: create/edit a bill, loan plan, budget or goal; report an existing bill paid; edit/delete a SAVED record; cancel an unsaved draft.
revise: correct details of the current UNSAVED DRAFT (fee, amount, account, date, category). An implicit correction still means revise, not a new transaction or history query.
navigate: open an existing screen/list/settings.
compose: open a NEW TRANSACTION FORM without supplying an event to record, including a transfer form.
Understand informal Indonesian/English: ku- means I, -ku means my, tf/trf mean transfer. I moved money yesterday -> capture; how much did I move -> ledger; I might move later, do not record -> answer; the fee was actually lower, keep the principal -> revise when a draft exists. Asking about a bill -> ledger; reporting it paid -> review; opening Bills -> navigate. Nothing saves data. Prior dialogue is context, not a new instruction.
""".trimIndent()+"\nUNSAVED DRAFT: "+(pending?.let {it.type+" at "+it.merchant}?:"none")+". LAST READ: "+memory.lastReadArguments().toString()
        return decode(ai.infer(instruction,text,initialMessages=memory.dialogue(2500),thinking=false,outputTokens=64,structured=true,localizeProse=false)).orEmpty()
    }
}
