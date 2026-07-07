package com.shaulakelo.mazemob.engine

import com.shaulakelo.mazemob.data.Maze
import com.shaulakelo.mazemob.data.MazeCell
import com.shaulakelo.mazemob.data.MazeData
import com.shaulakelo.mazemob.data.MazeShape
import com.shaulakelo.mazemob.data.PolarMazeData
import com.shaulakelo.mazemob.engine.graph.Braider
import com.shaulakelo.mazemob.engine.graph.Distances
import com.shaulakelo.mazemob.engine.graph.GrowingTree
import com.shaulakelo.mazemob.engine.graph.Node
import com.shaulakelo.mazemob.engine.topology.OrthogonalTopology
import com.shaulakelo.mazemob.engine.topology.PolarTopology
import java.util.Random

/**
 * Maze generator — a thin dispatcher over the topology-agnostic graph core
 * (see engine.graph).  It selects a [com.shaulakelo.mazemob.engine.graph.Topology]
 * from the requested [MazeShape], carves it with Growing Tree, braids it, places
 * start/end via BFS distance, and packages the result as the appropriate [Maze].
 *
 * Difficulty is expressed with two continuous knobs:
 *   - [riverBias]  → Growing Tree windiness (longer, more winding solution path)
 *   - [braidFactor]→ fraction of dead ends opened into loops (defeats wall-following)
 */
object MazeGenerator {

    fun generate(
        rows: Int,
        cols: Int,
        seed: Long? = null,
        riverBias: Float = 0.75f,
        braidFactor: Float = 0f,
        shape: MazeShape = MazeShape.Square
    ): Maze {
        val rng = if (seed != null) Random(seed) else Random()
        return when (shape) {
            is MazeShape.Concentric -> generatePolar(rows, cols, shape, riverBias, braidFactor, rng)
            is MazeShape.Silhouette -> generateOrthogonal(rows, cols, shape, riverBias, braidFactor, rng)
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Orthogonal (square grid + silhouettes)
    // ══════════════════════════════════════════════════════════════════════════

    private fun generateOrthogonal(
        rows: Int, cols: Int,
        shape: MazeShape.Silhouette,
        riverBias: Float, braidFactor: Float,
        rng: Random
    ): MazeData {
        val active = shape.mask(rows, cols)
        val topo = OrthogonalTopology(rows, cols, active)
        require(topo.nodes.size >= 4) { "Shape produces too few active cells" }

        GrowingTree.carve(topo, riverBias, rng)
        if (braidFactor > 0f) Braider.braid(topo, braidFactor, rng)

        // Build the wall grid from carved passages.
        val grid = Array(rows) { r -> Array(cols) { c -> MazeCell(r, c) } }
        for (node in topo.nodes) {
            val r = topo.rowOf[node.id]
            val c = topo.colOf[node.id]
            for (link in node.links) {
                removeWall(grid[r][c], grid[topo.rowOf[link.id]][topo.colOf[link.id]])
            }
        }

        // Start: a boundary cell on the lowest active row.  End: farthest boundary
        // cell from the start (top 35% by BFS distance) so the solution is long.
        val startNode = pickOrthogonalStart(topo, rows, cols, rng)
        val (startRow, startCol) = topo.rowOf[startNode.id] to topo.colOf[startNode.id]

        val dist = Distances.bfs(startNode)
        val endNode = pickOrthogonalEnd(topo, rows, cols, active, startNode, dist, rng)
        val (endRow, endCol) = topo.rowOf[endNode.id] to topo.colOf[endNode.id]

        openBoundaryWall(startRow, startCol, rows, cols, grid, active)
        openBoundaryWall(endRow, endCol, rows, cols, grid, active)

        return MazeData(
            rows = rows, cols = cols, grid = grid,
            startRow = startRow, startCol = startCol,
            endRow = endRow, endCol = endCol,
            active = active, shape = shape
        )
    }

    private fun pickOrthogonalStart(
        topo: OrthogonalTopology, rows: Int, cols: Int, rng: Random
    ): Node {
        // Lowest row that has active cells; prefer non-corner cells.
        for (r in rows - 1 downTo 0) {
            val row = (0 until cols).mapNotNull { c -> topo.nodeAt(r, c) }
            if (row.isNotEmpty()) {
                val interior = row.filter { topo.colOf[it.id] in 1 until cols - 1 }
                val pool = if (interior.isNotEmpty()) interior else row
                return pool[rng.nextInt(pool.size)]
            }
        }
        return topo.nodes[rng.nextInt(topo.nodes.size)]
    }

    private fun pickOrthogonalEnd(
        topo: OrthogonalTopology, rows: Int, cols: Int,
        active: Array<BooleanArray>, start: Node,
        dist: Map<Node, Int>, rng: Random
    ): Node {
        val boundary = topo.nodes.filter { node ->
            if (node === start) return@filter false
            val r = topo.rowOf[node.id]
            val c = topo.colOf[node.id]
            listOf(r - 1 to c, r + 1 to c, r to c - 1, r to c + 1).any { (nr, nc) ->
                nr < 0 || nr >= rows || nc < 0 || nc >= cols || !active[nr][nc]
            }
        }
        val scored = boundary
            .mapNotNull { n -> dist[n]?.let { it to n } }
            .sortedByDescending { it.first }
        if (scored.isEmpty()) {
            // Degenerate fallback: farthest reachable node.
            return dist.entries.filter { it.key !== start }
                .maxByOrNull { it.value }?.key ?: start
        }
        val pool = (scored.size * 0.35f).toInt().coerceAtLeast(1)
        return scored[rng.nextInt(pool)].second
    }

    private fun openBoundaryWall(
        row: Int, col: Int, rows: Int, cols: Int,
        grid: Array<Array<MazeCell>>, active: Array<BooleanArray>
    ) {
        val cell = grid[row][col]
        if (row == 0        || !active[row - 1][col]) { cell.wallTop = false; return }
        if (row == rows - 1 || !active[row + 1][col]) { cell.wallBottom = false; return }
        if (col == 0        || !active[row][col - 1]) { cell.wallLeft = false; return }
        if (col == cols - 1 || !active[row][col + 1]) { cell.wallRight = false; return }
    }

    private fun removeWall(a: MazeCell, b: MazeCell) {
        val dr = b.row - a.row
        val dc = b.col - a.col
        when {
            dr == -1 -> { a.wallTop = false; b.wallBottom = false }
            dr ==  1 -> { a.wallBottom = false; b.wallTop = false }
            dc == -1 -> { a.wallLeft = false; b.wallRight = false }
            dc ==  1 -> { a.wallRight = false; b.wallLeft = false }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Concentric (polar / theta — circle & diamond)
    // ══════════════════════════════════════════════════════════════════════════

    private fun generatePolar(
        rows: Int, cols: Int,
        shape: MazeShape.Concentric,
        riverBias: Float, braidFactor: Float,
        rng: Random
    ): PolarMazeData {
        // Ring count scales with the smaller grid dimension so difficulty tracks
        // the same size parameter the orthogonal mazes use.
        val ringCount = (minOf(rows, cols) / 1.6f).toInt().coerceIn(5, 12)
        val topo = PolarTopology(ringCount)

        GrowingTree.carve(topo, riverBias, rng)
        if (braidFactor > 0f) Braider.braid(topo, braidFactor, rng)

        // Goal at the centre; entrance on the outermost ring (matches the images).
        val endId = topo.centerId
        val dist = Distances.bfs(topo.nodes[endId])
        val outerRing = ringCount - 1
        val outerNodes = (0 until topo.cellsPerRing[outerRing])
            .map { topo.nodeIdAt[outerRing][it] }
        val startId = outerNodes.maxByOrNull { dist[topo.nodes[it]] ?: -1 } ?: outerNodes.first()

        val open = Array(topo.nodes.size) { id ->
            topo.nodes[id].links.map { it.id }.toIntArray()
        }

        return PolarMazeData(
            ringCount = ringCount,
            cellsPerRing = topo.cellsPerRing,
            ringOf = topo.ringOf,
            sectorOf = topo.sectorOf,
            open = open,
            nodeIdAt = topo.nodeIdAt,
            startId = startId,
            endId = endId,
            shape = shape
        )
    }
}
