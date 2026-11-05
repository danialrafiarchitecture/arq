package com.ledgerai.personal

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import java.util.Locale

/** Notifications may start a process without an Activity or Compose locale initialization. */
fun Context.arqText(@StringRes id:Int,vararg args:Any):String {
    val language=getSharedPreferences("settings",0).getString("language","id")
    val locale=if(language=="en")Locale.ENGLISH else Locale("id","ID")
    val configured=createConfigurationContext(Configuration(resources.configuration).apply {setLocale(locale)})
    return configured.resources.getString(id,*args)
}
