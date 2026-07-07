package com.shaulakelo.mazemob.data

/**
 * Common supertype for every maze representation.  A screen inspects the runtime
 * type to pick the matching renderer / input handler:
 *   - [MazeData]      → orthogonal square grid + silhouettes (MazeCanvas)
 *   - [PolarMazeData] → concentric ring maze              (PolarMazeCanvas)
 */
sealed interface Maze {
    val shape: MazeShape
}
