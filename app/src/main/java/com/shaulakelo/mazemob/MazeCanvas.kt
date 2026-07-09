package com.shaulakelo.mazemob

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import com.shaulakelo.mazemob.data.MazeData
import com.shaulakelo.mazemob.engine.PathTracker

private val ColorWall   = Color(0xFF1A1A2E)
private val ColorBg     = Color(0xFFF5F5F0)
private val ColorStart  = Color(0xFF4CAF50)
private val ColorEnd    = Color(0xFFF44336)
private val ColorPath   = Color(0xFF2196F3)
private val ColorPlayer = Color(0xFFFF9800)
private val ColorPulse  = Color(0xFF4CAF50)

@Composable
fun MazeCanvas(
    maze: MazeData,
    onSolved: () -> Unit,
    modifier: Modifier = Modifier,
    onTurn: (() -> Unit)? = null,
    goalIsGem: Boolean = false
) {
    val tracker = remember(maze) { PathTracker(maze) }
    var pathVersion by remember(maze) { mutableIntStateOf(0) }

    var cellSize by remember(maze) { mutableFloatStateOf(0f) }
    var offsetX  by remember(maze) { mutableFloatStateOf(0f) }
    var offsetY  by remember(maze) { mutableFloatStateOf(0f) }

    var lastDirection by remember(maze) { mutableIntStateOf(0) }

    // One-shot win guard: the maze completes the instant the trail reaches the
    // end cell (mid-drag), so the player can't drag past the goal and miss the
    // win.  Guards against a double onSolved() (which would double-run
    // GameViewModel.onMazeSolved).  Reset per maze via remember(maze).
    var finished by remember(maze) { mutableStateOf(false) }

    fun solveOnce() {
        if (finished) return
        finished = true
        onSolved()
    }

    // ── Player position: direct state, no Animatable ──────────────────────────
    // Animatable caused race conditions on fast drags — coroutines piled up and
    // fought over the value, freezing the dot mid-cell.  Direct mutableStateOf
    // means the dot is always exactly where the tracker says it is: zero lag,
    // zero jitter, instant response to every touch event.
    var playerPos by remember(maze) { mutableStateOf(Offset.Zero) }

    // ── Pulse animation for the start hint (fade only — matches all shapes) ──
    val pulseAlpha by rememberInfiniteTransition(label = "pulseAlpha").animateFloat(
        initialValue  = 0.85f,
        targetValue   = 0.20f,
        animationSpec = infiniteRepeatable(
            animation  = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val playerHasMoved = tracker.path.size > 1

    // ── Helpers ───────────────────────────────────────────────────────────────

    fun cellCenter(row: Int, col: Int) = Offset(
        x = offsetX + (col + 0.5f) * cellSize,
        y = offsetY + (row + 0.5f) * cellSize
    )

    fun bumpPath() { pathVersion++ }

    /** Snap player dot to the tracker's actual current cell (used on start / lift / win). */
    fun syncPlayerPos() {
        tracker.currentCell?.let { playerPos = cellCenter(it.row, it.col) }
    }

    /** Dot position gliding under the finger, projected onto the open corridor. */
    fun projectedPlayerPos(finger: Offset): Offset {
        val cur = tracker.currentCell ?: return playerPos
        val center = cellCenter(cur.row, cur.col)
        val neighbors = buildList {
            if (maze.canMoveUp(cur.row, cur.col))    add(cellCenter(cur.row - 1, cur.col))
            if (maze.canMoveDown(cur.row, cur.col))  add(cellCenter(cur.row + 1, cur.col))
            if (maze.canMoveLeft(cur.row, cur.col))  add(cellCenter(cur.row, cur.col - 1))
            if (maze.canMoveRight(cur.row, cur.col)) add(cellCenter(cur.row, cur.col + 1))
        }
        return railProject(center, neighbors, finger)
    }

    fun handleDragTo(finger: Offset, touchRow: Int, touchCol: Int) {
        val before     = tracker.currentCell ?: return
        val beforeSize = tracker.path.size

        // PathTracker walks multi-cell gaps internally, so fast swipes are handled.
        tracker.onDragToCell(touchRow, touchCol)

        // Glide the dot toward the finger along the open corridor every frame —
        // including sub-cell motion when no new cell was committed.
        playerPos = projectedPlayerPos(finger)
        bumpPath()

        // Turn detection: compare direction of net movement
        if (tracker.path.size > beforeSize) {
            val after  = tracker.currentCell ?: return
            val dr     = after.row - before.row
            val dc     = after.col - before.col
            val dirKey = dr * 2 + dc + 2
            if (lastDirection != 0 && dirKey != lastDirection) onTurn?.invoke()
            lastDirection = dirKey
        }
    }

    // ── Layout & input ────────────────────────────────────────────────────────

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.width <= 0 || size.height <= 0) return@onSizeChanged
                val fit = minOf(
                    size.width.toFloat()  / maze.cols,
                    size.height.toFloat() / maze.rows
                )
                cellSize = fit
                offsetX  = (size.width  - maze.cols * fit) / 2f
                offsetY  = (size.height - maze.rows * fit) / 2f
            }
            // awaitEachGesture gives higher-frequency pointer events than
            // detectDragGestures, which misses frames on fast swipes.
            .pointerInput(maze, cellSize, offsetX, offsetY) {
                if (cellSize <= 0f) return@pointerInput

                awaitEachGesture {
                    // Wait for the first finger down
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()

                    val startPos = down.position
                    val (startRow, startCol) = tracker.pixelToCell(
                        startPos.x, startPos.y, cellSize, offsetX, offsetY
                    )

                    // Only begin if the finger lands on the start cell (fresh)
                    // or the current cell (resuming)
                    val canBegin = when {
                        tracker.path.isEmpty() ->
                            startRow == maze.startRow && startCol == maze.startCol
                        else -> {
                            val cur = tracker.currentCell
                            cur != null && startRow == cur.row && startCol == cur.col
                        }
                    }

                    if (!canBegin) return@awaitEachGesture

                    if (tracker.path.isEmpty()) {
                        tracker.onTouchStart(startRow, startCol)
                        lastDirection = 0
                        playerPos = cellCenter(startRow, startCol)
                        bumpPath()
                    }

                    // Process drag frames until all pointers are lifted
                    while (true) {
                        val event: PointerEvent = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull() ?: break

                        if (pointer.pressed) {
                            pointer.consume()
                            val (row, col) = tracker.pixelToCell(
                                pointer.position.x,
                                pointer.position.y,
                                cellSize,
                                offsetX,
                                offsetY
                            )
                            handleDragTo(pointer.position, row, col)
                            // Complete the instant the trail reaches the end —
                            // don't wait for the finger to lift (which lets the
                            // player drag off the goal and miss the win).
                            if (tracker.isFinished) {
                                syncPlayerPos()
                                bumpPath()
                                solveOnce()
                                break
                            }
                        } else {
                            // Finger lifted
                            pointer.consume()
                            tracker.onTouchUp()
                            syncPlayerPos()
                            bumpPath()
                            if (tracker.isFinished) solveOnce()
                            break
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val _version = pathVersion   // force recompose when path changes

            if (cellSize <= 0f) return@Canvas

            val mazeWidth  = maze.cols * cellSize
            val mazeHeight = maze.rows * cellSize
            val wallStroke = (cellSize * 0.08f).coerceAtLeast(2f)

            // ── Background ────────────────────────────────────────────────────
            drawRect(
                color   = ColorBg,
                topLeft = Offset(offsetX, offsetY),
                size    = Size(mazeWidth, mazeHeight)
            )

            // ── End highlight ─────────────────────────────────────────────────
            // The start is marked only by the pulsing ring (matching the circle
            // and diamond mazes) — no filled start cell.
            // In Classic the goal is a diamond gem (drawn on top, after the walls);
            // otherwise a simple red tint marks the exit cell.
            if (!goalIsGem) {
                drawRect(
                    color   = ColorEnd.copy(alpha = 0.30f),
                    topLeft = Offset(offsetX + maze.endCol * cellSize, offsetY + maze.endRow * cellSize),
                    size    = Size(cellSize, cellSize)
                )
            }

            // ── Smooth path trail ─────────────────────────────────────────────
            // The trail tip follows playerPos exactly — no animated lag means
            // the line always connects cleanly to the dot with no gap.
            if (tracker.path.size >= 2) {
                drawSmoothPath(
                    path        = tracker.path,
                    rowOf       = { it.row },
                    colOf       = { it.col },
                    cellCenter  = ::cellCenter,
                    tip         = playerPos,
                    strokeWidth = cellSize * 0.22f
                )
            }

            // ── Walls ─────────────────────────────────────────────────────────
            for (r in 0 until maze.rows) {
                for (c in 0 until maze.cols) {
                    // Skip cells outside the shape silhouette — their default
                    // walls would otherwise draw a box grid around the shape.
                    if (!maze.active[r][c]) continue
                    val cell   = maze.grid[r][c]
                    val left   = offsetX + c * cellSize
                    val top    = offsetY + r * cellSize
                    val right  = left + cellSize
                    val bottom = top  + cellSize

                    if (cell.wallTop)    drawLine(ColorWall, Offset(left, top),    Offset(right, top),    wallStroke)
                    if (cell.wallBottom) drawLine(ColorWall, Offset(left, bottom), Offset(right, bottom), wallStroke)
                    if (cell.wallLeft)   drawLine(ColorWall, Offset(left, top),    Offset(left, bottom),  wallStroke)
                    if (cell.wallRight)  drawLine(ColorWall, Offset(right, top),   Offset(right, bottom), wallStroke)
                }
            }

            // ── Goal gem (Classic) ────────────────────────────────────────────
            if (goalIsGem) {
                drawGem(cellCenter(maze.endRow, maze.endCol), cellSize * 0.95f)
            }

            // ── Pulsing start ring (before first move) ────────────────────────
            if (!playerHasMoved) {
                val center = cellCenter(maze.startRow, maze.startCol)
                drawCircle(
                    color  = ColorPulse.copy(alpha = pulseAlpha),
                    radius = cellSize * 0.45f,
                    center = center,
                    style  = Stroke(width = cellSize * 0.08f)
                )
            }

            // ── Player dot ────────────────────────────────────────────────────
            // Shown at the start cell from the beginning (like the circle/diamond
            // mazes), then follows the trail once the player starts dragging.
            val dotPos = if (tracker.currentCell != null) playerPos
                         else cellCenter(maze.startRow, maze.startCol)
            // Outer glow
            drawCircle(
                color  = ColorPlayer.copy(alpha = 0.25f),
                radius = cellSize * 0.28f,
                center = dotPos
            )
            // Solid dot
            drawCircle(
                color  = ColorPlayer,
                radius = cellSize * 0.18f,
                center = dotPos
            )
            // Specular highlight
            drawCircle(
                color  = Color.White.copy(alpha = 0.45f),
                radius = cellSize * 0.07f,
                center = Offset(
                    dotPos.x - cellSize * 0.05f,
                    dotPos.y - cellSize * 0.05f
                )
            )
        }
    }
}

/**
 * Draws the player's trail as a smooth continuous bezier curve.
 *
 * At each interior cell centre the path curves rather than bending sharply:
 * it approaches the corner along the straight segment, then arcs through it
 * with a quadratic bezier to the next segment — like water in a rounded pipe.
 *
 * [tip] is always playerPos (the direct state value), so the trail tip is
 * always perfectly coincident with the player dot — no gap, ever.
 */
private fun <C> DrawScope.drawSmoothPath(
    path: List<C>,
    rowOf: (C) -> Int,
    colOf: (C) -> Int,
    cellCenter: (Int, Int) -> Offset,
    tip: Offset,
    strokeWidth: Float
) {
    if (path.size < 2) return

    // All committed cell centres plus the live player position as the tip
    val pts = buildList(path.size + 1) {
        path.forEach { add(cellCenter(rowOf(it), colOf(it))) }
        add(tip)
    }

    // Fraction of each segment used for the bezier approach/depart arc.
    // 0.40 rounds corners without distorting straight corridors noticeably.
    val t = 0.40f

    val curvePath = Path().apply {
        moveTo(pts[0].x, pts[0].y)

        for (i in 1 until pts.size) {
            val prev = pts[i - 1]
            val curr = pts[i]
            val next = if (i + 1 < pts.size) pts[i + 1] else null

            if (next == null) {
                // Final segment to the player dot — straight line
                lineTo(curr.x, curr.y)
            } else {
                // Approach: travel straight to t-fraction before the corner
                lineTo(
                    curr.x + (prev.x - curr.x) * t,
                    curr.y + (prev.y - curr.y) * t
                )
                // Arc through the corner with a quadratic bezier
                quadraticTo(
                    curr.x, curr.y,                              // control = exact corner
                    curr.x + (next.x - curr.x) * t,             // end = t-fraction after corner
                    curr.y + (next.y - curr.y) * t
                )
            }
        }
    }

    drawPath(
        path  = curvePath,
        color = ColorPath,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}