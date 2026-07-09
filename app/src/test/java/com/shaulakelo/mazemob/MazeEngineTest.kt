package com.shaulakelo.mazemob

import com.shaulakelo.mazemob.data.AdventureLevels
import com.shaulakelo.mazemob.data.MazeData
import com.shaulakelo.mazemob.data.MazeShape
import com.shaulakelo.mazemob.data.PolarMazeData
import com.shaulakelo.mazemob.engine.MazeGenerator
import com.shaulakelo.mazemob.engine.graph.Distances
import com.shaulakelo.mazemob.engine.graph.GrowingTree
import com.shaulakelo.mazemob.engine.topology.OrthogonalTopology
import com.shaulakelo.mazemob.engine.topology.PolarTopology
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Engine invariants for every maze shape.  These run headless on the JVM and are
 * the "does it meet the requirements" gate before UI work / documentation.
 */
class MazeEngineTest {

    // ── Requirement: every generated maze is fully solvable ─────────────────────

    @Test
    fun orthogonalSquare_isConnectedAndSolvable() {
        val maze = MazeGenerator.generate(
            15, 14, seed = 42L, riverBias = 0.8f, braidFactor = 0.2f,
            shape = MazeShape.Square
        ) as MazeData
        assertOrthogonalSolvable(maze)
    }

    @Test
    fun concentricShapes_reachCentreFromEntrance() {
        for (shape in listOf(MazeShape.Circle, MazeShape.Diamond)) {
            val maze = MazeGenerator.generate(
                18, 18, seed = 99L, riverBias = 0.85f, braidFactor = 0.2f,
                shape = shape
            ) as PolarMazeData
            // Goal is the centre; entrance is on the outer ring.
            assertEquals(0, maze.ringOf[maze.endId])
            assertEquals(maze.ringCount - 1, maze.ringOf[maze.startId])
            assertTrue("all polar cells reachable", polarFullyConnected(maze))
        }
    }

    // ── Requirement: difficulty knobs actually change structure ─────────────────

    @Test
    fun braiding_reducesDeadEnds() {
        val topo1 = OrthogonalTopology(20, 20, allActive(20, 20))
        GrowingTree.carve(topo1, 0.8f, Random(1))
        val perfectDeadEnds = topo1.nodes.count { it.isDeadEnd }

        val braided = MazeGenerator.generate(
            20, 20, seed = 1L, riverBias = 0.8f, braidFactor = 0.5f,
            shape = MazeShape.Square
        ) as MazeData
        val braidedDeadEnds = countOrthogonalDeadEnds(braided)

        assertTrue("braiding should open dead ends into loops",
            braidedDeadEnds < perfectDeadEnds)
    }

    @Test
    fun riverBias_changesSolutionLength() {
        // High bias (recursive-backtracker-like) should yield a longer maximum
        // corridor depth than low bias (Prim-like) on the same grid & seed.
        fun maxDepth(bias: Float): Int {
            val topo = OrthogonalTopology(25, 25, allActive(25, 25))
            GrowingTree.carve(topo, bias, Random(123))
            return Distances.farthest(topo.nodes[0]).second
        }
        assertTrue("higher river bias should deepen the maze",
            maxDepth(1.0f) > maxDepth(0.0f))
    }

    // ── Requirement: deterministic with a seed (Adventure levels are fixed) ─────

    @Test
    fun sameSeed_producesIdenticalMaze() {
        val a = MazeGenerator.generate(15, 14, seed = 555L, riverBias = 0.8f,
            braidFactor = 0.3f, shape = MazeShape.Square) as MazeData
        val b = MazeGenerator.generate(15, 14, seed = 555L, riverBias = 0.8f,
            braidFactor = 0.3f, shape = MazeShape.Square) as MazeData
        assertEquals(a, b)

        val c = MazeGenerator.generate(15, 14, seed = 556L, riverBias = 0.8f,
            braidFactor = 0.3f, shape = MazeShape.Square) as MazeData
        assertNotEquals(a, c)
    }

    @Test
    fun polarTopology_subdividesRingsOutward() {
        val topo = PolarTopology(10)
        assertEquals(1, topo.cellsPerRing[0])
        // Cell counts must be non-decreasing outward and strictly grow somewhere.
        for (r in 1 until topo.cellsPerRing.size) {
            assertTrue(topo.cellsPerRing[r] >= topo.cellsPerRing[r - 1])
        }
        assertTrue(topo.cellsPerRing.last() > topo.cellsPerRing.first())
    }

    // ── Requirement: Adventure catalogue loads and every level generates ────────

    @Test
    fun adventureLevels_loadAndGenerateWithoutError() {
        // Touches AdventureLevels.all — regression guard for the init-order NPE
        // that crashed the Adventure screen.
        val levels = AdventureLevels.all
        assertEquals(50, levels.size)
        for (lvl in levels) {
            assertTrue("blank label at ${lvl.number}", lvl.label.isNotBlank())
            // Each level must actually build a playable maze.
            val maze = MazeGenerator.generate(
                lvl.rows, lvl.cols, seed = lvl.seed,
                riverBias = lvl.riverBias, braidFactor = lvl.braidFactor, shape = lvl.shape
            )
            when (maze) {
                is MazeData -> assertOrthogonalSolvable(maze)
                is PolarMazeData -> assertTrue(polarFullyConnected(maze))
            }
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private fun allActive(rows: Int, cols: Int) =
        Array(rows) { BooleanArray(cols) { true } }

    private fun assertOrthogonalSolvable(maze: MazeData) {
        val visited = Array(maze.rows) { BooleanArray(maze.cols) }
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(maze.startRow to maze.startCol)
        visited[maze.startRow][maze.startCol] = true
        var activeReached = 0
        while (queue.isNotEmpty()) {
            val (r, c) = queue.removeFirst()
            activeReached++
            val cell = maze.grid[r][c]
            val steps = buildList {
                if (!cell.wallTop && r > 0) add(r - 1 to c)
                if (!cell.wallBottom && r < maze.rows - 1) add(r + 1 to c)
                if (!cell.wallLeft && c > 0) add(r to c - 1)
                if (!cell.wallRight && c < maze.cols - 1) add(r to c + 1)
            }
            for ((nr, nc) in steps) {
                if (!visited[nr][nc] && maze.active[nr][nc]) {
                    visited[nr][nc] = true
                    queue.add(nr to nc)
                }
            }
        }
        assertTrue("end must be reachable from start", visited[maze.endRow][maze.endCol])
        val totalActive = maze.active.sumOf { row -> row.count { it } }
        assertEquals("every active cell must be reachable", totalActive, activeReached)
    }

    private fun countOrthogonalDeadEnds(maze: MazeData): Int {
        var count = 0
        for (r in 0 until maze.rows) for (c in 0 until maze.cols) {
            if (!maze.active[r][c]) continue
            val cell = maze.grid[r][c]
            val open = listOf(!cell.wallTop, !cell.wallBottom, !cell.wallLeft, !cell.wallRight)
                .count { it }
            if (open == 1) count++
        }
        return count
    }

    private fun polarFullyConnected(maze: PolarMazeData): Boolean {
        val visited = BooleanArray(maze.nodeCount)
        val queue = ArrayDeque<Int>()
        queue.add(maze.startId)
        visited[maze.startId] = true
        var reached = 0
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            reached++
            for (m in maze.open[n]) if (!visited[m]) { visited[m] = true; queue.add(m) }
        }
        return reached == maze.nodeCount && visited[maze.endId]
    }
}
