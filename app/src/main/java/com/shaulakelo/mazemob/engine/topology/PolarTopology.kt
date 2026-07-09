package com.shaulakelo.mazemob.engine.topology

import com.shaulakelo.mazemob.engine.graph.Node
import com.shaulakelo.mazemob.engine.graph.Topology
import kotlin.math.PI
import kotlin.math.roundToInt

/**
 * Polar (theta) topology — concentric rings around a single centre cell, with
 * each ring subdivided into more cells as its circumference grows.  This is the
 * structure behind the circular mazes: passages run *along* rings and *between*
 * rings, exactly matching the reference images.  The same topology, rendered
 * with polygonal instead of circular ring boundaries, produces the diamond
 * concentric maze — see [com.shaulakelo.mazemob.data.MazeShape.Concentric].
 *
 * Ring sizing follows the canonical algorithm: a ring subdivides (doubles, etc.)
 * whenever its cells would otherwise grow much wider than they are tall, keeping
 * every cell roughly square.
 *
 * Adjacency per cell:
 *   - clockwise / counter-clockwise neighbour in the same ring
 *   - one inward neighbour (toward the centre)
 *   - one or more outward neighbours (away from the centre)
 */
class PolarTopology(val ringCount: Int) : Topology {

    /** Number of cells in each ring; index 0 is the single centre cell. */
    val cellsPerRing: IntArray

    /** nodeIdAt[ring][sector] = node id. */
    val nodeIdAt: Array<IntArray>

    val ringOf: IntArray
    val sectorOf: IntArray

    override val nodes: List<Node>
    private val adjacency: Array<List<Node>>

    init {
        require(ringCount >= 2) { "Polar maze needs at least 2 rings" }

        cellsPerRing = IntArray(ringCount)
        cellsPerRing[0] = 1
        val rowHeight = 1.0 / ringCount
        for (ring in 1 until ringCount) {
            val radius = ring.toDouble() / ringCount
            val circumference = 2 * PI * radius
            val previous = cellsPerRing[ring - 1]
            val estimatedWidth = circumference / previous
            val ratio = (estimatedWidth / rowHeight).roundToInt().coerceAtLeast(1)
            cellsPerRing[ring] = previous * ratio
        }

        // Allocate nodes ring by ring.
        val list = ArrayList<Node>()
        nodeIdAt = Array(ringCount) { IntArray(cellsPerRing[it]) }
        var id = 0
        for (ring in 0 until ringCount) {
            for (sector in 0 until cellsPerRing[ring]) {
                val node = Node(id)
                nodeIdAt[ring][sector] = id
                list.add(node)
                id++
            }
        }
        nodes = list

        ringOf = IntArray(list.size)
        sectorOf = IntArray(list.size)
        for (ring in 0 until ringCount) {
            for (sector in 0 until cellsPerRing[ring]) {
                val nid = nodeIdAt[ring][sector]
                ringOf[nid] = ring
                sectorOf[nid] = sector
            }
        }

        adjacency = Array(list.size) { emptyList<Node>() }
        for (ring in 0 until ringCount) {
            val count = cellsPerRing[ring]
            for (sector in 0 until count) {
                val nid = nodeIdAt[ring][sector]
                val ns = ArrayList<Node>(4)

                if (count > 1) {
                    ns.add(list[nodeIdAt[ring][(sector + 1) % count]])          // clockwise
                    ns.add(list[nodeIdAt[ring][(sector - 1 + count) % count]])  // counter-clockwise
                }

                if (ring > 0) {
                    val inwardCount = cellsPerRing[ring - 1]
                    val inwardSector = if (inwardCount == 1) 0 else sector / (count / inwardCount)
                    ns.add(list[nodeIdAt[ring - 1][inwardSector]])             // inward
                }

                if (ring < ringCount - 1) {
                    val outwardCount = cellsPerRing[ring + 1]
                    val ratio = outwardCount / count
                    for (k in 0 until ratio) {
                        ns.add(list[nodeIdAt[ring + 1][sector * ratio + k]])   // outward
                    }
                }

                adjacency[nid] = ns
            }
        }
    }

    override fun neighbors(node: Node): List<Node> = adjacency[node.id]

    val centerId: Int get() = nodeIdAt[0][0]
}
