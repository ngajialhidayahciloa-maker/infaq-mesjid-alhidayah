package com.example.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Displays a currency string without ever truncating digits with an ellipsis.
 * Scales font size down cleanly to fit on one line when space allows, and wraps
 * onto a second line if the amount or system font scale exceeds [minFontSize].
 */
@Composable
fun AutoFitCurrencyText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 10.5.sp,
    textAlign: TextAlign? = null,
    contentAlignment: Alignment = Alignment.CenterStart
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = contentAlignment
    ) {
        val maxWidthPx = constraints.maxWidth
        val resolvedStyle = remember(
            text,
            style,
            maxWidthPx,
            minFontSize,
            density.density,
            density.fontScale
        ) {
            if (maxWidthPx == Constraints.Infinity || maxWidthPx <= 0) {
                style
            } else {
                val baseSizeSp = if (style.fontSize != TextUnit.Unspecified) {
                    style.fontSize.value
                } else {
                    14f
                }
                val minSizeSp = minFontSize.value.coerceAtMost(baseSizeSp)
                var candidateSp = baseSizeSp
                while (candidateSp > minSizeSp) {
                    val measured = textMeasurer.measure(
                        text = AnnotatedString(text),
                        style = style.copy(
                            fontSize = candidateSp.sp,
                            lineHeight = (candidateSp * 1.25f).sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                    if (!measured.didOverflowWidth && measured.size.width <= maxWidthPx) {
                        break
                    }
                    candidateSp = (candidateSp - 0.5f).coerceAtLeast(minSizeSp)
                }
                style.copy(
                    fontSize = candidateSp.sp,
                    lineHeight = (candidateSp * 1.25f).sp
                )
            }
        }
        Text(
            text = text,
            style = resolvedStyle,
            color = color,
            textAlign = textAlign,
            maxLines = 2,
            softWrap = true
        )
    }
}
