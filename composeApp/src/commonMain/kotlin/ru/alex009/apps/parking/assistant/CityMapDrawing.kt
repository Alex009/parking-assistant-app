package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*

private fun c(value: Long) = Color(value)
private data class CityPalette(val ground: Color, val lawn: Color, val pavement: Color, val road: Color,
    val roofs: List<Color>, val wall: Color, val leaf: List<Color>, val water: Color, val night: Boolean = false)
private fun palette(theme: CityTheme): CityPalette {
    val warm = listOf(c(0xFFD97B5F),c(0xFFE5A56C),c(0xFFBC6554),c(0xFFDBBD83),c(0xFFAB7A66))
    val green = listOf(c(0xFF569D73),c(0xFF75B47D),c(0xFF3E8269),c(0xFF93C58E),c(0xFF609C7E))
    val base = CityPalette(c(0xFFE6E3CE),c(0xFFCBD9B4),c(0xFFF7EDD6),c(0xFF7D8C90),warm,c(0xFFBBA98C),green,c(0xFF80C5CC))
    return when(theme) {
        CityTheme.OLD_TOWN -> base
        CityTheme.RIVERSIDE -> base.copy(ground=c(0xFFDCE8D6), roofs=listOf(c(0xFF7198B1),c(0xFF98B8C1),c(0xFFD9A981),c(0xFF71988B),c(0xFFF0CCA0)))
        CityTheme.GARDENS -> base.copy(ground=c(0xFFD2E4BB),lawn=c(0xFFBED7A1),roofs=listOf(c(0xFFCC8B71),c(0xFF719D89),c(0xFFE1B476),c(0xFF8CAAA0),c(0xFFC79C8B)))
        CityTheme.MARKET -> base.copy(ground=c(0xFFF1DDB6),lawn=c(0xFFE1CEA1),roofs=warm.map { it.copy(alpha=.95f) })
        CityTheme.HARBOR -> base.copy(ground=c(0xFFE8D8B9),lawn=c(0xFFD3C8A7),roofs=listOf(c(0xFF6E99AB),c(0xFFDB8C73),c(0xFF9BADAA),c(0xFFE2B270),c(0xFF6D8C9C)),water=c(0xFF63B3BD))
        CityTheme.NIGHT -> base.copy(ground=c(0xFF253448),lawn=c(0xFF2E4355),pavement=c(0xFF46576E),road=c(0xFF192637),roofs=listOf(c(0xFF58618C),c(0xFF425D7D),c(0xFF795C86),c(0xFF3B7281),c(0xFF566D9B)),wall=c(0xFF354158),leaf=listOf(c(0xFF3D6871),c(0xFF476B75),c(0xFF3F586D),c(0xFF5B707D),c(0xFF41655E)),night=true)
        CityTheme.CAMPUS -> base.copy(ground=c(0xFFD7E4D3),lawn=c(0xFFBED4B8),roofs=listOf(c(0xFF7895A7),c(0xFF9AB1B7),c(0xFFCCC1A6),c(0xFF87A4A0),c(0xFFADBDB1)))
        CityTheme.ALPINE -> base.copy(ground=c(0xFFE6EFF0),lawn=c(0xFFD1E1E0),pavement=c(0xFFF7FAF6),roofs=listOf(c(0xFF839DA1),c(0xFFA38D80),c(0xFF91A7B0),c(0xFFB89C83),c(0xFF77949B)),leaf=listOf(c(0xFF47867E),c(0xFF518E80),c(0xFF377268),c(0xFF599084),c(0xFF366F72)))
        CityTheme.WORKSHOPS -> base.copy(ground=c(0xFFD9D8CA),lawn=c(0xFFBFC5B3),roofs=listOf(c(0xFF91A2A3),c(0xFFC17F5E),c(0xFFB4B5A1),c(0xFF819497),c(0xFFCFAC6D)))
        CityTheme.AUTUMN -> base.copy(ground=c(0xFFE9DBBA),lawn=c(0xFFDDC997),leaf=listOf(c(0xFFD8934E),c(0xFFE6B657),c(0xFFC86E4A),c(0xFFA78D57),c(0xFFDD9F62)))
    }
}

internal fun Modifier.cachedCityLayer(): Modifier = graphicsLayer {
    // Bound the cache area on large screens. Oversized maps keep vector
    // rendering rather than requesting textures beyond older GPUs' limits.
    compositingStrategy = if (size.width <= 4096f && size.height <= 4096f && size.width * size.height <= 2_097_152f)
        CompositingStrategy.Offscreen else CompositingStrategy.Auto
}

/** Same seeded illustration is used at full size and in the user's city atlas. */
@Composable fun CityScenery(district: CityDistrict, modifier: Modifier = Modifier, scores: List<Int> = emptyList(), carProgress: () -> Float? = { null }) {
    val scenery = remember(district, scores) {
        // Retain the vector commands and let the renderer cache this static layer.
        // Replaying all paths still overloads older GPUs even without recomposition.
        // Size/district/score changes redraw the vectors at the current resolution.
        Modifier.cachedCityLayer().drawBehind {
            val factor = size.width / CITY_WIDTH
            clipRect { scale(factor, factor, Offset.Zero) { drawCity(district, scores) } }
        }
    }
    Box(modifier) {
        Spacer(Modifier.matchParentSize().then(scenery))
        Canvas(Modifier.matchParentSize()) {
            // Read animation state only in drawing, independently of the city and
            // the accessible stop buttons.
            carProgress()?.let { value ->
                val factor = size.width / CITY_WIDTH
                clipRect { scale(factor, factor, Offset.Zero) { drawJourneyCar(district, value) } }
            }
        }
    }
}
private fun CityPoint.offset() = Offset(x,y)
private fun DrawScope.rect(color: Color, x: Float, y: Float, w: Float, h: Float, radius: Float = 0f) {
    drawRoundRect(color,Offset(x,y),Size(w,h),CornerRadius(radius))
}
private fun DrawScope.polygon(color: Color, a: Offset, b: Offset, c: Offset, d: Offset? = null, e: Offset? = null, f: Offset? = null) { val p=listOfNotNull(a,b,c,d,e,f); drawPath(Path().apply { moveTo(p[0].x,p[0].y); p.drop(1).forEach { lineTo(it.x,it.y) }; close() },color) }
private fun roadPath(points: List<CityPoint>) = Path().apply {
    moveTo(points[0].x,points[0].y)
    points.zipWithNext().forEach { (a,b) -> val mid=(a.y+b.y)/2; cubicTo(a.x,mid,b.x,mid,b.x,b.y) }
}
private fun DrawScope.drawCity(d: CityDistrict, scores: List<Int>) {
    val p=palette(d.theme)
    rect(p.ground,0f,0f,CITY_WIDTH,CITY_HEIGHT)
    // Pocket gardens and paving give even quiet parts of town a sense of scale.
    for (row in 0..18) for (col in 0..6) {
        val x=col*57f+((row+d.chapter)%3)*5f-15; val y=row*61f+9
        rect(p.lawn.copy(alpha=.42f),x,y,43f,43f,10f)
        if(d.theme==CityTheme.MARKET) for(i in 0..3) drawLine(p.pavement.copy(alpha=.3f),Offset(x+i*10,y),Offset(x+i*10,y+42),.6f)
    }
    if(d.theme==CityTheme.RIVERSIDE || d.theme==CityTheme.HARBOR) {
        val river=Path().apply { moveTo(0f,0f); lineTo(68f,0f)
            for(y in 0..CITY_HEIGHT.toInt() step 10) lineTo(68f+sin(y/113f+d.waterPhase)*13f,y.toFloat())
            lineTo(0f,CITY_HEIGHT); close() }
        drawPath(river,p.pavement,style=Stroke(13f)); drawPath(river,p.water)
        for(i in 0..40) { val y=i*27f+12; drawLine(Color.White.copy(alpha=.25f),Offset(12f+(i%3)*7,y),Offset(30f+(i%3)*7,y),1.2f,StrokeCap.Round) }
        if(d.theme==CityTheme.HARBOR) for(i in 0..5) {
            val y=i*160f+85; rect(c(0xFFBAA07B),22f,y,80f,9f,2f)
            for(j in 0..5) drawLine(c(0xFF8E785D),Offset(26f+j*13,y),Offset(26f+j*13,y+9),.7f)
            boat(34f,y+29,p); boat(63f,y+32,p)
        } else for(i in 0..4) boat(28f+(i%2)*15,145f+i*185,p)
    }
    if(d.theme==CityTheme.WORKSHOPS) {
        for(x in listOf(20f,33f)) drawLine(c(0xFF87938D),Offset(x,0f),Offset(x,CITY_HEIGHT),2f)
        for(y in 0..CITY_HEIGHT.toInt() step 13) drawLine(c(0xFFA59984),Offset(15f,y.toFloat()),Offset(38f,y.toFloat()),3f)
        for(i in 0..4) rect(p.roofs[i],20f,90f+i*180,13f,46f,2f)
    }
    d.crossStreets.forEach { y ->
        val start=if(d.theme==CityTheme.HARBOR) 91f else 0f
        drawLine(p.pavement,Offset(start,y),Offset(360f,y),29f)
        drawLine(p.road,Offset(start,y),Offset(360f,y),19f)
        drawLine(Color.White.copy(alpha=.4f),Offset(start,y),Offset(360f,y),.8f,pathEffect=PathEffect.dashPathEffect(floatArrayOf(8f,9f)))
    }
    val path=roadPath(d.roadPoints)
    drawPath(path,Color.Black.copy(alpha=.06f),style=Stroke(51f,cap=StrokeCap.Round))
    drawPath(path,p.pavement,style=Stroke(47f,cap=StrokeCap.Round))
    drawPath(path,p.road,style=Stroke(34f,cap=StrokeCap.Round))
    drawPath(path,Color.White.copy(alpha=if(p.night) .35f else .5f),style=Stroke(1.2f,pathEffect=PathEffect.dashPathEffect(floatArrayOf(7f,9f))))
    d.stops.forEach { stop ->
        val a=stop.road.offset(); val b=stop.parking.offset()
        drawLine(p.pavement,a,b,27f,StrokeCap.Round); drawLine(p.road,a,b,20f,StrokeCap.Round)
        rect(Color.White.copy(alpha=.7f),b.x-14,b.y-12,28f,24f,4f)
        rect(p.road,b.x-12,b.y-10,24f,20f,3f)
    }
    // A separate lane shows the journey already travelled, including revisits.
    val completed=(0 until 10).takeWhile { scores.getOrElse(it){0}>0 }.size
    if(completed>0) {
        val travelled=roadPath(d.roadPoints.take(completed+1))
        drawPath(travelled,if(p.night) BrightMint else c(0xFFB3E5C5),style=Stroke(7f,cap=StrokeCap.Round))
    }
    d.crossStreets.forEach { y ->
        val intersection=(0..110).map { d.roadPosition(it/10f) }.minBy { abs(it.y-y) }
        for(i in -2..2) rect(Color.White.copy(alpha=.65f),intersection.x-12+i*5,y-25,3f,8f,1f)
        for(side in listOf(-1,1)) {
            val x=intersection.x+side*26
            drawCircle(if(p.night) c(0xFFFFDD8E).copy(alpha=.12f) else Color.Transparent,11f,Offset(x,y+21))
            rect(p.wall,x-1,y+12,2f,10f); drawCircle(c(0xFFFFE1A0),2.3f,Offset(x,y+12))
        }
    }
    d.landmarks.forEach { landmark(it,d.theme,p) }
    d.buildings.forEach { building(it,d.theme,p) }
    d.trees.forEach { tree(it,p) }
    d.streetCars.forEachIndexed { index,point ->
        car(point.offset(), if(index%3==0) c(0xFFE7B565) else if(index%3==1) c(0xFFF3EEDC) else c(0xFF7FAEB3), 90f, .46f)
    }
}
private fun DrawScope.drawJourneyCar(d: CityDistrict, progress: Float) {
    val position=d.roadPosition(progress)
    val before=d.roadPosition(progress-.02f); val after=d.roadPosition(progress+.02f)
    val angle=atan2(after.x-before.x,after.y-before.y)*180f/PI.toFloat()
    drawCircle(BrightMint.copy(alpha=.18f),25f,position.offset())
    car(position.offset(),BrightMint,-angle,1f)
}
private fun DrawScope.boat(x: Float,y: Float,p:CityPalette) {
    drawOval(Color.Black.copy(alpha=.08f),Offset(x-5,y-10),Size(14f,25f))
    polygon(c(0xFFFFF3D7),Offset(x,y-12),Offset(x+6,y-4),Offset(x+5,y+11),Offset(x-5,y+11),Offset(x-6,y-4))
    rect(p.roofs[0],x-3,y-3,6f,9f,1f)
}
private fun DrawScope.building(b:CityBuilding,theme:CityTheme,p:CityPalette) {
    val r=b.bounds; val x=r.x; val y=r.y; val w=r.width; val h=r.height; val e=b.elevation; val roof=p.roofs[b.tone]
    rect(Color.Black.copy(alpha=.11f),x+4,y+3,w+3,h+3,3f)
    rect(p.wall,x,y-e,w,h+e,2f)
    polygon(p.wall.copy(alpha=.85f),Offset(x+w,y-e),Offset(x+w+4,y-e+4),Offset(x+w+4,y+h),Offset(x+w,y+h))
    rect(roof,x,y-e,w,h,2f)
    drawLine(Color.White.copy(alpha=.25f),Offset(x+2,y-e+2),Offset(x+w-2,y-e+2),1.5f)
    if(theme==CityTheme.ALPINE) {
        rect(c(0xFFF4F7EF),x+2,y-e+2,w-4,h*.65f,2f)
        drawLine(roof,Offset(x+w/2,y-e+2),Offset(x+w/2,y-e+h-2),1f)
    } else if(theme==CityTheme.WORKSHOPS || b.kind==1) {
        for(i in 1..3) rect(roof.copy(red=(roof.red*.75f)),x+4,y-e+i*h/4,w-8,1.5f)
        rect(c(0xFFBAD6D5),x+w*.35f,y-e+h*.25f,w*.28f,h*.4f,1f)
    } else {
        rect(roof.copy(red=(roof.red*.7f)),x+4,y-e+4,w*.32f,h*.45f,1f)
        rect(if(p.night) c(0xFFFFD880) else c(0xFFD5DFDA),x+w-9,y-e+5,5f,7f,1f)
    }
    val window=if(p.night) c(0xFFFFDC91) else c(0xFFEEE6C9)
    val columns=(w/8).toInt()
    for(i in 0 until columns) rect(window,x+4+i*8,y+h-e+3,3f,max(2f,e-6),.5f)
    if(theme==CityTheme.MARKET || (theme==CityTheme.OLD_TOWN && b.kind==2)) {
        for(i in 0 until columns) rect(if(i%2==0)c(0xFFF9EED6) else c(0xFFD56859),x+2+i*(w-4)/columns,y+h-3,(w-4)/columns,7f,1f)
    }
    if(p.night) drawLine(if(b.kind%2==0) c(0xFFBC8DEB) else BrightMint,Offset(x+2,y-e+h),Offset(x+w-2,y-e+h),1.3f)
}
private fun DrawScope.tree(t:CityTree,p:CityPalette) {
    val a=t.point; val r=t.radius; val leaf=p.leaf[t.tone]
    drawOval(Color.Black.copy(alpha=.08f),Offset(a.x-r+3,a.y-r+5),Size(r*2,r*1.6f))
    drawLine(c(0xFF917D5F),Offset(a.x,a.y),Offset(a.x,a.y+r),2f)
    if(t.kind==1) {
        polygon(leaf,Offset(a.x,a.y-r*1.5f),Offset(a.x+r,a.y+r*.4f),Offset(a.x-r,a.y+r*.4f))
        polygon(leaf.copy(alpha=.8f),Offset(a.x,a.y-r*.8f),Offset(a.x+r*.9f,a.y+r),Offset(a.x-r*.9f,a.y+r))
    } else {
        drawCircle(leaf,r,a.offset()); drawCircle(Color.White.copy(alpha=.13f),r*.57f,Offset(a.x-r*.23f,a.y-r*.3f))
        if(t.kind==2) drawCircle(leaf,r*.6f,Offset(a.x+r*.65f,a.y+r*.35f))
    }
}
private fun DrawScope.landmark(l:CityLandmark,theme:CityTheme,p:CityPalette) {
    val r=l.bounds; val x=r.x; val y=r.y
    rect(p.pavement,x,y,r.width,r.height,9f)
    when(theme) {
        CityTheme.CAMPUS -> { rect(c(0xFF77B7B0),x+5,y+5,44f,38f,2f)
            drawRect(Color.White.copy(alpha=.8f),Offset(x+8,y+8),Size(38f,32f),style=Stroke(.8f))
            drawLine(Color.White,Offset(x+27,y+8),Offset(x+27,y+40),.8f); drawCircle(Color.White,7f,Offset(x+27,y+24),style=Stroke(.8f)) }
        CityTheme.MARKET -> for(i in 0..1) for(j in 0..1) { val at=Offset(x+15+i*24,y+13+j*22)
            drawCircle(c(0xFFBBA98C),10f,at+Offset(2f,3f)); drawCircle(if((i+j)%2==0)c(0xFFE6A55B) else c(0xFFD77868),10f,at)
            for(k in 0..3) drawLine(c(0xFFFFE9C3),at,at+Offset(cos(k*PI.toFloat()/2)*9,sin(k*PI.toFloat()/2)*9),1f) }
        CityTheme.HARBOR -> { drawCircle(c(0xFFCAC0A2),19f,Offset(x+27,y+26)); rect(c(0xFFF7F0DC),x+21,y+9,12f,27f,3f)
            rect(c(0xFFD47862),x+21,y+17,12f,6f); drawCircle(c(0xFFFFD886),8f,Offset(x+27,y+9)) }
        CityTheme.WORKSHOPS -> for(i in 0..2) { rect(p.roofs[i],x+5,y+4+i*14,44f,11f,1f)
            for(j in 0..7) drawLine(Color.Black.copy(alpha=.15f),Offset(x+9+j*5,y+5+i*14),Offset(x+9+j*5,y+13+i*14),.7f) }
        CityTheme.NIGHT -> { drawCircle(c(0xFF71658E),19f,r.center.offset()); drawCircle(c(0xFF9BCCE0),13f,r.center.offset())
            drawCircle(c(0xFFD6AAEE),18f,r.center.offset(),style=Stroke(2f)); drawCircle(Color.White,4f,r.center.offset()) }
        CityTheme.GARDENS,CityTheme.AUTUMN -> { rect(p.lawn,x+4,y+4,46f,40f,7f)
            for(i in 0..2) { rect(p.leaf[i],x+8,y+9+i*12,38f,6f,3f); for(j in 0..5) drawCircle(c(0xFFE5AB76),1.2f,Offset(x+12+j*6,y+12+i*12)) } }
        else -> { drawCircle(p.wall,19f,r.center.offset()); drawCircle(p.water,15f,r.center.offset()); drawCircle(c(0xFFE4F1DF),7f,r.center.offset())
            drawLine(Color.White.copy(alpha=.7f),r.center.offset()+Offset(0f,-5f),r.center.offset()+Offset(0f,5f),2f) }
    }
}
private fun DrawScope.car(at:Offset,color:Color,angle:Float,scale:Float) {
    translate(at.x,at.y) { rotate(angle,Offset.Zero) { scale(scale,scale,Offset.Zero) {
        rect(Color.Black.copy(alpha=.2f),-9f,-15f,20f,36f,6f)
        rect(c(0xFF223B46),-11f,-10f,3f,8f,1f); rect(c(0xFF223B46),8f,-10f,3f,8f,1f)
        rect(c(0xFF223B46),-11f,7f,3f,8f,1f); rect(c(0xFF223B46),8f,7f,3f,8f,1f)
        rect(color,-9f,-18f,18f,36f,5f); rect(c(0xFF2E5663),-6f,-5f,12f,10f,2f)
        rect(c(0xFF96C5C7),-6f,7f,12f,5f,1f); rect(Color.White.copy(alpha=.8f),-6f,14f,4f,2f,1f); rect(Color.White.copy(alpha=.8f),2f,14f,4f,2f,1f)
        drawLine(Color.White.copy(alpha=.6f),Offset(-6f,-14f),Offset(6f,-14f),1f)
    } } }
}
