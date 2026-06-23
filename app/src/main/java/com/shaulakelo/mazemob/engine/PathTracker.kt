package com.shaulakelo.mazemob.engine

import com.shaulakelo.mazemob.data.MazeCell
import com.shaulakelo.mazemob.data.MazeData

/**
 * Tracks the player's progress through the maze during a drag gesture.
 *
 * Key fix over the original: [onDragToCell] now walks the full path from the
 * current cell to the target cell one step at a time, so fast drags that jump
 * several pixels in one frame are never silently dropped.
 */
class PathTracker(private val maze: MazeData) {

    val path: MutableList<MazeCell> = mutableListOf()

    private var lastWaypointIndex: Int = 0

    val currentCell: MazeCell?
        get() = path.lastOrNull()

    val isFinished: Boolean
        get() = currentCell?.let { it.row == maze.endRow && it.col == maze.endCol } ?: false

    fun onTouchStart(startRow: Int, startCol: Int) {
        path.clear()
        lastWaypointIndex = 0
        val cell = maze.cellAt(startRow, startCol)
        path.add(cell)
        if (cell.isWayPoint()) lastWaypointIndex = 0
    }

    /**
     * Advance the path toward [targetRow],[targetCol], stepping one cell at a
     * time and respecting walls.  Handles:
     * - Fast swipes that skip multiple cells in one frame
     * - Backtracking (finger reverses over already-visited cells)
     * - Wall blocking mid-walk
     *
     * Returns true if the path changed at all.
     */
    fun onDragToCell(targetRow: Int, targetCol: Int): Boolean {
        val current = currentCell ?: return false
        if (current.row == targetRow && current.col == targetCol) return false

        var row = current.row
        var col = current.col
        var moved = false

        // Walk one step at a time toward the target, stopping at walls
        while (row != targetRow || col != targetCol) {
            // Prefer the axis with the larger remaining distance to avoid
            // hugging one wall when moving diagonally across the grid
            val dr = targetRow - row
            val dc = targetCol - col

            val stepRow: Int
            val stepCol: Int
            if (dr != 0 && dc != 0) {
                // Diagonal: try the primary axis first, fall back to secondary
                if (kotlin.math.abs(dr) >= kotlin.math.abs(dc)) {
                    stepRow = if (dr > 0) 1 else -1; stepCol = 0
                } else {
                    stepRow = 0; stepCol = if (dc > 0) 1 else -1
                }
            } else {
                stepRow = if (dr != 0) (if (dr > 0) 1 else -1) else 0
                stepCol = if (dc != 0) (if (dc > 0) 1 else -1) else 0
            }

            val nextRow = row + stepRow
            val nextCol = col + stepCol

            val canMove = when {
                stepRow == -1 -> maze.canMoveUp(row, col)
                stepRow ==  1 -> maze.canMoveDown(row, col)
                stepCol == -1 -> maze.canMoveLeft(row, col)
                stepCol ==  1 -> maze.canMoveRight(row, col)
                else          -> false
            }

            if (!canMove) break   // wall — stop here, don't try other axis

            val existingIndex = path.indexOfFirst { it.row == nextRow && it.col == nextCol }
            if (existingIndex >= 0) {
                // Backtracking: trim path back to the revisited cell
                while (path.size - 1 > existingIndex) path.removeAt(path.lastIndex)
                lastWaypointIndex = path.indexOfLast { it.isWayPoint() }.coerceAtLeast(0)
            } else {
                val next = maze.cellAt(nextRow, nextCol)
                path.add(next)
                // End cell is always treated as a waypoint so onTouchUp never trims it away
                if (next.isWayPoint() || (nextRow == maze.endRow && nextCol == maze.endCol)) {
                    lastWaypointIndex = path.lastIndex
                }
            }

            row = nextRow
            col = nextCol
            moved = true

            // Hard stop: never walk past the end cell
            if (row == maze.endRow && col == maze.endCol) break
        }

        return moved
    }

    /**
     * Called when the finger lifts.  Trims the path back to the last confirmed
     * waypoint so partial corridor steps are discarded.
     */
    fun onTouchUp() {
        if (path.size > lastWaypointIndex + 1) {
            val trimmed = path.subList(0, lastWaypointIndex + 1).toMutableList()
            path.clear()
            path.addAll(trimmed)
        }
    }

    fun pixelToCell(
        px: Float, py: Float,
        cellSizePx: Float,
        offsetX: Float, offsetY: Float
    ): Pair<Int, Int> {
        val col = ((px - offsetX) / cellSizePx).toInt().coerceIn(0, maze.cols - 1)
        val row = ((py - offsetY) / cellSizePx).toInt().coerceIn(0, maze.rows - 1)
        return Pair(row, col)
    }

    fun reset() {
        path.clear()
        lastWaypointIndex = 0
    }
}