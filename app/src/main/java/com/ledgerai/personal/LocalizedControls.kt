package com.ledgerai.personal

import android.content.res.Configuration
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration

/** Native date-picker copy follows the selected app language, independently of the phone locale. */
@Composable fun LocalizedControls(content:@Composable ()->Unit) {
    val context=LocalContext.current
    val current=LocalConfiguration.current
    val config=remember(current,UiCopy.language){Configuration(current).apply {setLocale(UiCopy.locale)}}
    val localized=remember(context,config){context.createConfigurationContext(config)}
    CompositionLocalProvider(LocalContext provides localized,LocalConfiguration provides config,content=content)
}
