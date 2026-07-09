package com.shaulakelo.mazemob.data

enum class Difficulty { EASY, MEDIUM, HARD, EXPERT }

/**
 * A single Adventure level.  All tuning is expressed with the engine's two
 * difficulty knobs — [riverBias] (how long/winding the forced path is) and
 * [braidFactor] (how many loops defeat wall-following) — plus grid [size] and
 * [shape].  See [AdventureLevels] for how the 50-level curve is derived.
 */
data class AdventureLevel(
    val number: Int,
    val label: String,
    val seed: Long,
    val size: Int,               // grid dimension (orthogonal) / ring driver (concentric)
    val riverBias: Float,
    val braidFactor: Float,
    val targetSeconds: Int,
    val maxTurns: Int,
    val difficulty: Difficulty,
    val shape: MazeShape = MazeShape.Square
) {
    val rows: Int get() = size
    val cols: Int get() = size
}

/**
 * The 50-level Adventure curve, derived from a single monotonic model rather
 * than hand-tuned per level.  Difficulty rises for a specific reason each tier:
 *
 *   Tier 1 (Easy)   Square      — learn controls; short paths, almost no loops.
 *   Tier 2 (Medium) Square →     — grid grows, paths lengthen, braiding appears;
 *                   Silhouettes    then irregular outlines break edge-hugging.
 *   Tier 3 (Hard)   Circle      — concentric rings; ring+spoke navigation.
 *   Tier 4 (Expert) Diamond     — polygon concentric; same load, new geometry.
 *   Tier 5 (Master) all shapes  — max size & braiding; shapes rotate to break
 *                                  pattern memory.
 *
 * Classic mode is pinned below this curve (see GameViewModel.loadClassicMaze).
 */
object AdventureLevels {

    // Lazy so it evaluates on first access — after LABELS (declared below) is
    // initialized.  Eager init would run buildLevels() before LABELS is set
    // (object properties initialize top-to-bottom) and crash with an NPE.
    val all: List<AdventureLevel> by lazy { buildLevels() }

    fun byNumber(n: Int): AdventureLevel? = all.firstOrNull { it.number == n }
    val maxLevel: Int get() = all.size

    // ── Curve derivation ────────────────────────────────────────────────────

    private data class Tier(
        val difficulty: Difficulty,
        val sizeFrom: Int, val sizeTo: Int,
        val biasFrom: Float, val biasTo: Float,
        val braidFrom: Float, val braidTo: Float,
        val shapeAt: (Int) -> MazeShape   // local index 0..9 -> shape
    )

    private fun buildLevels(): List<AdventureLevel> {
        // Master tier rotates through the available shapes to break pattern memory.
        val rotation = listOf(MazeShape.Square, MazeShape.Circle, MazeShape.Diamond)

        val tiers = listOf(
            Tier(Difficulty.EASY, 12, 15, 0.55f, 0.75f, 0.00f, 0.15f) { MazeShape.Square },
            Tier(Difficulty.MEDIUM, 15, 18, 0.75f, 0.85f, 0.15f, 0.35f) { MazeShape.Square },
            Tier(Difficulty.HARD, 16, 22, 0.80f, 0.90f, 0.10f, 0.30f) { MazeShape.Circle },
            Tier(Difficulty.EXPERT, 16, 22, 0.85f, 0.92f, 0.20f, 0.40f) { MazeShape.Diamond },
            Tier(Difficulty.EXPERT, 20, 24, 0.90f, 0.95f, 0.35f, 0.50f) { i -> rotation[i % rotation.size] }
        )

        val labels = LABELS
        val out = ArrayList<AdventureLevel>(50)
        for ((tierIndex, tier) in tiers.withIndex()) {
            for (i in 0 until 10) {
                val number = tierIndex * 10 + i + 1
                val t = i / 9f
                out.add(
                    AdventureLevel(
                        number = number,
                        label = labels[number - 1],
                        seed = 1000L + number,
                        size = lerpInt(tier.sizeFrom, tier.sizeTo, t),
                        riverBias = lerp(tier.biasFrom, tier.biasTo, t),
                        braidFactor = lerp(tier.braidFrom, tier.braidTo, t),
                        // Smooth global ramp for pacing targets, quartered.
                        targetSeconds = ((120 - (number - 1) * 2.1f).toInt().coerceAtLeast(12) / 4)
                            .coerceAtLeast(1),
                        maxTurns = 25 + (number - 1) * 5,
                        difficulty = tier.difficulty,
                        shape = tier.shapeAt(i)
                    )
                )
            }
        }
        return out
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun lerpInt(a: Int, b: Int, t: Float) = Math.round(a + (b - a) * t)

    private val LABELS = listOf(
        // Tier 1 — Easy
        "First Steps", "Warm Corridors", "Winding Roads", "Getting Tricky", "Branching Out",
        "Split Paths", "Forks Ahead", "Rising Tension", "Hidden Turns", "Corridor Maze",
        // Tier 2 — Medium
        "Crossroads", "Dead Ends", "False Paths", "Many Choices", "The Maze Grows",
        "Gridlock", "Tangle", "The Knot", "Labyrinth", "Deadlock",
        // Tier 3 — Hard (Circle)
        "Round About", "Orbit", "Inner Ring", "Spiral", "Vortex",
        "Eye of the Storm", "Radial Trap", "Lost in Circles", "Concentric", "Eclipse",
        // Tier 4 — Expert (Diamond)
        "Sharp Turns", "Facets", "Cut & Polished", "Kite Runner", "Rhombus",
        "Crystalline", "Prism", "Hard Edges", "Brilliant Cut", "Black Diamond",
        // Tier 5 — Master
        "Wrath of the Grid", "Infinite Loop", "Perfect Chaos", "Wild Card", "Shape Shifter I",
        "Shape Shifter II", "Shape Shifter III", "The Gauntlet", "Grand Labyrinth", "The Final Maze"
    )
}
