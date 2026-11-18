package com.ledgerai.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

/** HTML V6 bottom search: fixed 56px capsule with one outline and 12px input. */
@Composable fun V6SearchField(value:String,change:(String)->Unit,hint:String,modifier:Modifier=Modifier,trailing:(@Composable ()->Unit)?=null,fieldModifier:Modifier=Modifier,onSearch:()->Unit={}) {
    Surface(modifier.fillMaxWidth().height(48.dp),shape=CircleShape,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)){
        Row(Modifier.padding(horizontal=17.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Icon(CoolIcons.Search,null,Modifier.size(19.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            val style=LocalTextStyle.current.copy(fontSize=12.sp,lineHeight=18.sp,color=MaterialTheme.colorScheme.onSurface,platformStyle=androidx.compose.ui.text.PlatformTextStyle(includeFontPadding=false))
            BasicTextField(value,change,Modifier.weight(1f).then(fieldModifier).v6RevealOnFocus().semantics {contentDescription=hint},singleLine=true,textStyle=style,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Search),keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSearch={onSearch()}),cursorBrush=SolidColor(MaterialTheme.colorScheme.onSurface),decorationBox={field->Box(contentAlignment=Alignment.CenterStart){if(value.isEmpty())Text(hint,style=style.copy(color=MaterialTheme.colorScheme.onSurfaceVariant));field()}})
            if(value.isNotEmpty())IconButton({change("")},Modifier.size(32.dp)){Icon(CoolIcons.Close,v6Text("Hapus pencarian","Clear search"),Modifier.size(18.dp))}else trailing?.invoke()
        }
    }
}

@Composable fun V6SearchLauncher(hint:String,modifier:Modifier=Modifier,open:()->Unit){
    Surface(onClick=open,modifier=modifier.height(48.dp).semantics {contentDescription=hint},shape=CircleShape,color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)){
        Row(Modifier.padding(horizontal=17.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){Icon(CoolIcons.Search,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant);Text(hint,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    }
}
