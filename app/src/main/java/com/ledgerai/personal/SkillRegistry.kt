package com.ledgerai.personal

import com.google.ai.edge.litertlm.ToolCall

enum class SkillKind(val wireName:String,val mutatesLedger:Boolean=false) {
    READ_LEDGER("read_ledger"),PREPARE_TRANSACTION("prepare_transaction"),PREPARE_BILL("prepare_bill"),
    PREPARE_BILL_PAYMENT("prepare_bill_payment"),CHANGE_RECORD("change_record"),CANCEL_DRAFT("cancel_draft"),
    CALCULATE_MONEY("calculate_money"),OPEN_PAGE("open_page"),LOAD_SKILL("load_skill"),
    READ_CONTEXT("read_context"),PREPARE_BUDGET_PLAN("prepare_budget_plan"),REVISE_BUDGET_PLAN("revise_budget_plan"),
    PREPARE_CASHBACK("prepare_cashback")
}

/** The legacy wire protocol is an adapter into a closed executor set, never executable code. */
data class SkillRequest(val kind:SkillKind,val slots:Map<String,String?>)
object SkillRegistry {
    @Volatile var instruction:String=""
        private set
    private var guides:Map<SkillKind,String> = emptyMap()
    var catalog:String=""
        private set
    fun initialize(context:android.content.Context) {
        instruction=context.assets.open("agent-skills/SKILL.md").bufferedReader(Charsets.UTF_8).use {it.readText()}
        require(instruction.length<=5000)
        guides=SkillKind.entries.filter {it!=SkillKind.LOAD_SKILL}.associateWith {kind->
            context.assets.open("agent-skills/${kind.wireName.replace('_','-')}/SKILL.md").bufferedReader(Charsets.UTF_8).use {it.readText()}.also {require(it.length<=8000)}
        }
        catalog=guides.entries.joinToString("\n") {(kind,guide)->kind.wireName+": "+guide.lineSequence().first {it.startsWith("description:")}.substringAfter("description:").trim()}
    }
    fun guide(name:String):String {
        val kind=SkillKind.entries.firstOrNull {it.wireName==name||it.wireName.replace('_','-')==name}?:error("Unknown skill")
        return requireNotNull(guides[kind]){"Skill guide unavailable"}.substringAfter("\n---\n").trim()
    }
    fun contextGuide(pending:Boolean,lastRead:Boolean):String = when {
        pending->guides[SkillKind.CHANGE_RECORD]
        lastRead->guides[SkillKind.READ_LEDGER]
        else->null
    }?.substringAfter("\n---\n")?.trim().orEmpty()
    fun decode(call:ToolCall):SkillRequest {
        val kind=SkillKind.entries.firstOrNull {it.wireName==call.name}?:error("Unsupported skill")
        require(call.arguments.size<=32){"Too many parameters"}
        val slots=call.arguments.mapValues {(_,value)->
            require(value==null||value is String||value is Number||value is Boolean){"Invalid skill parameter"}
            value?.toString()?.also {require(it.length<=2000){"Parameter is too long"}}
        }
        val custom = when(kind) {
            SkillKind.READ_CONTEXT -> setOf("domain","month","query")
            SkillKind.PREPARE_BUDGET_PLAN -> setOf("month","history_months","scenario","categories","expected_income","savings_target")
            SkillKind.REVISE_BUDGET_PLAN -> setOf("edits")
            SkillKind.PREPARE_CASHBACK -> setOf("target")
            else -> null
        }
        if(custom != null) require(slots.keys.all { it in custom }) { "Unsupported skill parameter." }
        return SkillRequest(kind,slots)
    }
}
