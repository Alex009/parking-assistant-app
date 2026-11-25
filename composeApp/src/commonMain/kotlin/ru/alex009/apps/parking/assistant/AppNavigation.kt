package ru.alex009.apps.parking.assistant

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
    val names=listOf(copy.t("Learn","Уроки"),copy.t("My parking","Моя парковка"),copy.t("Progress","Прогресс"))
    val shortNames=listOf(names[0],copy.t("Parking","Парковка"),names[2])
    val icons=listOf(Icons.Default.Home,Icons.Default.Edit,Icons.Default.Star)
    val density=LocalDensity.current
    val measurer=rememberTextMeasurer()
    val style=MaterialTheme.typography.caption.copy(fontSize=12.sp,lineHeight=14.sp)
    Surface(color=Color.White,elevation=0.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val available=with(density) { maxWidth.roundToPx() }.toFloat()
            fun widths(labels:List<String>)=labels.map { measurer.measure(AnnotatedString(it),style,softWrap=false).size.width.toFloat() }
            val fullWidths=widths(names)
            val room=with(density) { 24.dp.toPx() }
            val labels=if(fullWidths.sum()+room<=available) names else shortNames
            val measured=if(labels==names) fullWidths else widths(labels)
            val space=(available-measured.sum()).coerceAtLeast(0f)/3
            val height=maxOf(64f,40f+16f*density.fontScale).dp
            Row(Modifier.fillMaxWidth().height(height).selectableGroup()) {
                ids.forEachIndexed { index,id ->
                    val tint=if(page==id) Mint else Muted
                    Column(Modifier.weight(measured[index]+space).fillMaxHeight()
                        .selectable(selected=page==id,role=Role.Tab,onClick={select(id)})
                        .semantics { contentDescription=names[index] }
                        .padding(vertical=6.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                        Icon(icons[index],null,Modifier.size(24.dp),tint=tint)
                        Spacer(Modifier.height(4.dp))
                        Text(labels[index],Modifier.testTag("nav-$id"),style=style,color=tint,maxLines=1,softWrap=false)
                    }
                }
            }
        }
    }
}
