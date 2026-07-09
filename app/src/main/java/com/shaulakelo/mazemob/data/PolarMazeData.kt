package com.shaulakelo.mazemob.data

/**
 * A generated concentric (theta) maze, ready to render and play.
 *
 * Geometry is expressed abstractly as rings × sectors; the renderer turns that
 * into circular arcs or polygon edges depending on [MazeShape.Concentric.ringSides].
 * Passages are stored per node as the set of open neighbour ids in [open], so
 * both the renderer (which walls to draw) and the tracker (which moves are legal)
 * read from the same source of truth.
 *
 * Node ids are dense (0 until nodeCount).  The centre cell is the goal; the
 * entrance sits on the outermost ring.
 */
data class PolarMazeData(
    val ringCount: Int,
    val cellsPerRing: IntArray,
    val ringOf: IntArray,          // per node id
    val sectorOf: IntArray,        // per node id
    val open: Array<IntArray>,     // per node id: open (passable) neighbour ids
    val nodeIdAt: Array<IntArray>, // [ring][sector] -> node id
    val startId: Int,
    val endId: Int,
    override val shape: MazeShape
) : Maze {

    val nodeCount: Int get() = ringOf.size

    /** Node id at a ring/sector, wrapping the sector; -1 if the ring is invalid. */
    fun idAt(ring: Int, sector: Int): Int {
        if (ring < 0 || ring >= ringCount) return -1
        val row = nodeIdAt[ring]
        if (row.isEmpty()) return -1
        val s = ((sector % row.size) + row.size) % row.size
        return row[s]
    }

    /** True if a passage connects nodes [a] and [b]. */
    fun isOpen(a: Int, b: Int): Boolean {
        if (a < 0 || b < 0) return false
        return open[a].contains(b)
    }

    /** Inward (toward centre) neighbour id of a cell, or -1 for the centre. */
    fun inwardId(ring: Int, sector: Int): Int {
        if (ring <= 0) return -1
        val inwardCount = cellsPerRing[ring - 1]
        val count = cellsPerRing[ring]
        val inwardSector = if (inwardCount == 1) 0 else sector / (count / inwardCount)
        return nodeIdAt[ring - 1][inwardSector]
    }

    /** Clockwise neighbour id within the same ring, or -1 for the single centre. */
    fun cwId(ring: Int, sector: Int): Int {
        val count = cellsPerRing[ring]
        if (count <= 1) return -1
        return nodeIdAt[ring][(sector + 1) % count]
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PolarMazeData) return false
        return ringCount == other.ringCount &&
                cellsPerRing.contentEquals(other.cellsPerRing) &&
                open.contentDeepEquals(other.open) &&
                startId == other.startId && endId == other.endId &&
                shape == other.shape
    }

    override fun hashCode(): Int {
        var result = ringCount
        result = 31 * result + cellsPerRing.contentHashCode()
        result = 31 * result + open.contentDeepHashCode()
        result = 31 * result + startId
        result = 31 * result + endId
        return result
    }
}
