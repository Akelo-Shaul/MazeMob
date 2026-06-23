package com.shaulakelo.mazemob.engine

import com.shaulakelo.mazemob.data.MazeCell
import com.shaulakelo.mazemob.data.MazeData
import java.util.Random
import java.util.Stack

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

        // ── Phase 1: Randomised DFS ───────────────────────────────────────────
        //
        // Instead of always biasing upward + toward-centre (which caused every
        // maze to look identical — rush to top, end on the right), we pick a
        // RANDOM preferred direction each generation. This means sometimes the
        // solution snakes left first, or loops downward before climbing, which
        // keeps every maze feeling different.
        //
        // The bias is intentionally mild (1.0–1.8×) so the carver still
        // explores all areas rather than beelining. Higher complexityFactor
        // weakens the bias further, pushing toward fully-random DFS where the
        // solution path meanders unpredictably.
        //
        // Four possible primary directions: up, down, left, right.
        // We also choose a random secondary direction for extra variation.
        val directions = listOf(0, 1, 2, 3).shuffled(rng)  // 0=up,1=down,2=left,3=right
        val primaryDir   = directions[0]
        val secondaryDir = directions[1]

        // At high complexity we reduce bias so DFS is more random
        val biasMagnitude = when {
            complexityFactor >= 0.7f -> 1.1f
            complexityFactor >= 0.4f -> 1.3f
            complexityFactor >= 0.2f -> 1.6f
            else                     -> 1.8f
        }

        grid[startRow][startCol].visited = true
        val stack = Stack<MazeCell>()
        stack.push(grid[startRow][startCol])

        while (stack.isNotEmpty()) {
            val current = stack.peek()
            val neighbors = unvisitedNeighbours(current, grid, rows, cols)
            if (neighbors.isEmpty()) {
                stack.pop()
            } else {
                val weights = neighbors.map { n ->
                    var w = 1.0f
                    // Primary direction preference
                    val isPrimary = when (primaryDir) {
                        0 -> n.row < current.row   // up
                        1 -> n.row > current.row   // down
                        2 -> n.col < current.col   // left
                        else -> n.col > current.col // right
                    }
                    if (isPrimary) w *= biasMagnitude
                    // Secondary direction gets a smaller boost
                    val isSecondary = when (secondaryDir) {
                        0 -> n.row < current.row
                        1 -> n.row > current.row
                        2 -> n.col < current.col
                        else -> n.col > current.col
                    }
                    if (isSecondary) w *= (1f + (biasMagnitude - 1f) * 0.4f)
                    w
                }
                val next = weightedPick(neighbors, weights, rng)
                removeWall(current, next)
                next.visited = true
                stack.push(next)
            }
        }

        grid.forEach { row -> row.forEach { it.visited = false } }

        // ── Phase 2: Pick end — far from start, forces full traversal ─────────
        //
        // Pick from ALL edges (top, left, right) filtering to top-40% most
        // distant by maze-path BFS. We also avoid always picking the same
        // quadrant by shuffling candidates within the top pool.
        val endCell = pickEngagingEnd(rows, cols, startRow, startCol, grid, rng)
        val endRow = endCell.first
        val endCol = endCell.second

        // Open the boundary wall at the end cell so the path can exit
        openBoundaryWall(endRow, endCol, rows, cols, grid)

        // ── Phase 3: Dead-end extensions (always enabled) ─────────────────────
        //
        // Even at low complexity we extend dead ends so the maze has visible
        // branches — without this, pure DFS produces a single winding river
        // with no real decision points.
        val extensionCount = (rows * (complexityFactor.coerceAtLeast(0.35f)) * 1.2f)
            .toInt().coerceAtLeast(3)
        extendDeadEnds(grid, rows, cols, extensionCount, rng, endRow, endCol)

        // ── Phase 4: Junction enrichment ─────────────────────────────────────
        //
        // Add extra openings across the WHOLE maze (not just the middle third)
        // to guarantee multiple plausible-looking routes at any difficulty.
        val junctionTarget = ((rows * cols) * 0.08f * complexityFactor.coerceAtLeast(0.3f)).toInt()
        addStrategicJunctions(grid, rows, cols, junctionTarget, rng, startRow, startCol, endRow, endCol)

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

    // ── Weighted random pick ──────────────────────────────────────────────────

    private fun weightedPick(items: List<MazeCell>, weights: List<Float>, rng: Random): MazeCell {
        val total = weights.sum()
        var r = rng.nextFloat() * total
        for (i in items.indices) {
            r -= weights[i]
            if (r <= 0f) return items[i]
        }
        return items.last()
    }

    // ── End-cell selection: maximise maze path length ─────────────────────────

    private fun pickEngagingEnd(
        rows: Int, cols: Int,
        startRow: Int, startCol: Int,
        grid: Array<Array<MazeCell>>,
        rng: Random
    ): Pair<Int, Int> {
        // Candidate edge cells (top row, left col, right col — no corners)
        val candidates = mutableListOf<Pair<Int, Int>>()
        for (c in 1 until cols - 1) candidates += Pair(0, c)
        for (r in 1 until rows - 1) candidates += Pair(r, 0)
        for (r in 1 until rows - 1) candidates += Pair(r, cols - 1)

        // BFS from start to measure actual maze distances
        val dist = bfsDist(startRow, startCol, grid, rows, cols)

        // Score each candidate by maze distance (higher = better)
        val scored = candidates.mapNotNull { (r, c) ->
            val d = dist[r][c]
            if (d < 0) null else Pair(d, Pair(r, c))
        }.sortedByDescending { it.first }

        if (scored.isEmpty()) return candidates[rng.nextInt(candidates.size)]

        // Pick randomly from the top 35% most-distant candidates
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

    // ── Dead-end extension: grow short stubs into long false corridors ─────────

    private fun extendDeadEnds(
        grid: Array<Array<MazeCell>>,
        rows: Int, cols: Int,
        count: Int,
        rng: Random,
        endRow: Int, endCol: Int
    ) {
        // Find all dead ends that are not the end cell
        val deadEnds = mutableListOf<MazeCell>()
        for (r in 0 until rows) for (c in 0 until cols) {
            val cell = grid[r][c]
            if (cell.isDeadEnd() && !(r == endRow && c == endCol)) deadEnds.add(cell)
        }
        deadEnds.shuffle(rng)

        var extended = 0
        for (seed in deadEnds) {
            if (extended >= count) break
            // Walk from this dead end into uncarved neighbours, creating a new
            // branch.  Minimum extension length = 2 so the branch is visible.
            var current = seed
            var steps = 0
            val maxSteps = (rows / 3).coerceAtLeast(3)

            while (steps < maxSteps) {
                val walled = walledNeighbours(current, grid, rows, cols)
                if (walled.isEmpty()) break
                val next = walled[rng.nextInt(walled.size)]
                removeWall(current, next)
                current = next
                steps++
            }
            if (steps > 0) extended++
        }
    }

    // ── Strategic junction addition near maze centre ───────────────────────────

    private fun addStrategicJunctions(
        grid: Array<Array<MazeCell>>,
        rows: Int, cols: Int,
        target: Int,
        rng: Random,
        startRow: Int, startCol: Int,
        endRow: Int, endCol: Int
    ) {
        // Spread junctions across the entire maze (not just middle third)
        // so that branches appear everywhere and the maze feels genuinely complex.
        var added = 0
        var attempts = 0
        val maxAttempts = target * 10

        while (added < target && attempts < maxAttempts) {
            attempts++
            val r = 1 + rng.nextInt(rows - 2)
            val c = 1 + rng.nextInt(cols - 2)
            val cell = grid[r][c]

            // Don't touch start or end cells
            if (r == startRow && c == startCol) continue
            if (r == endRow   && c == endCol)   continue

            val direction = rng.nextInt(4)
            when (direction) {
                0 -> if (r > 0 && cell.wallTop && grid[r-1][c].wallBottom) {
                    cell.wallTop = false; grid[r-1][c].wallBottom = false; added++
                }
                1 -> if (r < rows-1 && cell.wallBottom && grid[r+1][c].wallTop) {
                    cell.wallBottom = false; grid[r+1][c].wallTop = false; added++
                }
                2 -> if (c > 0 && cell.wallLeft && grid[r][c-1].wallRight) {
                    cell.wallLeft = false; grid[r][c-1].wallRight = false; added++
                }
                3 -> if (c < cols-1 && cell.wallRight && grid[r][c+1].wallLeft) {
                    cell.wallRight = false; grid[r][c+1].wallLeft = false; added++
                }
            }
        }
    }

    // ── Neighbours with all walls intact (carveable) ──────────────────────────

    private fun walledNeighbours(
        cell: MazeCell,
        grid: Array<Array<MazeCell>>,
        rows: Int,
        cols: Int
    ): List<MazeCell> {
        val (r, c) = cell.row to cell.col
        val result = mutableListOf<MazeCell>()
        // A neighbour is carveable if ALL four of its walls are still up
        // (i.e. it hasn't been visited by any previous carve pass)
        if (r > 0        && grid[r-1][c].run { wallTop && wallBottom && wallLeft && wallRight }) result += grid[r-1][c]
        if (r < rows - 1 && grid[r+1][c].run { wallTop && wallBottom && wallLeft && wallRight }) result += grid[r+1][c]
        if (c > 0        && grid[r][c-1].run { wallTop && wallBottom && wallLeft && wallRight }) result += grid[r][c-1]
        if (c < cols - 1 && grid[r][c+1].run { wallTop && wallBottom && wallLeft && wallRight }) result += grid[r][c+1]
        return result
    }

    // ── Unvisited neighbours (DFS phase) ─────────────────────────────────────

    private fun unvisitedNeighbours(
        cell: MazeCell,
        grid: Array<Array<MazeCell>>,
        rows: Int,
        cols: Int
    ): List<MazeCell> {
        val (r, c) = cell.row to cell.col
        val result = mutableListOf<MazeCell>()
        if (r > 0        && !grid[r-1][c].visited) result += grid[r-1][c]
        if (r < rows - 1 && !grid[r+1][c].visited) result += grid[r+1][c]
        if (c > 0        && !grid[r][c-1].visited) result += grid[r][c-1]
        if (c < cols - 1 && !grid[r][c+1].visited) result += grid[r][c+1]
        return result
    }

    // ── Wall removal between adjacent cells ───────────────────────────────────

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