package com.signswipe.core.domain.stats

import com.signswipe.core.domain.model.Course
import com.signswipe.core.domain.model.CourseKind
import com.signswipe.core.domain.model.GeoPoint
import kotlin.math.cos

/** Where a pin is drawn: the whole country, or the Seoul / Busan zoom boxes (their spots are a few km apart). */
enum class MapArea(val south: Double, val north: Double, val west: Double, val east: Double) {
    KOREA(32.9, 38.75, 125.85, 129.8),
    SEOUL(37.485, 37.605, 126.89, 127.08),
    BUSAN(35.04, 35.23, 128.94, 129.24),
    ;

    /** Height / width of the area on screen, with longitude shrunk by cos(latitude) so shapes aren't stretched. */
    val aspect: Float get() = ((north - south) / ((east - west) * cos(Math.toRadians((north + south) / 2)))).toFloat()

    operator fun contains(p: GeoPoint) = p.lat in south..north && p.lon in west..east

    /** 0..1 from the left / top. */
    fun project(p: GeoPoint): Pair<Float, Float> =
        ((p.lon - west) / (east - west)).toFloat().coerceIn(0f, 1f) to ((north - p.lat) / (north - south)).toFloat().coerceIn(0f, 1f)
}

/** A pin: x/y are 0..1 inside [area]; hot = in the top 3 of its own list. */
data class MapPin(val course: Course, val area: MapArea, val x: Float, val y: Float, val hot: Boolean)

/** v1.11 FR-192: lays the TOP 10 regions and spots out on a casual map. */
object CourseMap {
    const val HOT_RANK = 3

    fun layout(courses: List<Course>): List<MapPin> = courses.mapNotNull { c ->
        val p = c.pin ?: return@mapNotNull null
        val area = if (c.kind == CourseKind.SPOT) listOf(MapArea.SEOUL, MapArea.BUSAN).firstOrNull { p in it } ?: MapArea.KOREA else MapArea.KOREA
        val (x, y) = area.project(p)
        MapPin(c, area, x, y, c.rank in 1..HOT_RANK)
    }
}
