package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*

/** Shared V6 confirmation for native states not fully drawn in the handover. */
@Composable fun V6Confirmation(title:String,confirmLabel:String,dismiss:()->Unit,confirm:()->Unit,danger:Boolean=false,enabled:Boolean=true,content:@Composable ()->Unit) {
    Form(title,dismiss,fullScreen=true,footer={
        Button(confirm,Modifier.fillMaxWidth().height(52.dp),enabled=enabled,colors=ButtonDefaults.buttonColors(containerColor=if(danger)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,contentColor=if(danger)MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.background)){Text(confirmLabel,fontSize=12.sp)}
        TextButton(dismiss,Modifier.fillMaxWidth().height(48.dp)){Text(UiCopy.text("Cancel"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    }){content()}
}
