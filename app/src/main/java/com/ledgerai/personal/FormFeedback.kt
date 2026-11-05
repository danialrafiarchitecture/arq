package com.ledgerai.personal

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow

/** Shared review surfaces display native validation at the point of confirmation. */
data class FormFeedback(val error:StateFlow<String?>,val clear:()->Unit)
val LocalFormFeedback=staticCompositionLocalOf<FormFeedback?> {null}
