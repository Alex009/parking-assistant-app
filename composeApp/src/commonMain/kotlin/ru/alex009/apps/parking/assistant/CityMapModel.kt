package ru.alex009.apps.parking.assistant

import kotlin.math.*

const val CITY_WIDTH = 360f
const val CITY_HEIGHT = 1140f

enum class CityTheme(val en: String, val ru: String) {
    OLD_TOWN("The old town", "Старый город"),
    RIVERSIDE("Along the river", "Вдоль реки"),
    GARDENS("Garden streets", "Зелёные пригороды"),
    MARKET("The market quarter", "Торговый квартал"),
    HARBOR("The harbor", "У морского порта"),
    NIGHT("City lights", "Огни большого города"),
    CAMPUS("The campus", "Университетский район"),
    ALPINE("Mountain town", "Горный городок"),
    WORKSHOPS("The workshop district", "Район мастерских"),
    AUTUMN("Autumn boulevards", "Осенние бульвары");
    fun title(copy: Copy) = copy.t(en, ru)
}
fun cityTheme(chapter: Int) = CityTheme.entries[(chapter + chapter / CityTheme.entries.size * 3) % CityTheme.entries.size]

data class CityPoint(val x: Float, val y: Float)
data class CityRect(val x: Float, val y: Float, val width: Float, val height: Float) {
    val center get() = CityPoint(x + width / 2, y + height / 2)
    fun intersects(other: CityRect, padding: Float = 0f) = x < other.x + other.width + padding &&
        x + width + padding > other.x && y < other.y + other.height + padding && y + height + padding > other.y
}
data class CityStop(val slot: Int, val road: CityPoint, val parking: CityPoint)
data class CityBuilding(val bounds: CityRect, val elevation: Float, val kind: Int, val tone: Int) {
    val visualBounds get() = CityRect(bounds.x, bounds.y - elevation, bounds.width + 5f, bounds.height + elevation + 5f)
}
data class CityTree(val point: CityPoint, val radius: Float, val kind: Int, val tone: Int)
data class CityLandmark(val bounds: CityRect, val kind: Int)
data class CityDistrict(val chapter: Int, val theme: CityTheme, val stops: List<CityStop>,
    val buildings: List<CityBuilding>, val trees: List<CityTree>, val landmarks: List<CityLandmark>,
    val crossStreets: List<Float>, val waterPhase: Float, val streetCars: List<CityPoint>) {
    val roadPoints: List<CityPoint> = listOf(CityPoint(180f, 0f)) + stops.map { it.road } + CityPoint(180f, CITY_HEIGHT)
    fun roadPosition(progress: Float): CityPoint {
        val p = roadPoints; val value = progress.coerceIn(0f, p.lastIndex.toFloat())
        val segment = floor(value).toInt().coerceAtMost(p.lastIndex - 1)
        return cityCurve(p[segment], p[segment + 1], value - segment)
    }
}
fun cityCurve(a: CityPoint, b: CityPoint, t: Float): CityPoint {
    val u = 1f - t; val mid = (a.y + b.y) / 2
    return CityPoint(u*u*u*a.x + 3*u*u*t*a.x + 3*u*t*t*b.x + t*t*t*b.x,
        u*u*u*a.y + 3*u*u*t*mid + 3*u*t*t*mid + t*t*t*b.y)
}
private class CityRandom(seed: Int) {
    private var state = seed.toUInt() xor 0x85ebca6bu
    fun unit(): Float { state = state xor (state shl 13); state = state xor (state shr 17); state = state xor (state shl 5)
        return (state and 0xffffffu).toFloat() / 16777216f }
    fun between(a: Float, b: Float) = a + (b-a)*unit()
    fun pick(size: Int) = (unit()*size).toInt().coerceAtMost(size-1)
}

/** Visual generation has its own seed/namespace: scenery never changes parking tasks or saved scores. */
fun generateCityDistrict(chapter: Int): CityDistrict {
    require(chapter >= 0)
    val random = CityRandom(chapter * 747796405 + 289133645)
    val theme = cityTheme(chapter)
    val waterside = theme == CityTheme.RIVERSIDE || theme == CityTheme.HARBOR
    val phase = random.between(-.5f, .5f)
    val amplitude = random.between(57f, if (waterside) 66f else 79f)
    val baseline = if (waterside) 215f else 180f
    val stops = (0 until CHAPTER_SIZE).map { slot ->
        val x = (baseline + sin(slot * 1.04f + phase) * amplitude).coerceIn(89f, 279f)
        val road = CityPoint(x, 100f + slot * 94f)
        val side = if (waterside || x >= 180f) 1 else -1
        CityStop(slot, road, CityPoint((x + side * 56).coerceIn(52f, 308f), road.y))
    }
    val cross = listOf(242f + random.between(-10f,10f), 524f + random.between(-10f,10f), 806f + random.between(-10f,10f))
    val road = listOf(CityPoint(180f,0f)) + stops.map { it.road } + CityPoint(180f,CITY_HEIGHT)
    val samples = road.zipWithNext().flatMap { (a,b) -> (0..24).map { cityCurve(a,b,it/24f) } }
    fun onLand(rect: CityRect): Boolean {
        val edge = when(theme) { CityTheme.RIVERSIDE -> 89f; CityTheme.HARBOR -> 108f; CityTheme.WORKSHOPS -> 51f; else -> 9f }
        return rect.x >= edge && rect.x + rect.width <= 351 && rect.y >= 20 && rect.y + rect.height <= 1033
    }
    fun clearRoad(rect: CityRect, margin: Float = 24f): Boolean {
        if (cross.any { it >= rect.y - 14 && it <= rect.y + rect.height + 14 }) return false
        if (samples.any { it.x in rect.x-margin..rect.x+rect.width+margin && it.y in rect.y-margin..rect.y+rect.height+margin }) return false
        if (stops.any { abs(it.parking.x-rect.center.x) < rect.width/2+34 && abs(it.parking.y-rect.center.y) < rect.height/2+34 }) return false
        return true
    }
    val landmarks = mutableListOf<CityLandmark>()
    repeat(160) {
        if (landmarks.size < 2) {
            val r = CityRect(random.between(12f, 291f), random.between(28f, 966f), 54f, 48f)
            if (onLand(r) && clearRoad(r, 19f) && landmarks.none { it.bounds.intersects(r, 8f) }) landmarks += CityLandmark(r, random.pick(4))
        }
    }
    val buildings = mutableListOf<CityBuilding>()
    repeat(650) {
        if (buildings.size < if (theme == CityTheme.GARDENS) 27 else 39) {
            val width = random.between(if (theme == CityTheme.WORKSHOPS) 27f else 19f, 39f)
            val depth = random.between(16f, 29f)
            val elevation = random.between(if (theme == CityTheme.NIGHT) 12f else 5f, if (theme == CityTheme.NIGHT) 30f else 16f)
            val b = CityBuilding(CityRect(random.between(10f, 340f-width), random.between(30f+elevation, 1020f-depth), width, depth), elevation, random.pick(4), random.pick(5))
            if (onLand(b.visualBounds) && clearRoad(b.visualBounds) && buildings.none { it.visualBounds.intersects(b.visualBounds, 4f) } && landmarks.none { it.bounds.intersects(b.visualBounds, 5f) }) buildings += b
        }
    }
    val trees = mutableListOf<CityTree>()
    repeat(500) {
        val radius = random.between(4f,8f)
        val p = CityPoint(random.between(12f,348f), random.between(24f,1031f))
        val box = CityRect(p.x-radius, p.y-radius, radius*2, radius*2)
        if (trees.size < if (theme == CityTheme.GARDENS || theme == CityTheme.AUTUMN) 70 else 42) {
            if(onLand(box) && clearRoad(box,22f) && buildings.none { it.visualBounds.intersects(box,2f) } && landmarks.none { it.bounds.intersects(box,2f) } && trees.none { hypot(it.point.x-p.x,it.point.y-p.y)<radius+it.radius }) {
                trees += CityTree(p,radius,if(theme == CityTheme.ALPINE) 1 else random.pick(3),random.pick(5))
            }
        }
    }
    val cars = mutableListOf<CityPoint>()
    repeat(100) {
        val y = cross[random.pick(cross.size)]
        val point = CityPoint(random.between(if(theme == CityTheme.HARBOR) 110f else 15f,345f), y + if(it%2==0) -4f else 4f)
        val junction = samples.minBy { abs(it.y-y) }
        if(cars.size < 12 && abs(point.x-junction.x)>40 && cars.none { abs(it.y-point.y)<12 && abs(it.x-point.x)<23 }) cars += point
    }
    return CityDistrict(chapter,theme,stops,buildings.sortedBy {it.bounds.y+it.bounds.height},trees,landmarks,cross,phase,cars)
}
