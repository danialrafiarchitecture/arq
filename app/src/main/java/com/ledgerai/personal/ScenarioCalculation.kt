package com.ledgerai.personal

/** Deterministic percentage arithmetic; the model supplies assumptions, never a computed answer. */
object ScenarioCalculation {
    fun expression(args:Map<String,Any?>,request:String):String {
        val base=args["percentage_base"]?.toString().orEmpty()
        val rate=args["percentage_rate"]?.toString().orEmpty()
        if(base.isNotBlank()||rate.isNotBlank()) {
            require(base.isNotBlank()&&rate.isNotBlank()) {"Supply both percentage_base and percentage_rate"}
            val amount=Money.parse(base)
            val percent=CreditEngine.rate(rate.trim().removeSuffix("%").trim()).stripTrailingZeros().toPlainString()
            val stated=Regex("(?i)([0-9]+(?:[.,][0-9]+)?)\\s*(?:%|persen\\b|percent\\b)").findAll(request).map {CreditEngine.rate(it.groupValues[1])}.toList()
            require(stated.isEmpty()||stated.any {it.compareTo(percent.toBigDecimal())==0}) {"Use the percentage stated in the request"}
            return "(${java.math.BigDecimal.valueOf(amount,2).toPlainString()})*($percent)/100"
        }
        val expression=args["expression"]?.toString().orEmpty()
        // Legacy expressions remain supported. Reject literal percentage multipliers that
        // omit conversion instead of laundering a mistaken formula into trusted evidence.
        val compact=expression.replace(" ","")
        Regex("(?i)([0-9]+(?:[.,][0-9]+)?)\\s*(?:%|persen\\b|percent\\b)").findAll(request).forEach {match->
            val rateValue=CreditEngine.rate(match.groupValues[1]).stripTrailingZeros().toPlainString()
            val literal=Regex.escape(rateValue)
            val bareRate=Regex("(?:\\*(?:\\($literal\\)|$literal)(?![0-9.,])|(?<![0-9.,])(?:\\($literal\\)|$literal)\\*)").containsMatchIn(compact)
            require(!bareRate||compact.contains("/100")||compact.contains("/100)")) {"A percentage is not a multiplier: use percentage_base and percentage_rate, or divide the percentage by 100"}
        }
        return expression
    }
}
