package com.shaulakelo.mazemob.data

data class MazeData(
    val rows: Int,
    val cols: Int,
    val grid: Array<Array<MazeCell>>,
    val startRow: Int = 0,
    val startCol: Int = 0,
    val endRow: Int = rows - 1,
    val endCol: Int = cols - 1,
) {
    fun cellAt(row: Int, col: Int): MazeCell = grid[row][col]

    fun isValidCell(row: Int, col: Int): Boolean =
        row in 0 until rows && col in 0 until cols

    /** Returns true if the player can walk from (row,col) to (row-1,col) — i.e. upward. */
    fun canMoveUp(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallTop

    fun canMoveDown(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallBottom

    fun canMoveLeft(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallLeft

    fun canMoveRight(row: Int, col: Int): Boolean =
        isValidCell(row, col) && !grid[row][col].wallRight

    // Auto-generated equals/hashCode for Array fields
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MazeData) return false
        return rows == other.rows && cols == other.cols && grid.contentDeepEquals(other.grid)
    }

    override fun hashCode(): Int = grid.contentDeepHashCode()
}
