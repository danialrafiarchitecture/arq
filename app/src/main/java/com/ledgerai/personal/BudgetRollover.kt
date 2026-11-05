package com.ledgerai.personal

import androidx.room.withTransaction
import java.time.YearMonth

object BudgetRollover {
    suspend fun refresh(db:LedgerDatabase,month:YearMonth=YearMonth.now())=db.withTransaction {
        val dao=db.ledger();val all=dao.currentBudgets()
        val cursor=dao.currentHistories().firstOrNull {it.id=="budget-month-cursor"}?.payload?.trim('"')?.let {YearMonth.parse(it)}
        if(cursor!=null && cursor>month)return@withTransaction
        var previous=cursor?:all.map {YearMonth.parse(it.month)}.filter {it<=month}.maxOrNull()?:month
        while(previous<month){
            val next=previous.plusMonths(1);val rows=dao.currentBudgets()
            rows.filter {it.month==previous.toString()}.forEach {b->
                if(rows.none {it.category==b.category && it.month==next.toString()})dao.put(b.copy(id="budget-${next}-${b.category}",month=next.toString(),adjustment=0))
            };previous=next
        }
        dao.put(ScheduleHistory("budget-month-cursor","budget",1,"\"$month\""))
    }
}
