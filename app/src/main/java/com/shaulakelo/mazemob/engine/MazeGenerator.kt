package com.shaulakelo.mazemob.engine

import com.shaulakelo.mazemob.data.MazeCell
import com.shaulakelo.mazemob.data.MazeData
import java.util.Random

object MazeGenerator {

    fun generate(
        rows: Int,
        cols: Int,
        seed: Long? = null,
        complexityFactor: Float = 0f
    ): MazeData {
        val rng = if (seed != null) Random(seed) else Random()

        // ── Start: random cell on bottom row, excluding corners ───────────────
        val startCol = 1 + rng.nextInt(cols - 2)
        val startRow = rows - 1

        // ── Build grid ────────────────────────────────────────────────────────
        val grid: Array<Array<MazeCell>> = Array(rows) { r ->
            Array(cols) { c -> MazeCell(r, c) }
        }

        // ── Phase 1: Hybrid DFS / Prim's carving ─────────────────────────────
        //
        // This is the core algorithm that determines maze complexity.
        //
        // The key insight: how you pick the NEXT cell to carve from determines
        // the entire character of the maze:
        //
        //   • Pure DFS (always pick the MOST RECENT frontier cell):
        //     Creates a single long winding river. Few decision points.
        //     Player can almost wall-follow without thinking.
        //
        //   • Pure Prim's (always pick a RANDOM frontier cell):
        //     Creates a bush — many short branches everywhere, dozens of
        //     decision points, long parallel dead ends that look like the
        //     solution. Players must genuinely navigate.
        //
        //   • Hybrid (blend via complexityFactor):
        //     Low factor → lean DFS (longer corridors, manageable)
        //     High factor → lean Prim's (maximum branches, very confusing)
        //
        // We maintain a "frontier" list of cells that are in the maze but
        // still have unvisited neighbours they can expand into.
        // At each step: with probability `complexityFactor` pick a RANDOM
        // frontier cell (Prim's), otherwise pick the LAST one (DFS).

        val visited = Array(rows) { BooleanArray(cols) { false } }
        visited[startRow][startCol] = true

        // Frontier: cells that are in-maze and still have unvisited neighbours
        val frontier = mutableListOf<Pair<Int, Int>>()
        frontier.add(Pair(startRow, startCol))

        while (frontier.isNotEmpty()) {
            // Pick cell: DFS (last = stack) vs Prim's (random) by complexityFactor
            val pickIdx = if (rng.nextFloat() > complexityFactor) {
                frontier.size - 1          // DFS: always extend the deepest path
            } else {
                rng.nextInt(frontier.size) // Prim's: pick any frontier cell
            }

            val (r, c) = frontier[pickIdx]
            val unvisited = getUnvisited(r, c, visited, rows, cols)

            if (unvisited.isEmpty()) {
                // This cell has no more unvisited neighbours — retire it
                frontier.removeAt(pickIdx)
                continue
            }

            // Pick a random unvisited neighbour and carve to it
            val (nr, nc) = unvisited[rng.nextInt(unvisited.size)]
            removeWall(grid[r][c], grid[nr][nc])
            visited[nr][nc] = true
            frontier.add(Pair(nr, nc))
        }

        // ── Phase 2: Pick end — BFS distance, top 35% most distant ───────────
        //
        // Candidates are all non-corner cells on top / left / right edges.
        // BFS from start gives actual maze-path distances. We pick randomly
        // from the top 35% most distant so the exit is never trivially close,
        // and varies across all three edges (not always the right side).
        val endCell = pickEngagingEnd(rows, cols, startRow, startCol, grid, rng)
        val endRow = endCell.first
        val endCol = endCell.second

        // Open the boundary wall at the exit cell
        openBoundaryWall(endRow, endCol, rows, cols, grid)

        return MazeData(
            rows     = rows,
            cols     = cols,
            grid     = grid,
            startRow = startRow,
            startCol = startCol,
            endRow   = endRow,
            endCol   = endCol
        )
    }

    // ── Unvisited neighbours of (r, c) ────────────────────────────────────────

    private fun getUnvisited(
        r: Int, c: Int,
        visited: Array<BooleanArray>,
        rows: Int, cols: Int
    ): List<Pair<Int, Int>> {
        val result = mutableListOf<Pair<Int, Int>>()
        if (r > 0        && !visited[r - 1][c]) result += Pair(r - 1, c)
        if (r < rows - 1 && !visited[r + 1][c]) result += Pair(r + 1, c)
        if (c > 0        && !visited[r][c - 1]) result += Pair(r, c - 1)
        if (c < cols - 1 && !visited[r][c + 1]) result += Pair(r, c + 1)
        return result
    }

    // ── End-cell selection: maximise maze path length ─────────────────────────

    private fun pickEngagingEnd(
        rows: Int, cols: Int,
        startRow: Int, startCol: Int,
        grid: Array<Array<MazeCell>>,
        rng: Random
    ): Pair<Int, Int> {
        // All non-corner edge cells on top / left / right edges
        val candidates = mutableListOf<Pair<Int, Int>>()
        for (c in 1 until cols - 1) candidates += Pair(0, c)
        for (r in 1 until rows - 1) candidates += Pair(r, 0)
        for (r in 1 until rows - 1) candidates += Pair(r, cols - 1)

        // BFS from start — actual maze-path distances
        val dist = bfsDist(startRow, startCol, grid, rows, cols)

        val scored = candidates.mapNotNull { (r, c) ->
            val d = dist[r][c]
            if (d < 0) null else Pair(d, Pair(r, c))
        }.sortedByDescending { it.first }

        if (scored.isEmpty()) return candidates[rng.nextInt(candidates.size)]

        // Random pick from top 35% most-distant candidates
        val poolSize = (scored.size * 0.35f).toInt().coerceAtLeast(1)
        return scored[rng.nextInt(poolSize)].second
    }

    // ── BFS maze-distance from a source cell ─────────────────────────────────

    private fun bfsDist(
        startRow: Int, startCol: Int,
        grid: Array<Array<MazeCell>>,
        rows: Int, cols: Int
    ): Array<IntArray> {
        val dist = Array(rows) { IntArray(cols) { -1 } }
        val queue = ArrayDeque<Pair<Int, Int>>()
        dist[startRow][startCol] = 0
        queue.add(Pair(startRow, startCol))

        while (queue.isNotEmpty()) {
            val (r, c) = queue.removeFirst()
            val cell = grid[r][c]
            val d = dist[r][c]

            if (!cell.wallTop    && r > 0        && dist[r-1][c] < 0) { dist[r-1][c] = d+1; queue.add(Pair(r-1,c)) }
            if (!cell.wallBottom && r < rows - 1 && dist[r+1][c] < 0) { dist[r+1][c] = d+1; queue.add(Pair(r+1,c)) }
            if (!cell.wallLeft   && c > 0        && dist[r][c-1] < 0) { dist[r][c-1] = d+1; queue.add(Pair(r,c-1)) }
            if (!cell.wallRight  && c < cols - 1 && dist[r][c+1] < 0) { dist[r][c+1] = d+1; queue.add(Pair(r,c+1)) }
        }
        return dist
    }

    // ── Open the outer boundary wall at the end cell ──────────────────────────

    private fun openBoundaryWall(
        endRow: Int, endCol: Int,
        rows: Int, cols: Int,
        grid: Array<Array<MazeCell>>
    ) {
        val cell = grid[endRow][endCol]
        when {
            endRow == 0        -> cell.wallTop    = false
            endRow == rows - 1 -> cell.wallBottom = false
            endCol == 0        -> cell.wallLeft   = false
            endCol == cols - 1 -> cell.wallRight  = false
        }
    }

    // ── Wall removal between two adjacent cells ───────────────────────────────

    private fun removeWall(a: MazeCell, b: MazeCell) {
        val dr = b.row - a.row
        val dc = b.col - a.col
        when {
            dr == -1 -> { a.wallTop    = false; b.wallBottom = false }
            dr ==  1 -> { a.wallBottom = false; b.wallTop    = false }
            dc == -1 -> { a.wallLeft   = false; b.wallRight  = false }
            dc ==  1 -> { a.wallRight  = false; b.wallLeft   = false }
        }
    }
}