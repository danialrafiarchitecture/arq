package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

/** Brand artwork is native Compose geometry, sharp at any device density. */
@Composable private fun WelcomeArt(locked:Boolean,modifier:Modifier=Modifier) {
    val line=MaterialTheme.colorScheme.onBackground.copy(alpha=.07f)
    Box(modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val step=44.dp.toPx()
            var x=size.width/2%step
            while(x<size.width){drawLine(line,Offset(x,0f),Offset(x,size.height),1f);x+=step}
            var y=size.height/2%step
            while(y<size.height){drawLine(line,Offset(0f,y),Offset(size.width,y),1f);y+=step}
            drawCircle(Lavender.copy(alpha=.07f),size.minDimension*.44f)
            drawCircle(Lavender.copy(alpha=.08f),size.minDimension*.33f)
            listOf(Offset(size.width*.18f,size.height*.28f),Offset(size.width*.79f,size.height*.7f)).forEach {drawCircle(Lavender,3.dp.toPx(),it)}
        }
        Box(Modifier.size(if(locked)132.dp else 150.dp).background(Brush.linearGradient(listOf(Color(0xFF36342A),Color(0xFF0D0D0D))),RoundedCornerShape(42.dp)).border(1.dp,Color.White.copy(alpha=.14f),RoundedCornerShape(42.dp)),contentAlignment=Alignment.Center) {
            if(locked)Icon(ArqIcons.Lock,null,Modifier.size(64.dp),tint=Lavender)
            else Image(painterResource(R.drawable.arq_mark),null,Modifier.size(85.dp))
        }
        Surface(Modifier.align(Alignment.BottomCenter).offset(y=(-12).dp),shape=CircleShape,color=MaterialTheme.colorScheme.surface,shadowElevation=4.dp) {
            Row(Modifier.padding(horizontal=16.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(if(locked)ArqIcons.Fingerprint else ArqIcons.TrendingUp,null,Modifier.size(17.dp),tint=MaterialTheme.colorScheme.primary)
                Text(UiCopy.text(if(locked)"PRIVATE BY DESIGN" else "A LITTLE MORE BALANCE"),fontSize=9.sp,letterSpacing=1.4.sp,fontWeight=FontWeight.Medium)
            }
        }
    }
}

@Composable fun LegacyOnboarding(start:()->Unit,demo:()->Unit,restore:()->Unit) {
    var step by remember {mutableIntStateOf(0)}
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground) {
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom=v6BottomClearance()),horizontalAlignment=Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal=24.dp,vertical=14.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text(UiCopy.key(R.string.ui_arq_d9b9171c),fontSize=28.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
            Surface(shape=CircleShape,color=MaterialTheme.colorScheme.surface){Text(UiCopy.key(R.string.ui_your_private_ledger_a1d75634),Modifier.padding(horizontal=12.dp,vertical=8.dp),fontSize=9.sp,letterSpacing=1.sp)}
        }
        Spacer(Modifier.height(28.dp))
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,RoundedCornerShape(topStart=36.dp,topEnd=36.dp)).padding(26.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(32.dp,3.dp).background(Lavender,CircleShape))
            Text(UiCopy.text(listOf("Your money, together.","Give every goal room.","Private from the start.")[step]),fontSize=28.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp,textAlign=TextAlign.Center)
            Text(UiCopy.text(listOf("Start with a bank, wallet, savings or credit account. Add more whenever you need.","Track purchases, plan monthly budgets, and grow your savings goals at your own pace.","Your ledger stays encrypted on this device. Enable biometrics and set reminders in Settings.")[step]),fontSize=16.sp,lineHeight=23.sp,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){repeat(3){i->Box(Modifier.size(if(step==i)9.dp else 6.dp).background(if(step==i)Lavender else MaterialTheme.colorScheme.outline,CircleShape))}}
            if(step<2)TextButton({step++}){Text(UiCopy.key(R.string.ui_next_bdef65ae))}
            Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                listOf("Track" to ArqIcons.SwapHoriz,"Plan" to ArqIcons.DonutSmall,"Grow" to ArqIcons.TrendingUp).forEach {(title,icon)->Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){Icon(icon,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.primary);Text(UiCopy.text(title),fontSize=11.sp)}}
            }
            Button(start,Modifier.fillMaxWidth().height(54.dp),colors=ButtonDefaults.buttonColors(containerColor=Lavender,contentColor=Color.Black)){Text(UiCopy.key(R.string.ui_create_my_first_account_429c5768),fontWeight=FontWeight.SemiBold);Spacer(Modifier.width(10.dp));Icon(ArqIcons.ArrowForward,null,Modifier.size(18.dp))}
            OutlinedButton(demo,Modifier.fillMaxWidth().height(50.dp)){Text(UiCopy.key(R.string.ui_explore_with_sample_data_48c6618f))}
            TextButton(restore){Text(UiCopy.key(R.string.ui_restore_an_existing_backup_0c0212d4))}
            Text(UiCopy.key(R.string.ui_offline_encrypted_yours_no_sign_up_required_04c554de),fontSize=11.sp,lineHeight=17.sp,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Aurora(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(130.dp))
    }
}

}

@Composable fun LegacyLockScreen(unlock:()->Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal=26.dp,vertical=20.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(18.dp)) {
            Text(UiCopy.key(R.string.ui_arq_d9b9171c),fontSize=32.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
            Text(UiCopy.key(R.string.ui_balanced_growth_5b49793f),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(36.dp))
            Box(Modifier.size(88.dp).background(MaterialTheme.colorScheme.surfaceVariant,CircleShape),contentAlignment=Alignment.Center){Icon(ArqIcons.Lock,null,Modifier.size(38.dp),tint=MaterialTheme.colorScheme.primary)}
            Text(UiCopy.key(R.string.ui_welcome_back_0d68c1aa),fontSize=11.sp,letterSpacing=2.sp,color=MaterialTheme.colorScheme.primary)
            Text(UiCopy.key(R.string.ui_unlock_your_ledger_8245bb2d),fontSize=28.sp,lineHeight=34.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp,textAlign=TextAlign.Center)
            Text(UiCopy.key(R.string.ui_unlock_your_private_ledger_to_pick_up_where_you_left_off_a82f5ca7),fontSize=15.sp,lineHeight=23.sp,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(84.dp),contentAlignment=Alignment.Center){
            Aurora(Modifier.matchParentSize())
            Button(unlock,Modifier.fillMaxWidth().height(56.dp),colors=ButtonDefaults.buttonColors(containerColor=Lavender,contentColor=Color.Black)){Icon(ArqIcons.Fingerprint,null);Spacer(Modifier.width(10.dp));Text(UiCopy.key(R.string.ui_unlock_arq_b73eab12),fontWeight=FontWeight.SemiBold)}
            }
            Text(UiCopy.key(R.string.ui_use_your_fingerprint_or_device_screen_lock_your_financial_data_833d7f83),fontSize=11.sp,lineHeight=18.sp,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
