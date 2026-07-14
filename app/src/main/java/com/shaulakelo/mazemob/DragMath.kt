package com.shaulakelo.mazemob

import androidx.compose.ui.geometry.Offset

/**
 * Projects the finger onto the maze "rails" — the centre-to-centre segments from
 * the current cell to its OPEN neighbours — so the player dot glides continuously
 * under the finger instead of snapping to discrete cell centres.
 *
 * For each segment `center → neighbour` it takes the clamped (0..1) projection of
 * [finger], then returns whichever projected point (including [center] itself) is
 * nearest the finger. Consequences:
 *  - the dot rides along the open corridor beneath the finger (smooth motion),
 *  - toward a wall there is no open neighbour, so the nearest point is [center] and
 *    the dot rests cleanly at the wall,
 *  - at a junction it picks the corridor the finger is actually over.
 *
 * Works purely in screen space, so both the orthogonal and polar renderers share it.
 */
fun railProject(center: Offset, neighborCenters: List<Offset>, finger: Offset): Offset {
    var best = center
    var bestDist = distanceSquared(finger, center)
    for (n in neighborCenters) {
        val segX = n.x - center.x
        val segY = n.y - center.y
        val len2 = segX * segX + segY * segY
        if (len2 <= 0f) continue
        val t = (((finger.x - center.x) * segX + (finger.y - center.y) * segY) / len2)
            .coerceIn(0f, 1f)
        val point = Offset(center.x + t * segX, center.y + t * segY)
        val d = distanceSquared(finger, point)
        if (d < bestDist) {
            bestDist = d
            best = point
        }
    }
    return best
}

private fun distanceSquared(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return dx * dx + dy * dy
}
