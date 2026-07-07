package com.shaulakelo.mazemob.engine.topology

import com.shaulakelo.mazemob.engine.graph.Node
import com.shaulakelo.mazemob.engine.graph.Topology

/**
 * Square-grid topology.  Cells are laid out on a [rows] × [cols] grid; only the
 * cells marked true in [active] participate, so any silhouette (square, diamond,
 * duck, heart…) is just a different mask over the same topology.
 *
 * Structural adjacency = the up/down/left/right neighbours that are also active.
 */
class OrthogonalTopology(
    val rows: Int,
    val cols: Int,
    val active: Array<BooleanArray>
) : Topology {

    /** node grid; null where the cell is outside the shape mask. */
    val nodeGrid: Array<Array<Node?>> = Array(rows) { arrayOfNulls<Node>(cols) }
    val rowOf: IntArray
    val colOf: IntArray

    override val nodes: List<Node>
    private val adjacency: Array<List<Node>>

    init {
        val list = ArrayList<Node>()
        var id = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (active[r][c]) {
                    val node = Node(id++)
                    nodeGrid[r][c] = node
                    list.add(node)
                }
            }
        }
        nodes = list

        rowOf = IntArray(list.size)
        colOf = IntArray(list.size)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                nodeGrid[r][c]?.let { rowOf[it.id] = r; colOf[it.id] = c }
            }
        }

        adjacency = Array(list.size) { emptyList<Node>() }
        for (node in list) {
            val r = rowOf[node.id]
            val c = colOf[node.id]
            val ns = ArrayList<Node>(4)
            if (r > 0)        nodeGrid[r - 1][c]?.let { ns.add(it) }
            if (r < rows - 1) nodeGrid[r + 1][c]?.let { ns.add(it) }
            if (c > 0)        nodeGrid[r][c - 1]?.let { ns.add(it) }
            if (c < cols - 1) nodeGrid[r][c + 1]?.let { ns.add(it) }
            adjacency[node.id] = ns
        }
    }

    override fun neighbors(node: Node): List<Node> = adjacency[node.id]

    fun nodeAt(row: Int, col: Int): Node? =
        if (row in 0 until rows && col in 0 until cols) nodeGrid[row][col] else null
}
