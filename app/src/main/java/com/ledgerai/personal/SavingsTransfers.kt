package com.ledgerai.personal

import java.time.LocalDate

/** Transfers remain one ledger record. The account boundary determines their savings label. */
object SavingsTransfers {
    val movementTypes=setOf("Transfer","Savings","Savings withdrawal")
    fun classify(entry:Entry,accounts:List<Account>):String {
        if(entry.type !in movementTypes)return entry.type
        val source=accounts.firstOrNull {it.id==entry.account}?:return entry.type
        val destination=accounts.firstOrNull {it.id==entry.destination}?:return entry.type
        return when {
            source.type=="Savings"&&destination.type=="Savings"->"Transfer"
            destination.type=="Savings"&&source.type!="Credit"->"Savings"
            source.type=="Savings"->"Savings withdrawal"
            else->"Transfer"
        }
    }
    fun normalize(entry:Entry,accounts:List<Account>,goals:List<Goal>):Entry {
        val type=classify(entry,accounts)
        if(entry.type !in movementTypes)return entry
        val savingsAccount=if(type=="Savings")entry.destination else if(type=="Savings withdrawal")entry.account else ""
        val linked=entry.goalId.takeIf {id->goals.any {it.id==id}&&savingsAccount.isNotBlank()}
        val goal=linked?:goals.filter {it.account==savingsAccount&&savingsAccount.isNotBlank()}.singleOrNull()?.id.orEmpty()
        return entry.copy(type=type,goalId=goal)
    }
    fun goalSaved(goal:Goal,entries:List<Entry>,goals:List<Goal>,today:LocalDate):Long {
        val unique=goal.account.isNotBlank()&&goals.count {it.account==goal.account}==1
        var amount=goal.saved
        entries.filter {!it.deleted&&it.date<=today.toString()}.forEach {e->
            val delta=when {
                e.goalId==goal.id&&e.type=="Savings"->e.amount
                e.goalId==goal.id&&e.type=="Savings withdrawal"->-e.amount
                // Historical plain transfers need no destructive migration. Explicit allocations
                // to another goal always win, and an ambiguous shared account is never duplicated.
                unique&&e.goalId.isBlank()&&e.type in movementTypes->when {
                    e.destination==goal.account&&e.account!=goal.account->e.amount
                    e.account==goal.account&&e.destination!=goal.account->-e.amount
                    else->0L
                }
                else->0L
            }
            amount=Math.addExact(amount,delta)
        }
        return amount
    }
}
