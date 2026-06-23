package com.shaulakelo.mazemob.data

data class MazeCell(
    val row: Int,
    val col: Int,
    var wallTop: Boolean = true,
    var wallBottom: Boolean = true,
    var wallLeft: Boolean = true,
    var wallRight: Boolean = true,
    var visited: Boolean = false    //used only during generation
) {
    /** True if the cell is a dead end (only one open side). */
    fun isDeadEnd(): Boolean {
        val open = listOf(!wallTop, !wallBottom, !wallLeft, !wallRight).count{ it }
        return open == 1
    }

    /** True if the cell is a junction (three or more open sides). */
    fun isJunction(): Boolean {
        val open = listOf(!wallTop, !wallBottom, !wallLeft, !wallRight).count{ it }
        return open >= 3
    }

    /** True if the cell is a corner (exactly two open sides that are NOT opposite). */
    fun isCorner(): Boolean {
        val open = listOf(!wallTop, !wallBottom, !wallLeft, !wallRight).count{ it }
        if (open != 2) return false
        val topOpen = !wallTop
        val bottomOpen = !wallBottom
        val leftOpen = !wallLeft
        val rightOpen =!wallRight
        return !((topOpen && bottomOpen) || (leftOpen && rightOpen))
    }

    /** A waypoint is a junction, corner, or dead end — any cell where the path turns or branches. */
    fun isWayPoint(): Boolean = isDeadEnd() || isCorner() || isJunction()
}
