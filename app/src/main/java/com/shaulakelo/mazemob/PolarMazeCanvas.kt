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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import com.shaulakelo.mazemob.data.MazeShape
import com.shaulakelo.mazemob.data.PolarMazeData
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

private val ColorWall   = Color(0xFF1A1A2E)
private val ColorBg     = Color(0xFFF5F5F0)
private val ColorStart  = Color(0xFF4CAF50)
private val ColorEnd    = Color(0xFFF44336)
private val ColorPath   = Color(0xFF2196F3)
private val ColorPlayer = Color(0xFFFF9800)

/**
 * Renderer + input for concentric (theta) mazes.  Ring boundaries are drawn as
 * circular arcs when [MazeShape.Concentric.ringSides] is 0, or as regular-polygon
 * edges otherwise (4 = diamond).  Passages, and therefore the player's traced
 * path, run *along* the rings and *between* them — exactly the circular pattern
 * in the reference images.  The goal is the centre; the entrance is on the outer
 * ring.
 */
@Composable
fun PolarMazeCanvas(
    maze: PolarMazeData,
    onSolved: () -> Unit,
    modifier: Modifier = Modifier,
    onTurn: (() -> Unit)? = null,
    goalIsGem: Boolean = false
) {
    val sides = (maze.shape as? MazeShape.Concentric)?.ringSides ?: 0

    // Geometry (updated on layout).
    var cx by remember(maze) { mutableFloatStateOf(0f) }
    var cy by remember(maze) { mutableFloatStateOf(0f) }
    var maxR by remember(maze) { mutableFloatStateOf(0f) }

    // Player path as node ids; version counter forces recompose on change.
    val path = remember(maze) { mutableListOf(maze.startId) }
    var pathVersion by remember(maze) { mutableIntStateOf(0) }
    var playerPos by remember(maze) { mutableStateOf(Offset.Zero) }
    var lastMoveRadial by remember(maze) { mutableStateOf<Boolean?>(null) }
    // One-shot win guard — completes the instant the trail reaches the centre.
    var finished by remember(maze) { mutableStateOf(false) }

    val pulseAlpha by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.85f, targetValue = 0.20f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulseAlpha"
    )

    fun ringHeight() = if (maze.ringCount > 0) maxR / maze.ringCount else 0f

    fun nodeCenter(id: Int): Offset {
        val ring = maze.ringOf[id]
        if (ring == 0) return Offset(cx, cy)
        val count = maze.cellsPerRing[ring]
        val theta = 2.0 * PI * (maze.sectorOf[id] + 0.5) / count
        val rr = (ring + 0.5f) * ringHeight()
        return polarToXy(cx, cy, theta, rr.toDouble(), sides)
    }

    fun syncPlayer() { playerPos = nodeCenter(path.last()) }

    /** Dot position gliding under the finger, projected onto the open corridor. */
    fun projectedPolarPos(finger: Offset): Offset {
        val cur = path.last()
        val center = nodeCenter(cur)
        val neighbors = maze.open[cur].map { nodeCenter(it) }
        return railProject(center, neighbors, finger)
    }

    fun finish() {
        if (finished) return
        finished = true
        onSolved()
    }

    fun pixelToNode(px: Float, py: Float): Int {
        val dx = px - cx
        val dy = py - cy
        val radius = hypot(dx, dy)
        var theta = atan2(dy, dx).toDouble()
        if (theta < 0) theta += 2 * PI
        val scale = shapeScale(theta, sides)
        val effR: Double = if (scale > 0) radius / scale else radius.toDouble()
        val rh = ringHeight()
        if (rh <= 0f) return -1
        val ring = floor(effR / rh).toInt().coerceIn(0, maze.ringCount - 1)
        if (ring == 0) return maze.idAt(0, 0)
        val count = maze.cellsPerRing[ring]
        val sector = floor(theta / (2 * PI) * count).toInt()
        return maze.idAt(ring, sector)
    }

    // Walk the path toward the finger one cell at a time, following open
    // passages.  This mirrors the square maze's PathTracker fix: it handles
    // bends (each corridor cell is stepped through) and fast swipes that jump
    // several cells in a frame, instead of only reacting to a directly adjacent
    // cell.  It greedily steps to whichever OPEN neighbour is geometrically
    // closest to the target and strictly closer than the current cell, so it
    // follows corridors and turns but stops at walls / dead ends (never
    // auto-solving, and never cutting through a wall).
    fun walkToward(target: Int) {
        if (target < 0) return
        val targetCenter = nodeCenter(target)
        var guard = 0
        var changed = false
        while (guard++ < 256) {
            val current = path.last()
            if (current == target) break

            var best = -1
            var bestD = dist2(nodeCenter(current), targetCenter)
            for (n in maze.open[current]) {
                val d = dist2(nodeCenter(n), targetCenter)
                if (d < bestD) { bestD = d; best = n }
            }
            if (best < 0) break // no open neighbour gets closer → blocked / local min

            val existing = path.indexOf(best)
            if (existing >= 0) {
                // Rejoined an earlier cell (backtrack) → trim to it.
                while (path.size - 1 > existing) path.removeAt(path.lastIndex)
            } else {
                val radial = maze.ringOf[best] != maze.ringOf[current]
                path.add(best)
                if (lastMoveRadial != null && lastMoveRadial != radial) onTurn?.invoke()
                lastMoveRadial = radial
            }
            changed = true
            // Hard stop at the goal — never advance past the centre.
            if (path.last() == maze.endId) break
        }
        if (changed) { pathVersion++; syncPlayer() }
        // Sense arrival: complete the instant the trail reaches the centre.
        if (path.last() == maze.endId) finish()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                if (size.width <= 0 || size.height <= 0) return@onSizeChanged
                cx = size.width / 2f
                cy = size.height / 2f
                maxR = minOf(size.width, size.height) / 2f * 0.95f
                playerPos = nodeCenter(path.last())
            }
            .pointerInput(maze, maxR) {
                if (maxR <= 0f) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val startNode = pixelToNode(down.position.x, down.position.y)
                    // Only begin on the current head of the path (start cell fresh).
                    if (startNode != path.last()) return@awaitEachGesture

                    while (true) {
                        val event: PointerEvent = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull() ?: break
                        if (pointer.pressed) {
                            pointer.consume()
                            val finger = pointer.position
                            walkToward(pixelToNode(finger.x, finger.y))
                            // Glide the dot under the finger along the open corridor.
                            playerPos = projectedPolarPos(finger)
                            pathVersion++
                        } else {
                            // Finger lifted — snap the dot back onto the trail tip
                            // so it never rests detached out under the last touch.
                            pointer.consume()
                            syncPlayer()
                            pathVersion++
                            if (path.last() == maze.endId) finish()
                            break
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val v = pathVersion
            if (maxR <= 0f) return@Canvas
            val rh = ringHeight()
            val wallStroke = (rh * 0.10f).coerceAtLeast(2f)

            // ── Player trail (drawn under walls) ──────────────────────────────
            // Smooth bezier through the cell centres so bends read as rounded
            // corners rather than sharp zig-zags — matching the square maze.
            if (path.size >= 2) {
                // Include the live player position as the final point so the trail
                // tip is always coincident with the dot — no gap, ever (mirrors the
                // square maze's drawSmoothPath tip).
                val pts = ArrayList<Offset>(path.size + 1)
                for (id in path) pts.add(nodeCenter(id))
                pts.add(playerPos)
                val t = 0.40f
                val trail = Path()
                trail.moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val curr = pts[i]
                    val next = if (i + 1 < pts.size) pts[i + 1] else null
                    if (next == null) {
                        trail.lineTo(curr.x, curr.y)
                    } else {
                        trail.lineTo(curr.x + (prev.x - curr.x) * t, curr.y + (prev.y - curr.y) * t)
                        trail.quadraticTo(
                            curr.x, curr.y,
                            curr.x + (next.x - curr.x) * t, curr.y + (next.y - curr.y) * t
                        )
                    }
                }
                drawPath(
                    trail, ColorPath,
                    style = Stroke(width = rh * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // ── Walls ─────────────────────────────────────────────────────────
            for (id in 0 until maze.nodeCount) {
                val ring = maze.ringOf[id]
                val sector = maze.sectorOf[id]
                val count = maze.cellsPerRing[ring]
                val theta0 = 2.0 * PI * sector / count
                val theta1 = 2.0 * PI * (sector + 1) / count
                val innerRR = (ring * rh).toDouble()
                val outerRR = ((ring + 1) * rh).toDouble()

                // Inward wall (arc toward centre).
                if (ring > 0) {
                    val inward = maze.inwardId(ring, sector)
                    if (!maze.isOpen(id, inward)) {
                        drawArcWall(cx, cy, innerRR, theta0, theta1, sides, ColorWall, wallStroke)
                    }
                }
                // Clockwise wall (radial spoke).
                if (count > 1) {
                    val cw = maze.cwId(ring, sector)
                    if (!maze.isOpen(id, cw)) {
                        drawRadialWall(cx, cy, theta1, innerRR, outerRR, sides, ColorWall, wallStroke)
                    }
                }
                // Outer boundary of the outermost ring, with a gap at the entrance.
                if (ring == maze.ringCount - 1 && id != maze.startId) {
                    drawArcWall(cx, cy, outerRR, theta0, theta1, sides, ColorWall, wallStroke)
                }
            }

            // ── Goal (centre) ─────────────────────────────────────────────────
            if (goalIsGem) {
                drawGem(Offset(cx, cy), rh * 1.4f)
            } else {
                drawCircle(ColorEnd.copy(alpha = 0.85f), radius = rh * 0.34f, center = Offset(cx, cy))
            }

            // ── Start highlight (pulsing) ─────────────────────────────────────
            val startPos = nodeCenter(maze.startId)
            if (path.size <= 1) {
                drawCircle(
                    ColorStart.copy(alpha = pulseAlpha),
                    radius = rh * 0.45f, center = startPos,
                    style = Stroke(width = rh * 0.08f)
                )
            }

            // ── Player dot ────────────────────────────────────────────────────
            // Slightly larger than the square maze's dot for easier tracing on
            // the tighter concentric rings.
            drawCircle(ColorPlayer.copy(alpha = 0.25f), radius = rh * 0.36f, center = playerPos)
            drawCircle(ColorPlayer, radius = rh * 0.24f, center = playerPos)
            drawCircle(
                Color.White.copy(alpha = 0.45f), radius = rh * 0.10f,
                center = Offset(playerPos.x - rh * 0.06f, playerPos.y - rh * 0.06f)
            )
        }
    }
}

private fun dist2(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return dx * dx + dy * dy
}

// ── Geometry helpers ──────────────────────────────────────────────────────────

/** Distance-from-centre multiplier for the ring outline at angle [theta].
 *  sides<=0 → circle (1.0); sides>=3 → regular N-gon with a vertex on the +x axis. */
private fun shapeScale(theta: Double, sides: Int): Double {
    if (sides <= 0) return 1.0
    val seg = 2 * PI / sides
    val a = theta - floor(theta / seg) * seg - seg / 2
    return cos(seg / 2) / cos(a)
}

private fun polarToXy(cx: Float, cy: Float, theta: Double, rr: Double, sides: Int): Offset {
    val r = rr * shapeScale(theta, sides)
    return Offset((cx + r * cos(theta)).toFloat(), (cy + r * sin(theta)).toFloat())
}

private fun DrawScope.drawArcWall(
    cx: Float, cy: Float, rr: Double,
    theta0: Double, theta1: Double, sides: Int,
    color: Color, stroke: Float
) {
    if (rr <= 0.0) return
    val span = theta1 - theta0
    val steps = maxOf(2, (span / (PI / 24)).toInt())
    val path = Path()
    var t = theta0
    val start = polarToXy(cx, cy, t, rr, sides)
    path.moveTo(start.x, start.y)
    for (i in 1..steps) {
        t = theta0 + span * i / steps
        val p = polarToXy(cx, cy, t, rr, sides)
        path.lineTo(p.x, p.y)
    }
    drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
}

private fun DrawScope.drawRadialWall(
    cx: Float, cy: Float, theta: Double,
    rr0: Double, rr1: Double, sides: Int,
    color: Color, stroke: Float
) {
    val a = polarToXy(cx, cy, theta, rr0, sides)
    val b = polarToXy(cx, cy, theta, rr1, sides)
    drawLine(color, a, b, strokeWidth = stroke, cap = StrokeCap.Round)
}
