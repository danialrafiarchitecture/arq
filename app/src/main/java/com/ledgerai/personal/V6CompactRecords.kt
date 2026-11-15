package com.ledgerai.personal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

/** V6 compact-row, used by the root previews without replacing full transaction editors. */
@Composable internal fun V6CompactRecord(icon:ImageVector,title:String,subtitle:String,value:String,last:Boolean,open:()->Unit) {
    Column {
        Surface(onClick=open,color=Color.Transparent){
            Row(Modifier.fillMaxWidth().padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Surface(Modifier.size(39.dp),shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.surface){Box(contentAlignment=Alignment.Center){Icon(icon,null,Modifier.size(20.dp))}}
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(title,fontSize=12.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(subtitle,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                V6MoneyText(value,Modifier.widthIn(max=140.dp),fontSize=11.sp,fontWeight=FontWeight.Medium)
            }
        }
        if(!last)HorizontalDivider(color=MaterialTheme.colorScheme.outline,thickness=1.dp)
    }
}

@Composable internal fun V6WalletMetric(title:String,value:String,open:()->Unit) {
    Surface(onClick=open,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),color=Color.Transparent,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)){
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(title,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            V6MoneyText(value,fontSize=18.sp,fontWeight=FontWeight.Bold)
        }
    }
}
