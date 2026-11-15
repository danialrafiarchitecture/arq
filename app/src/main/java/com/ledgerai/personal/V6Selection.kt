package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

/** One selection pattern for accounts, categories, language and other long option lists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun V6OptionPicker(title:String,options:List<String>,selected:String,display:(String)->String,select:(String)->Unit,dismiss:()->Unit){
    var query by remember {mutableStateOf("")}
    val rows=remember(options,query){options.withIndex().filter {query.isBlank()||display(it.value).contains(query,true)}}
    ModalBottomSheet(contentWindowInsets={WindowInsets(0)},onDismissRequest=dismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.background,shape=RoundedCornerShape(topStart=28.dp,topEnd=28.dp)){
        Column(Modifier.fillMaxWidth().padding(horizontal=24.dp).padding(bottom=v6BottomClearance()),verticalArrangement=Arrangement.spacedBy(14.dp)){
            Text(title.ifBlank {v6Text("Pilih opsi","Choose an option")},fontSize=20.sp,lineHeight=26.sp,fontWeight=FontWeight.SemiBold)
            if(options.size>6)V6SearchField(query,{query=it},v6Text("Cari pilihan","Search options"))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max=420.dp).v6FooterFade().testTag("v6-option-list"),contentPadding=PaddingValues(bottom=48.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                itemsIndexed(rows,key={_,row->row.index}){_,row->
                    val active=row.value==selected
                    Surface(onClick={select(row.value);dismiss()},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).semantics {role=Role.RadioButton;this.selected=active},shape=RoundedCornerShape(17.dp),color=if(active)MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,contentColor=if(active)MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface){
                        Row(Modifier.padding(horizontal=16.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            Text(display(row.value),Modifier.weight(1f),fontSize=13.sp,lineHeight=19.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal)
                            if(active)Icon(CoolIcons.Check,null,Modifier.size(18.dp))
                        }
                    }
                }
                if(rows.isEmpty())item{Caption(v6Text("Tidak ada pilihan yang cocok.","No matching options."))}
            }
        }
    }
}

@Composable fun V6DropdownMenu(expanded:Boolean,onDismissRequest:()->Unit,modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
    DropdownMenu(expanded,onDismissRequest,modifier.heightIn(max=360.dp),shape=RoundedCornerShape(20.dp),containerColor=MaterialTheme.colorScheme.surface,tonalElevation=0.dp,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline),content=content)
}
