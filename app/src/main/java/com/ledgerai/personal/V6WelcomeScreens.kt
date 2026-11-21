package com.ledgerai.personal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

@Composable fun Onboarding(start:()->Unit,demo:()->Unit,restore:()->Unit) {
    var step by remember {mutableIntStateOf(0)}
    val reduce=LocalV6ReduceMotion.current
    val titles=listOf(v6Text("Uangmu, lebih tertata.","Your money, in order."),v6Text("Beri ruang untuk rencanamu.","Room for your plans."),v6Text("Privat dari awal.","Private from the start."))
    val descriptions=listOf(v6Text("Rekening, transaksi, dan insight dalam satu ruang yang tenang.","Accounts, transactions and insights in one calm space."),v6Text("Atur budget, tagihan, dan tujuan tanpa kehilangan gambaran besarnya.","Plan budgets, bills and goals while keeping the bigger picture."),v6Text("Catatanmu tersimpan di perangkat. Mulai dengan rekening pertamamu.","Your records stay on your device. Start with your first account."))
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()){
            val height=maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min=height).padding(horizontal=24.dp).padding(top=25.dp,bottom=v6BottomClearance()),horizontalAlignment=Alignment.CenterHorizontally){
                Text("arq.",fontSize=24.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
                AnimatedContent(
                    targetState=step,
                    transitionSpec={
                        if(reduce) EnterTransition.None togetherWith ExitTransition.None
                        else {
                            val dir=if(targetState>=initialState) 1 else -1
                            (fadeIn(tween(220,30)) + slideInHorizontally(tween(260,easing=V6Ease)){it/4*dir}) togetherWith
                                (fadeOut(tween(140)) + slideOutHorizontally(tween(220,easing=V6Ease)){-it/6*dir})
                        }
                    },
                    label="onboarding step"
                ){currentStep->
                    Column(horizontalAlignment=Alignment.CenterHorizontally){
                        Box(Modifier.fillMaxWidth().height(270.dp).padding(top=26.dp,bottom=10.dp),contentAlignment=Alignment.Center){
                            if(currentStep==0){
                                Surface(Modifier.size(250.dp,157.dp).graphicsLayer {rotationZ=6f;translationX=4.dp.toPx();translationY=(-19).dp.toPx()},shape=RoundedCornerShape(25.dp),color=Color(0xFFBFB1EF)){}
                                Surface(Modifier.size(250.dp,157.dp).graphicsLayer {rotationZ=-4f}.v6BrightSurface(),shape=RoundedCornerShape(25.dp),color=Lavender,contentColor=BrightCardInk){
                                    Column(Modifier.padding(24.dp)){Text(v6Text("Contoh rekening","Example account"),fontSize=12.sp);Spacer(Modifier.height(24.dp));Text("Rp 8.300.000",fontSize=22.sp,fontWeight=FontWeight.SemiBold,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"));Text(v6Text("Saldo tercatat","Recorded balance"),fontSize=10.sp)}
                                }
                            }else Icon(if(currentStep==1)CoolIcons.Target else CoolIcons.Shield,null,Modifier.size(94.dp),tint=Lavender)
                        }
                        Spacer(Modifier.height(10.dp));Text(titles[currentStep],Modifier.widthIn(max=335.dp),fontSize=30.sp,lineHeight=35.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1).sp,textAlign=TextAlign.Center)
                        Spacer(Modifier.height(14.dp));Text(descriptions[currentStep],Modifier.widthIn(max=310.dp),fontSize=13.sp,lineHeight=21.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)
                    }
                }
                Spacer(Modifier.weight(1f));Spacer(Modifier.height(35.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){repeat(3){i->
                    val dotWidth by animateDpAsState(if(i==step)18.dp else 5.dp,if(reduce)snap() else spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=420f),label="onboarding dot")
                    Box(Modifier.width(dotWidth).height(5.dp).background(if(i==step)MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline,CircleShape))
                }}
                Spacer(Modifier.height(24.dp));Button({if(step<2)step++ else start()},Modifier.fillMaxWidth().height(52.dp),shape=CircleShape,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.onBackground,contentColor=MaterialTheme.colorScheme.background)){Text(v6Text(if(step<2)"Lanjut"else"Buat rekening pertama",if(step<2)"Continue"else"Create first account"),fontSize=12.sp)}
                TextButton({if(step<2)step=2 else demo()},Modifier.fillMaxWidth()){Text(v6Text(if(step<2)"Lewati"else"Jelajahi dengan data contoh",if(step<2)"Skip"else"Explore sample data"),fontSize=11.sp)}
                if(step==2)TextButton(restore){Text(v6Text("Pulihkan backup →","Restore backup →"),fontSize=11.sp)}
            }
        }
    }
}

@Composable fun LockScreen(unlock:()->Unit) {
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(bottom=100.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
            Image(painterResource(R.drawable.arq_mark),"arq.",Modifier.size(54.dp));Spacer(Modifier.height(35.dp))
            Text(v6Text("Selamat datang kembali.","Welcome back."),Modifier.widthIn(max=335.dp),fontSize=30.sp,lineHeight=35.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1).sp,textAlign=TextAlign.Center)
            Spacer(Modifier.height(14.dp));Text(v6Text("Buka ruang keuangan pribadimu.","Unlock your personal financial space."),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)
            Spacer(Modifier.height(45.dp));FilledIconButton(unlock,Modifier.size(76.dp),shape=CircleShape,colors=IconButtonDefaults.filledIconButtonColors(containerColor=Lavender,contentColor=Color(0xFF191A18))){Icon(ArqIcons.Fingerprint,v6Text("Buka arq.","Unlock arq."),Modifier.size(34.dp))}
            Spacer(Modifier.height(15.dp));TextButton(unlock){Text(v6Text("Gunakan kunci perangkat","Use device screen lock"),fontSize=11.sp)}
        }
    }
}

@Composable fun V6LedgerLoading() {
    Column(Modifier.fillMaxSize().safeDrawingPadding(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Image(painterResource(R.drawable.arq_mark),"arq.",Modifier.size(66.dp));Spacer(Modifier.height(25.dp));Text("arq.",fontSize=30.sp,fontWeight=FontWeight.SemiBold)
        Spacer(Modifier.height(32.dp));LinearProgressIndicator(Modifier.width(150.dp).height(3.dp),color=Lavender,trackColor=MaterialTheme.colorScheme.surface)
        Spacer(Modifier.height(14.dp));Text(v6Text("Membuka ledger terenkripsi…","Opening encrypted ledger…"),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
