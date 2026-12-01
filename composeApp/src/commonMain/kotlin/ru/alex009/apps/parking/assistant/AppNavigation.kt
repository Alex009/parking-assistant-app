package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*

@Composable fun AppNavigation(copy: Copy, page: String, select: (String) -> Unit) {
    val ids=listOf("learn","custom","progress")
    val names=listOf(copy.t(T.learn),copy.t(T.my_parking),copy.t(T.progress))
    val shortNames=listOf(names[0],copy.t(T.parking),names[2])
    val compactNames=listOf(copy.t(T.learn_short),shortNames[1],copy.t(T.progress_short))
    val icons=listOf(Icons.Default.Home,Icons.Default.Edit,Icons.Default.Star)
    val density=LocalDensity.current
    val measurer=rememberTextMeasurer()
    val style=MaterialTheme.typography.caption.copy(fontSize=12.sp,lineHeight=16.sp)
    Surface(color=Color.White,elevation=0.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val available=with(density) { maxWidth.roundToPx() }.toFloat()
            fun widths(labels:List<String>)=labels.map { measurer.measure(AnnotatedString(it),style,softWrap=false).size.width.toFloat() }
            val fullWidths=widths(names)
            val room=with(density) { 24.dp.toPx() }
            val labels=listOf(names,shortNames,compactNames).firstOrNull { widths(it).sum()+room<=available } ?: compactNames
            val measured=if(labels==names) fullWidths else widths(labels)
            val space=(available-measured.sum()).coerceAtLeast(0f)/3
            val labelHeight=labels.maxOf { measurer.measure(AnnotatedString(it),style,softWrap=false).size.height }
            // Fallback fonts (notably Arabic) can be taller than the requested line height.
            val height=maxOf(64.dp,40.dp+with(density) { labelHeight.toDp() })
            Row(Modifier.fillMaxWidth().height(height).selectableGroup()) {
                ids.forEachIndexed { index,id ->
                    val tint=if(page==id) Mint else Muted
                    Column(Modifier.weight(measured[index]+space).fillMaxHeight()
                        .testTag("tab-$id")
                        .selectable(selected=page==id,role=Role.Tab,onClick={select(id)})
                        .semantics { contentDescription=names[index] }
                        .padding(vertical=6.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                        Icon(icons[index],null,Modifier.size(24.dp),tint=tint)
                        Spacer(Modifier.height(4.dp))
                        Text(labels[index],Modifier.fillMaxWidth().testTag("nav-$id"),style=style,color=tint,maxLines=1,softWrap=false,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
}
