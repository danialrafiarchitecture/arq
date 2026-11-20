package com.ledgerai.personal

/** Native decoding shapes, separate from prompts and from authorization/financial validation. */
object AgentOutputFormats {
    const val goalPattern="(answer|ledger|capture|review|revise|navigate|compose)"
    private val transactionTypes=listOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Borrow","Repay","Lend","Collect")
    private val scopes=listOf("transactions","spending","income","bills","accounts","budgets","goals","loans")
    private const val decimal="^(?:[0-9]+(?:[.,][0-9]+)?)?$"
    private const val iso="^(?:[0-9]{4}-[0-9]{2}-[0-9]{2})?$"

    private fun string(values:List<String>?=null,pattern:String?=null):Map<String,Any> = buildMap {
        put("type","string");if(values!=null)put("enum",values.distinct());if(pattern!=null)put("pattern",pattern)
    }
    private fun shape(properties:Map<String,Any>,required:List<String> = emptyList()):Map<String,Any> = mapOf("type" to "object","properties" to properties,"required" to required,"additionalProperties" to false)
    private fun accountValues(tools:AgentTools)=listOf("")+tools.snapshot.accounts.flatMap {listOf(it.name,tools.accountReference(it.id))}.filter(String::isNotBlank)
    private fun field(tool:String,key:String,tools:AgentTools):Map<String,Any> = when(key) {
        "type"->string(transactionTypes)
        "source","destination"->string(accountValues(tools))
        // Dynamic/custom category enums can exceed LiteRT's grammar parser budget.
        // Membership is validated by the financial tool, never by generated labels alone.
        "category"->string()
        "scope"->string(scopes)
        "domain"->string(CapabilityDomain.entries.map { it.name.lowercase(java.util.Locale.ROOT) })
        "scenario"->string(BudgetScenario.entries.map { it.name })
        "history_months"->string(listOf("3","4","5","6"))
        "kind"->string(listOf("transaction","delete_transaction","bill","loan","budget","goal","rule"))
        "page"->string(AgentTools.pages)
        "form"->string(listOf("","Expense","Income","Transfer","Savings","Refund"))
        "recurrence"->string(listOf("Once","Monthly","Yearly","Weekly"))
        "interestMethod"->string(CreditEngine.methods+"Unspecified")
        "months"->mapOf("type" to "integer","minimum" to 0,"maximum" to 120)
        "amount","fee","rate","cashback","percentage_base","percentage_rate"->string(pattern=decimal)
        "date","due","effectiveFrom"->string(pattern=iso)
        "period"->string(pattern="^(?:selected|this_month|this_week|last_week|today|yesterday|upcoming|overdue|all|[0-9]{4}-[0-9]{2})$")
        "name"->if(tool=="load_skill")string(SkillKind.entries.filter {it!=SkillKind.LOAD_SKILL}.map {it.wireName})else string()
        else->string()
    }
    private fun required(tool:String)=when(tool) {
        "prepare_transaction"->listOf("type")
        "prepare_bill"->listOf("name")
        "prepare_bill_payment"->listOf("target")
        "change_record"->listOf("kind","target")
        "read_ledger"->listOf("scope")
        "read_context"->listOf("domain")
        "revise_budget_plan"->listOf("edits")
        "prepare_cashback"->listOf("target")
        "open_page"->listOf("page")
        "load_skill"->listOf("name")
        else->emptyList()
    }
    private fun arguments(tool:String,keys:List<String>,tools:AgentTools)=shape(keys.associateWith {field(tool,it,tools)},required(tool))
    private fun arguments(tool:String,tools:AgentTools):Map<String,Any> {
        val spec=tools.plannerSpecs().first {it.first==tool}
        return arguments(tool,spec.third.keys.toList(),tools)
    }
    fun transaction(tools:AgentTools):Map<String,Any> {
        val fields=listOf("type","amount","source","destination","fee","merchant","category","date","months","rate","interestMethod","cashback")
        return shape(fields.associateWith {field("prepare_transaction",it,tools)},listOf("type","amount","source"))
    }
    fun correction(tools:AgentTools,kind:String="transaction"):Map<String,Any> {
        val keys=when(kind){"loan"->listOf("amount","source","date","months","rate","interestMethod");"bill"->listOf("amount","source","category","date","effectiveFrom");else->listOf("amount","source","destination","type","fee","merchant","category","date","months","rate","interestMethod")}
        return shape(keys.associateWith {field("change_record",it,tools)})
    }
    fun billReview(tools:AgentTools,payment:Boolean):Map<String,Any> {
        val tool=if(payment)"prepare_bill_payment"else"prepare_bill"
        val keys=if(payment)listOf("source","date","due")else listOf("name","amount","source","date","recurrence","category")
        return shape(keys.associateWith {field(tool,it,tools)},if(payment)emptyList()else listOf("name"))
    }
    fun lookup(tools:AgentTools)=shape(listOf("scope","period","query").associateWith {field("read_ledger",it,tools)},listOf("scope","period","query"))
    fun evidence(tools:AgentTools):Map<String,Any> = mapOf("oneOf" to listOf("read_ledger","calculate_money").map {tool->
        shape(mapOf("skill" to string(listOf(tool)),"goal" to string(listOf("answer","review")),"arguments" to arguments(tool,tools)),listOf("skill","goal","arguments"))
    })
    fun planner(tools:AgentTools,goal:String):Map<String,Any> {
        val calls=tools.plannerSpecs(tools.loadedSkillName,goal).map {(name,_,fields)->
            shape(mapOf("name" to string(listOf(name)),"arguments" to arguments(name,fields.keys.toList(),tools)),listOf("name","arguments"))
        }
        val answer=shape(mapOf("name" to string(listOf("answer")),"reply" to string()),listOf("name","reply"))
        return mapOf("oneOf" to calls+answer)
    }
}
