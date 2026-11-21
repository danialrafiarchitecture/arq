package com.ledgerai.personal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Edits a draft only. The parent transaction still passes the same reviewed-write validator. */
@Composable fun V6SplitEditor(initial:String,total:Long,categories:List<Category>,dismiss:()->Unit,apply:(String)->Unit) {
    val rows=remember(initial){mutableStateListOf<Pair<String,String>>().apply {
        initial.split(';').filter {it.isNotBlank()}.forEach {part->add(part.substringBefore('|') to part.substringAfter('|',""))}
        if(isEmpty())add((categories.firstOrNull()?.name.orEmpty()) to Money.edit(total))
    }}
    var error by remember {mutableStateOf<String?>(null)}
    val sum=rows.sumOf {runCatching {Money.parse(it.second)}.getOrDefault(0)}
    Form(v6Text("Split kategori","Split categories"),dismiss,fullScreen=true,footer={SaveButton(v6Text("Gunakan pembagian","Apply split")){
        runCatching {
            require(rows.isNotEmpty()&&rows.all {it.first.isNotBlank()&&Money.parse(it.second)>0}){v6Text("Pilih kategori dan nominal setiap bagian.","Choose a category and amount for each part.")}
            require(rows.map {it.first}.distinct().size==rows.size){v6Text("Gabungkan bagian dengan kategori yang sama.","Combine parts in the same category.")}
            require(sum==total){v6Text("Jumlah pembagian harus sama dengan nominal transaksi.","Split amounts must equal the transaction amount.")}
            apply(rows.joinToString(";"){(category,amount)->"$category|${Money.edit(Money.parse(amount))}"})
        }.onFailure {error=it.message}
    }}){
        V6DetailLine(v6Text("Nominal transaksi","Transaction amount"),DisplayMoney.format(total))
        rows.indices.forEach {index->val row=rows[index]
            Panel {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(v6Text("Bagian ${index+1}","Part ${index+1}"),Modifier.weight(1f),fontSize=11.sp);IconButton({rows.removeAt(index)}){Icon(CoolIcons.Close,v6Text("Hapus bagian","Remove part"),Modifier.size(18.dp))}}
                Choice("Category",row.first,categories.map {it.name}){rows[index]=it to row.second}
                Field(v6Text("Nominal · IDR","Amount · IDR"),row.second,{rows[index]=row.first to it})
            }
        }
        TextButton({rows.add((categories.firstOrNull {c->rows.none {it.first==c.name}}?.name.orEmpty()) to "")}){Icon(CoolIcons.Add,null,Modifier.size(16.dp));Spacer(Modifier.width(8.dp));Text(v6Text("Tambah kategori","Add category"),fontSize=12.sp)}
        V6DetailLine(v6Text("Belum dibagi","Unallocated"),DisplayMoney.format(total-sum))
        InlineValidationMessage(error)
        if(initial.isNotBlank())TextButton({apply("")}){Text(v6Text("Hapus pembagian","Clear split"),fontSize=12.sp)}
    }
}

/** Displayed only from the database success callback, never a timed simulation. */
@Composable fun V6Recorded(entry:Entry,accounts:List<Account>,hidden:Boolean,dismiss:()->Unit,view:()->Unit) {
    val keyboard=LocalSoftwareKeyboardController.current
    val reduce=LocalV6ReduceMotion.current
    val badgeProgress=remember {Animatable(if(reduce)1f else 0f)}
    val titleProgress=remember {Animatable(if(reduce)1f else 0f)}
    val cardProgress=remember {Animatable(if(reduce)1f else 0f)}
    LaunchedEffect(Unit){
        keyboard?.hide()
        if(reduce){
            badgeProgress.snapTo(1f);titleProgress.snapTo(1f);cardProgress.snapTo(1f)
        }else {
            launch { badgeProgress.animateTo(1f,spring(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=420f)) }
            launch { delay(70); titleProgress.animateTo(1f,tween(260,easing=V6Ease)) }
            launch { delay(140); cardProgress.animateTo(1f,tween(280,easing=V6Ease)) }
        }
    }
    Dialog(dismiss,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
        val bottom=v6BottomClearance();val density=LocalDensity.current;var footerPixels by remember {mutableIntStateOf(0)}
        val footerHeight=with(density){footerPixels.toDp()}
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Box(Modifier.fillMaxSize()){
                Column(Modifier.fillMaxSize().padding(bottom=footerHeight).statusBarsPadding().v6FooterFade().verticalScroll(rememberScrollState()).padding(horizontal=24.dp).padding(top=125.dp,bottom=48.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Box(Modifier.size(76.dp).graphicsLayer {
                        val s=0.7f+0.3f*badgeProgress.value
                        scaleX=s;scaleY=s;alpha=badgeProgress.value
                    }.background(Color(0xFFE8DCA9),CircleShape),contentAlignment=Alignment.Center){Icon(CoolIcons.Check,null,Modifier.size(34.dp),tint=Color(0xFF2B2C21))}
                    Spacer(Modifier.height(27.dp))
                    Text(v6Text("Tercatat.","Recorded."),Modifier.graphicsLayer {
                        alpha=titleProgress.value;translationY=10.dp.toPx()*(1f-titleProgress.value)
                    },fontSize=29.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-1).sp)
                    Spacer(Modifier.height(30.dp))
                    Panel(Modifier.graphicsLayer {
                        alpha=cardProgress.value;translationY=12.dp.toPx()*(1f-cardProgress.value)
                    }) {
                        Text(entry.merchant.ifBlank {UiCopy.text(entry.type)},fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                        V6MoneyText(visibleMoney(hidden,entry.amount),fontSize=28.sp,fontWeight=FontWeight.SemiBold)
                        Text(accounts.firstOrNull {it.id==entry.account}?.name.orEmpty(),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                V6EdgeFade(false,Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(footerHeight+24.dp))
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged {footerPixels=it.height}.padding(horizontal=24.dp).padding(bottom=bottom),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Button(view,Modifier.fillMaxWidth().height(52.dp),shape=CircleShape,colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.onBackground,contentColor=MaterialTheme.colorScheme.background)){Text(v6Text("Lihat transaksi","View transaction"),fontSize=12.sp)}
                    TextButton(dismiss,Modifier.fillMaxWidth().height(48.dp)){Text(v6Text("Selesai","Done"),fontSize=12.sp)}
                }
            }
        }
    }
}
