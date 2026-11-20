package com.ledgerai.personal

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.ai.edge.litertlm.ToolCall

/** Interpret model-generated plans, never user/file text. Execution still uses the skill allowlist. */
object AgentPlanCodec {
    fun prose(text:String):String? {
        var content=text.trim()
        Regex("(?is)^```(?:text|markdown)?\\s*\\n(.*?)\\n```$").matchEntire(content)?.let {content=it.groupValues[1].trim()}
        return content.takeIf(::plainReply)
    }
    fun plainReply(text:String):Boolean {
        val t=text.trim()
        return t.isNotEmpty()&&!t.startsWith("{")&&!t.startsWith("[")&&!t.contains("```")&&!Regex("(?i)<\\|tool|call:|\"(?:goal|arguments|tool_name)\"\\s*:|\\b(?:read_ledger|prepare_transaction|change_record|prepare_bill|prepare_bill_payment|calculate_money|read_context|prepare_budget_plan|revise_budget_plan|prepare_cashback)\\s*[({:]").containsMatchIn(t)
    }
    fun reply(text:String):String? {
        val root=objectFrom(text)?:return null
        val body=root.get("function")?.takeIf {it.isJsonObject}?.asJsonObject?:root
        if(body.get("name")?.takeIf {it.isJsonPrimitive}?.asString!="answer")return null
        val args=body.get("arguments")?.takeIf {it.isJsonObject}?.asJsonObject
        return (body.get("reply")?:args?.get("reply")?:args?.get("text"))?.takeIf {it.isJsonPrimitive}?.asString?.let(::prose)
    }
    fun objectFrom(text:String):JsonObject?=runCatching {
        val start=text.indexOf('{');require(start>=0)
        var depth=0;var quoted=false;var escaped=false
        for(i in start until text.length){val c=text[i];if(quoted){if(escaped)escaped=false else if(c=='\\')escaped=true else if(c=='"')quoted=false}else when(c){'"'->quoted=true;'{'->depth++;'}'->{depth--;if(depth==0)return@runCatching JsonParser.parseString(text.substring(start,i+1)).asJsonObject}}}
        null
    }.getOrNull()
    fun call(text:String):ToolCall? {
        val j=objectFrom(text)?:return null
        val nested=j.get("function")?.takeIf {it.isJsonObject}?.asJsonObject
        val body=nested?:j
        fun str(vararg keys:String)=keys.firstNotNullOfOrNull {key->body.get(key)?.takeIf {it.isJsonPrimitive}?.asString}.orEmpty()
        val name=str("name","tool_name","tool","function_name","function")
        if(name=="answer")return null // Quoted examples in prose are not execution plans.
        val rawArgs=listOf("arguments","parameters","args").firstNotNullOfOrNull {body.get(it)}
        val arguments=when {rawArgs?.isJsonObject==true->rawArgs.asJsonObject;rawArgs?.isJsonPrimitive==true->objectFrom(rawArgs.asString);else->body}?:return null
        val args=arguments.entrySet().associate {(key,value)->key to if(value.isJsonNull)null else if(value.isJsonPrimitive)value.asString else value.toString()}.toMutableMap()
        val aliases=mapOf("source" to listOf("account","account_id","payment_method","source_account","from_account","from_account_id","source_account_id"),"destination" to listOf("to_account","destination_account","recipient_account","to_account_id","destination_account_id"),"type" to listOf("transaction_type"),"merchant" to listOf("merchant_name","description"),"amount" to listOf("nominal"),"fee" to listOf("admin_fee","transfer_fee"),"cashback" to listOf("cashbackPercent","cashback_percent"),"months" to listOf("installments","tenor"),"rate" to listOf("interest_rate","monthlyRate"),"interestMethod" to listOf("interest_method"),"effectiveFrom" to listOf("effective_from"),"kind" to listOf("record_type"),"target" to listOf("targetId","target_id","record_id","bill_id","plan_id","loan_id","goal_id","budget_id","id"))
        aliases.forEach {(canonical,alternatives)->if(args[canonical].isNullOrBlank())alternatives.firstNotNullOfOrNull {args[it]?.takeIf(String::isNotBlank)}?.let {args[canonical]=it}}
        val action=str("action")
        // Some local-model responses contain a complete typed argument object without its
        // function envelope. Accept only these unambiguous, model-origin contracts; the
        // same native validator and mandatory review still apply. Never infer an action
        // from arbitrary prose, a quoted answer or an unknown function name.
        if(name.isBlank()&&action.isBlank()&&runCatching {JsonParser.parseString(text.trim()).isJsonObject}.getOrDefault(false)) {
            if(args["kind"] in setOf("transaction","delete_transaction","bill","loan","budget","goal","rule")&&!args["target"].isNullOrBlank())
                return ToolCall("change_record",args)
            if(args["type"] in setOf("Expense","Income","Refund","Transfer","Savings","Savings withdrawal","Borrow","Repay","Lend","Collect")&&!args["amount"].isNullOrBlank()&&!args["source"].isNullOrBlank())
                return ToolCall("prepare_transaction",args)
        }
        if(name.isNotBlank()&&action.isBlank())return ToolCall(name,args)
        val kind=mapOf("transaction_edit" to "transaction","transaction_delete" to "delete_transaction","bill_edit" to "bill","loan_edit" to "loan","budget" to "budget","goal" to "goal","rule" to "rule")[action]
        if(kind!=null){args["kind"]=kind;args["target"]=args["target"]?:args["merchant"].orEmpty();return ToolCall("change_record",args)}
        return when(action){"transaction"->ToolCall("prepare_transaction",args);"bill_settle"->ToolCall("prepare_bill_payment",args);"bill_new"->{args["name"]=args["merchant"].orEmpty();ToolCall("prepare_bill",args)};else->null}
    }
}
