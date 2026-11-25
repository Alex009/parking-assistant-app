package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*

/** Choose shorter wording at the current font scale; never shrink the user's font. */
@Composable fun ActionLabel(text: String, compact: String = text, modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp, fontWeight: FontWeight = FontWeight.Bold) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(fontSize=fontSize, lineHeight=fontSize*1.25f, fontWeight=fontWeight)
    val density = LocalDensity.current
    BoxWithConstraints(modifier, propagateMinConstraints=false) {
        val available = with(density) { maxWidth.roundToPx() }
        val width = measurer.measure(AnnotatedString(text),style,softWrap=false).size.width
        Text(if(width<=available) text else compact,style=style,maxLines=1,softWrap=false)
    }
}
