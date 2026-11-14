package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Composable fun V6BillDate(date:String) {
    val value=LocalDate.parse(date);val days=ChronoUnit.DAYS.between(LocalDate.now(),value)
    Row(Modifier.padding(top=8.dp,bottom=0.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Text(value.dayOfMonth.toString(),fontSize=30.sp,fontWeight=FontWeight.Medium,letterSpacing=(-1).sp)
        Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text(value.format(DateTimeFormatter.ofPattern("MMMM yyyy").withLocale(UiCopy.locale)).uppercase(UiCopy.locale),fontSize=9.sp,letterSpacing=1.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text(when {days==0L->v6Text("Hari ini","Today");days>0->v6Text("Dalam $days hari","In $days days");else->v6Text("${-days} hari lalu","${-days} days ago")},fontSize=9.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable fun V6BillEvent(bill:Bill,hidden:Boolean,subtitle:String,open:()->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.width(3.dp).height(44.dp).background(Color(0xFFC5AD42),RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(7.dp));Surface(onClick=open,modifier=Modifier.weight(1f),shape=RoundedCornerShape(24.dp),color=MaterialTheme.colorScheme.surface){
            Row(Modifier.padding(horizontal=18.dp,vertical=18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Icon(if(bill.loanAccount.isNotBlank())CoolIcons.CreditCard else if(bill.status=="Paid")CoolIcons.Check else CoolIcons.Receipt,null,Modifier.size(22.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(bill.name,fontSize=12.sp,fontWeight=FontWeight.SemiBold);Text(subtitle,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                V6MoneyText(visibleMoney(hidden,bill.amount),fontSize=11.sp,fontWeight=FontWeight.SemiBold)
            }
        }
    }
}
