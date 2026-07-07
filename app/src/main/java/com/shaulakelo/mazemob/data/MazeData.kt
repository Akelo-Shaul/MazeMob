package com.shaulakelo.mazemob.data

data class MazeData(
    val rows: Int,
    val cols: Int,
    val grid: Array<Array<MazeCell>>,
    val startRow: Int = 0,
    val startCol: Int = 0,
    val endRow: Int = rows - 1,
    val endCol: Int = cols - 1,
    /**
     * Per-cell activity mask.  true = this cell is part of the maze shape and
     * should be drawn / navigable.  false = outside the shape (blank space).
     * For the Square shape every entry is true.
     */
    val active: Array<BooleanArray> = Array(rows) { BooleanArray(cols) { true } },
    override val shape: MazeShape = MazeShape.Square
) : Maze {
    fun cellAt(row: Int, col: Int): MazeCell = grid[row][col]

    fun isValidCell(row: Int, col: Int): Boolean =
        row in 0 until rows && col in 0 until cols

    fun isActive(row: Int, col: Int): Boolean =
        isValidCell(row, col) && active[row][col]

    fun canMoveUp(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallTop

    fun canMoveDown(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallBottom

    fun canMoveLeft(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallLeft

    fun canMoveRight(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallRight

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MazeData) return false
        return rows == other.rows && cols == other.cols &&
                grid.contentDeepEquals(other.grid) &&
                active.contentDeepEquals(other.active)
    }

    override fun hashCode(): Int =
        31 * grid.contentDeepHashCode() + active.contentDeepHashCode()
}