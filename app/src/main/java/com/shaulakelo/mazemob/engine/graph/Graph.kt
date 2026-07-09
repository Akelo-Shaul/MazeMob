package com.shaulakelo.mazemob.engine.graph

import java.util.Random

/**
 * Topology-agnostic maze graph — the heart of the "Mazes for Programmers"
 * (Jamis Buck) model.  A maze is nothing more than a set of [Node]s with
 * structural adjacency (where a wall *could* be) and a set of carved [links]
 * (where a passage actually exists).
 *
 * Every generation algorithm in this package operates purely on [Topology] and
 * [Node] — it never knows whether the cells are square, polar, hexagonal, or
 * clipped to a duck.  That is what lets one generator drive every maze shape in
 * the game and any shape added later.
 */
class Node(val id: Int) {
    /** Carved passages: the neighbours this node is actually connected to. */
    val links: MutableSet<Node> = HashSet(4)

    fun linked(other: Node): Boolean = links.contains(other)

    /** A dead end has exactly one passage. */
    val isDeadEnd: Boolean get() = links.size == 1

    override fun hashCode(): Int = id
    override fun equals(other: Any?): Boolean = this === other
}

/** Carve a bidirectional passage between two nodes. */
fun connect(a: Node, b: Node) {
    a.links.add(b)
    b.links.add(a)
}

/**
 * A concrete arrangement of cells.  Provides the node set and the *structural*
 * adjacency (candidate walls).  Passages are carved onto [Node.links] by the
 * generators.
 */
interface Topology {
    val nodes: List<Node>
    fun neighbors(node: Node): List<Node>
}

/**
 * The Growing Tree algorithm — the single generator for every shape.
 *
 * [bias] tunes the maze's character continuously and is our primary difficulty
 * knob:
 *   - bias = 1.0 → always expand the newest frontier node ⇒ Recursive
 *     Backtracker behaviour: long, winding "river" mazes with few but very long
 *     dead-end corridors.  Hardest to solve by eye.
 *   - bias = 0.0 → always expand a random frontier node ⇒ Prim-like behaviour:
 *     short, bushy passages with many junctions.
 *   - Mixing per step interpolates "windiness" smoothly between the two.
 *
 * Runs in O(nodes) and is correct on any [Topology], so polar, orthogonal and
 * masked silhouettes all reuse it unchanged.
 */
object GrowingTree {
    fun carve(topo: Topology, bias: Float, rng: Random) {
        if (topo.nodes.isEmpty()) return
        val visited = HashSet<Node>(topo.nodes.size * 2)
        val frontier = ArrayList<Node>()

        val start = topo.nodes[rng.nextInt(topo.nodes.size)]
        visited.add(start)
        frontier.add(start)

        while (frontier.isNotEmpty()) {
            val idx = if (rng.nextFloat() < bias) frontier.lastIndex
                      else rng.nextInt(frontier.size)
            val current = frontier[idx]

            val candidates = topo.neighbors(current).filter { it !in visited }
            if (candidates.isEmpty()) {
                frontier.removeAt(idx)
                continue
            }
            val next = candidates[rng.nextInt(candidates.size)]
            connect(current, next)
            visited.add(next)
            frontier.add(next)
        }
    }
}

/**
 * Braiding — controlled loop injection.  A perfect maze (zero braiding) has
 * exactly one solution and can always be beaten by hugging a wall.  Braiding
 * removes some dead ends by opening an extra passage, creating multiple routes
 * and defeating the wall-follower strategy.  This is our second difficulty knob.
 *
 * [fraction] in 0..1 is the proportion of dead ends to open.  Prefers linking a
 * dead end to another dead end, which produces engaging shortcuts rather than
 * trivial nubs.
 */
object Braider {
    fun braid(topo: Topology, fraction: Float, rng: Random) {
        if (fraction <= 0f) return
        val deadEnds = topo.nodes.filter { it.isDeadEnd }.toMutableList()
        deadEnds.shuffle(rng)

        val target = (deadEnds.size * fraction).toInt()
        var done = 0
        for (node in deadEnds) {
            if (done >= target) break
            if (!node.isDeadEnd) continue // may have been linked while braiding a neighbour

            val options = topo.neighbors(node).filter { !node.linked(it) }
            if (options.isEmpty()) continue

            val preferred = options.filter { it.isDeadEnd }
            val choice = if (preferred.isNotEmpty()) preferred[rng.nextInt(preferred.size)]
                         else options[rng.nextInt(options.size)]
            connect(node, choice)
            done++
        }
    }
}

/** Breadth-first distances over carved passages — used to place start/end. */
object Distances {
    fun bfs(root: Node): Map<Node, Int> {
        val dist = HashMap<Node, Int>()
        val queue = ArrayDeque<Node>()
        dist[root] = 0
        queue.add(root)
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            val d = dist.getValue(n)
            for (link in n.links) {
                if (link !in dist) {
                    dist[link] = d + 1
                    queue.add(link)
                }
            }
        }
        return dist
    }

    /** The node farthest (by passage count) from [root], and its distance. */
    fun farthest(root: Node): Pair<Node, Int> {
        val dist = bfs(root)
        val entry = dist.maxByOrNull { it.value }!!
        return entry.key to entry.value
    }
}
