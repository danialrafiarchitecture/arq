package com.ledgerai.personal

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Formatting changes display only, preserving editable raw digits and cursor position without forcing ,00. */
object RupiahVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (!Regex("-?\\d+(,\\d{0,2})?").matches(raw)) return TransformedText(text, OffsetMapping.Identity)
        val sign = if (raw.startsWith('-')) 1 else 0
        val integerEnd = raw.indexOf(',').takeIf { it >= 0 } ?: raw.length
        val result = StringBuilder()
        val positions = IntArray(raw.length + 1)
        raw.forEachIndexed { i, c ->
            if (i > sign && i < integerEnd && (integerEnd - i) % 3 == 0) result.append('.')
            positions[i] = result.length
            result.append(c)
        }
        positions[raw.length] = result.length
        val formatted = result.toString()
        return TransformedText(AnnotatedString(formatted), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = positions[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int): Int =
                positions.indexOfLast { it <= offset }.coerceIn(0, raw.length)
        })
    }
}
