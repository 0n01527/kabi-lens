package com.signswipe.app.ui.map

import com.signswipe.core.domain.model.GeoPoint

/**
 * v1.11 FR-192: hand-simplified outlines for a cartoon map (about 40 points for the mainland).
 * Not for navigation — just recognisable shapes, drawn thick like a webtoon panel.
 */
internal object KoreaShapes {
    private fun pts(vararg lonLat: Double) = lonLat.toList().chunked(2).map { (lon, lat) -> GeoPoint(lat, lon) }

    /** South Korea mainland, clockwise from the west end of the DMZ. */
    val MAINLAND = pts(
        126.12, 37.74, 126.68, 37.95, 127.10, 38.30, 127.80, 38.33, 128.35, 38.62,
        128.47, 38.45, 128.66, 38.15, 128.95, 37.75, 129.20, 37.45, 129.35, 37.05,
        129.43, 36.60, 129.47, 36.10, 129.57, 36.02, 129.42, 35.75, 129.45, 35.45,
        129.25, 35.25, 129.05, 35.07, 128.75, 35.00, 128.45, 34.84, 128.05, 34.90,
        127.75, 34.74, 127.45, 34.62, 127.25, 34.45, 126.85, 34.44, 126.55, 34.30,
        126.35, 34.55, 126.30, 34.85, 126.40, 35.10, 126.50, 35.50, 126.65, 35.85,
        126.55, 36.10, 126.45, 36.50, 126.15, 36.75, 126.45, 36.95, 126.80, 36.97,
        126.65, 37.20, 126.55, 37.45, 126.40, 37.60,
    )

    val JEJU = pts(
        126.16, 33.30, 126.25, 33.22, 126.45, 33.20, 126.70, 33.25, 126.90, 33.33,
        126.95, 33.45, 126.80, 33.55, 126.55, 33.53, 126.30, 33.47, 126.17, 33.38,
    )

    val UDO = pts(126.93, 33.49, 126.97, 33.49, 126.97, 33.53, 126.93, 33.53)

    /** Busan zoom box: land in the north-west, sea to the south and east. */
    val BUSAN_LAND = pts(
        128.94, 35.23, 129.24, 35.23, 129.24, 35.19, 129.20, 35.17, 129.16, 35.150,
        129.12, 35.10, 129.08, 35.07, 129.05, 35.09, 129.02, 35.08, 128.98, 35.06,
        128.94, 35.07,
    )

    /** The Han river through Seoul, west to east. */
    val HAN_RIVER = pts(
        126.89, 37.565, 126.93, 37.545, 126.96, 37.530, 126.99, 37.515, 127.02, 37.522,
        127.05, 37.530, 127.08, 37.535,
    )
}
