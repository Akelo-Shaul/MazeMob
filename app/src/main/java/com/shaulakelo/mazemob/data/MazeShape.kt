package com.shaulakelo.mazemob.data

/**
 * The silhouette / topology of a maze.  Two families, both driven by the same
 * generator (see engine.graph.GrowingTree):
 *
 *  • [Concentric] — the grid *is* the geometry.  Passages flow along concentric
 *    rings and radial spokes.  [ringSides] chooses the ring outline:
 *      0 → circular arcs  ([Circle], reference images 1 & 3)
 *      4 → diamond rings  ([Diamond], reference image 2)
 *      N → a regular N-gon (hexagon = 6, octagon = 8) — added for free later.
 *
 *  • [Silhouette] — an ordinary square-grid maze clipped to a boolean mask.
 *    A new shape is just a new mask, no engine change.
 *
 * To add a shape:
 *   - concentric: add a `data object` implementing [Concentric] with its ringSides.
 *   - silhouette: add a `data object` implementing [Silhouette] with its mask.
 */
sealed interface MazeShape {
    /** Stable identifier, handy for logging / persistence. */
    val id: String

    sealed interface Concentric : MazeShape {
        /** 0 = circular; N >= 3 = regular N-gon rings (4 = diamond). */
        val ringSides: Int
    }

    data object Circle : Concentric {
        override val id = "circle"
        override val ringSides = 0
    }

    data object Diamond : Concentric {
        override val id = "diamond"
        override val ringSides = 4
    }

    sealed interface Silhouette : MazeShape {
        /** Which cells of a [rows] × [cols] grid are inside the shape. */
        fun mask(rows: Int, cols: Int): Array<BooleanArray>
    }

    data object Square : Silhouette {
        override val id = "square"
        override fun mask(rows: Int, cols: Int) = Array(rows) { BooleanArray(cols) { true } }
    }
}
