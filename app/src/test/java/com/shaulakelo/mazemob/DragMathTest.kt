package com.shaulakelo.mazemob

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class DragMathTest {

    private val center = Offset(0f, 0f)

    @Test fun clampsToNeighbourWhenFingerIsBeyondIt() {
        val r = railProject(center, listOf(Offset(10f, 0f)), Offset(20f, 0f))
        assertEquals(10f, r.x, 1e-3f)
        assertEquals(0f, r.y, 1e-3f)
    }

    @Test fun staysAtCentreTowardAWall() {
        // No open neighbour in the finger's direction → rest at the centre.
        val r = railProject(center, emptyList(), Offset(20f, 0f))
        assertEquals(0f, r.x, 1e-3f)
        assertEquals(0f, r.y, 1e-3f)
    }

    @Test fun projectsOntoRailRemovingPerpendicularDrift() {
        val r = railProject(center, listOf(Offset(10f, 0f)), Offset(5f, 3f))
        assertEquals(5f, r.x, 1e-3f)
        assertEquals(0f, r.y, 1e-3f)
    }

    @Test fun picksSegmentNearestFingerAtAJunction() {
        val r = railProject(
            center,
            listOf(Offset(10f, 0f), Offset(0f, 10f)),
            Offset(1f, 8f) // clearly heading down the vertical rail
        )
        assertEquals(0f, r.x, 1e-3f)
        assertEquals(8f, r.y, 1e-3f)
    }
}
